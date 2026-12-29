package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.GitHubCacheManager
import com.example.data.local.SettingsRepository
import com.example.data.remote.GitHubApiService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object NotificationsScheduler {
  private const val JOB_ID = 4201
  const val CHANNEL_ID = "gitpulse_github_alerts"
  private const val NOTIFICATION_ID = 7001
  private const val INTERVAL_MS = 15L * 60L * 1000L // 15 minutes (Android minimum)
  private const val UNREAD_PAGE_SIZE = 10

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      if (manager.getNotificationChannel(CHANNEL_ID) == null) {
        val channel = NotificationChannel(
          CHANNEL_ID,
          "Notificaciones de GitHub",
          NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
          description = "Alertas periódicas cuando tienes notificaciones sin leer en GitHub."
        }
        manager.createNotificationChannel(channel)
      }
    }
  }

  fun schedule(context: Context) {
    ensureChannel(context)
    val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
    // Re-scheduling an existing job resets its 15-minute window, so skip when it is already queued.
    if (scheduler.getPendingJob(JOB_ID) != null) return
    val component = ComponentName(context, NotificationsPollJobService::class.java)
    val info = JobInfo.Builder(JOB_ID, component)
      .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
      .setPeriodic(INTERVAL_MS)
      // Persisted jobs survive reboots, so polling keeps working without opening the app.
      .setPersisted(true)
      .build()
    scheduler.schedule(info)
  }

  fun cancel(context: Context) {
    val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
    scheduler.cancel(JOB_ID)
    NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
  }

  fun hasPermission(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      true
    }

  suspend fun checkOnce(context: Context, forceNotifyIfUnread: Boolean = false): Int {
    val settings = SettingsRepository(context)
    val token = settings.currentToken()
    if (token.isEmpty()) return 0

    val api = GitHubApiService.create(
      tokenProvider = { token },
      cacheDir = context.applicationContext.cacheDir,
      isOnline = { GitHubCacheManager.isNetworkConnected(context) }
    )
    val unread = api.getNotifications(all = false, perPage = UNREAD_PAGE_SIZE)
    if (unread.isEmpty()) return 0

    val newest = unread.first()
    val newestUpdatedAt = newest.updatedAt
    val shouldNotify = NotificationAlertPolicy.shouldNotify(
      newestUpdatedAt = newestUpdatedAt,
      lastSeenUpdatedAt = settings.getLastSeenNotificationAt(),
      force = forceNotifyIfUnread
    )
    if (shouldNotify && hasPermission(context)) {
      newestUpdatedAt?.let(settings::saveLastSeenNotificationAt)
      val title = when {
        unread.size == 1 -> newest.repository.fullName
        unread.size >= UNREAD_PAGE_SIZE -> "Tienes ${UNREAD_PAGE_SIZE}+ notificaciones sin leer"
        else -> "Tienes ${unread.size} notificaciones sin leer"
      }
      postSystemNotification(
        context = context,
        title = title,
        body = newest.subject.title,
        repoOwner = newest.repository.owner.login,
        repoName = newest.repository.name
      )
    }
    return unread.size
  }

  const val EXTRA_REPO_OWNER = "open_repo_owner"
  const val EXTRA_REPO_NAME = "open_repo_name"

  private fun postSystemNotification(
    context: Context,
    title: String,
    body: String,
    repoOwner: String,
    repoName: String
  ) {
    ensureChannel(context)
    val launchIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
      putExtra(EXTRA_REPO_OWNER, repoOwner)
      putExtra(EXTRA_REPO_NAME, repoName)
    }
    val pending = PendingIntent.getActivity(
      context,
      0,
      launchIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_stat_gitpulse)
      .setContentTitle(title)
      .setContentText(body)
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setContentIntent(pending)
      .setAutoCancel(true)
      .build()
    try {
      NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    } catch (_: SecurityException) { }
  }
}

class NotificationsPollJobService : JobService() {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var activeJob: Job? = null

  override fun onStartJob(params: JobParameters?): Boolean {
    activeJob = scope.launch {
      try {
        NotificationsScheduler.checkOnce(applicationContext, forceNotifyIfUnread = false)
      } catch (_: Exception) {
      } finally {
        jobFinished(params, false)
      }
    }
    return true
  }

  override fun onStopJob(params: JobParameters?): Boolean {
    activeJob?.cancel()
    return true
  }
}
