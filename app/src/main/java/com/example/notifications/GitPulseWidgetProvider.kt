package com.example.notifications

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.GitHubCacheManager
import com.example.data.local.SettingsRepository
import com.example.data.remote.GitHubApiService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GitPulseWidgetProvider : AppWidgetProvider() {

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray
  ) {
    val pendingResult = goAsync()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    scope.launch {
      try {
        updateWidgets(context, appWidgetManager, appWidgetIds)
      } finally {
        pendingResult.finish()
      }
    }
  }

  override fun onReceive(context: Context, intent: Intent) {
    super.onReceive(context, intent)
    if (intent.action == ACTION_REFRESH) {
      val manager = AppWidgetManager.getInstance(context)
      val ids = manager.getAppWidgetIds(ComponentName(context, GitPulseWidgetProvider::class.java))
      if (ids.isNotEmpty()) {
        onUpdate(context, manager, ids)
      }
    }
  }

  companion object {
    const val ACTION_REFRESH = "com.example.action.REFRESH_GITPULSE_WIDGET"

    fun requestRefresh(context: Context) {
      val intent = Intent(context, GitPulseWidgetProvider::class.java).apply {
        action = ACTION_REFRESH
      }
      context.sendBroadcast(intent)
    }

    suspend fun updateWidgets(
      context: Context,
      appWidgetManager: AppWidgetManager,
      appWidgetIds: IntArray
    ) {
      val settings = SettingsRepository(context)
      val token = settings.currentToken()
      val recentRepo = settings.recentRepos.value.firstOrNull()

      var unreadLine = if (token.isBlank()) {
        "Conecta tu PAT en Ajustes para ver alertas"
      } else {
        "Comprobando notificaciones…"
      }

      if (token.isNotBlank()) {
        try {
          val api = GitHubApiService.create(
            tokenProvider = { token },
            cacheDir = context.applicationContext.filesDir,
            isOnline = { GitHubCacheManager.isNetworkConnected(context) }
          )
          val unread = api.getNotifications(all = false, perPage = 30)
          unreadLine = when (unread.size) {
            0 -> "Todo al día · 0 alertas sin leer"
            1 -> "1 notificación sin leer: ${unread.first().repository.fullName}"
            else -> "${unread.size} notificaciones sin leer"
          }
        } catch (_: Exception) {
          unreadLine = if (recentRepo != null) "Reciente: $recentRepo" else "Toca para abrir GitPulse"
        }
      } else if (recentRepo != null) {
        unreadLine = "Reciente: $recentRepo"
      }

      val recentText = if (recentRepo != null) "Último repo: $recentRepo" else "Explora repositorios y código"

      appWidgetIds.forEach { widgetId ->
        val views = RemoteViews(context.packageName, R.layout.widget_gitpulse)
        views.setTextViewText(R.id.widget_status_text, unreadLine)
        views.setTextViewText(R.id.widget_recent_text, recentText)

        views.setOnClickPendingIntent(
          R.id.widget_root,
          navPendingIntent(context, 101, "inbox")
        )
        views.setOnClickPendingIntent(
          R.id.widget_btn_inbox,
          navPendingIntent(context, 102, "inbox")
        )
        views.setOnClickPendingIntent(
          R.id.widget_btn_explore,
          navPendingIntent(context, 103, "explore")
        )
        views.setOnClickPendingIntent(
          R.id.widget_btn_refresh,
          PendingIntent.getBroadcast(
            context,
            104,
            Intent(context, GitPulseWidgetProvider::class.java).apply { action = ACTION_REFRESH },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
          )
        )
        appWidgetManager.updateAppWidget(widgetId, views)
      }
    }

    private fun navPendingIntent(context: Context, requestCode: Int, route: String): PendingIntent {
      val intent = Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        putExtra(AppShortcutsManager.EXTRA_SHORTCUT_ROUTE, route)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
      }
      return PendingIntent.getActivity(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
    }
  }
}
