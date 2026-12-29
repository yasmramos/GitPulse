package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.SettingsRepository
import com.example.data.local.ThemeMode
import com.example.notifications.NotificationsScheduler
import com.example.ui.GitPulseApp
import com.example.ui.theme.GitPulseTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
  private val pendingDeepLinkRoute = MutableStateFlow<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Configure App Check with launch intent before any UI, ViewModels, or Firebase operations
    configureAppCheck(this, intent)
    pendingDeepLinkRoute.value = parseDeepLinkRoute(intent)

    enableEdgeToEdge()
    setContent {
      val settingsRepository = remember { SettingsRepository(applicationContext) }
      val themeMode by settingsRepository.themeMode.collectAsStateWithLifecycle()
      val deepLinkRoute by pendingDeepLinkRoute.collectAsStateWithLifecycle()
      val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
      }
      GitPulseTheme(darkTheme = isDark) {
        GitPulseApp(
          settingsRepository = settingsRepository,
          deepLinkRoute = deepLinkRoute,
          onDeepLinkConsumed = { pendingDeepLinkRoute.value = null }
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    parseDeepLinkRoute(intent)?.let { pendingDeepLinkRoute.value = it }
  }

  private fun parseDeepLinkRoute(intent: Intent?): String? {
    if (intent == null) return null
    val notifOwner = intent.getStringExtra(NotificationsScheduler.EXTRA_REPO_OWNER)
    val notifRepo = intent.getStringExtra(NotificationsScheduler.EXTRA_REPO_NAME)
    if (!notifOwner.isNullOrBlank() && !notifRepo.isNullOrBlank()) {
      return "repo_detail/${Uri.encode(notifOwner)}/${Uri.encode(notifRepo)}"
    }
    val data = intent.data ?: return null
    if (data.host?.equals("github.com", ignoreCase = true) == true) {
      val segments = data.pathSegments.orEmpty().filter { it.isNotBlank() }
      val reservedRoots = setOf("explore", "topics", "trending", "notifications", "settings", "login", "signup", "features", "marketplace", "sponsors")
      if (segments.size >= 2 && segments[0].lowercase() !in reservedRoots) {
        return "repo_detail/${Uri.encode(segments[0])}/${Uri.encode(segments[1])}"
      } else if (segments.size == 1 && segments[0].lowercase() !in reservedRoots) {
        return "user_profile/${Uri.encode(segments[0])}"
      }
    }
    return null
  }
}
