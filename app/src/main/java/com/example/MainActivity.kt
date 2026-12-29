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
import com.example.data.local.GitHubCacheManager
import com.example.data.local.SettingsRepository
import com.example.data.local.ThemeMode
import com.example.data.util.DeepLinkParser
import com.example.ui.GitPulseApp
import com.example.ui.theme.GitPulseTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
  private val pendingDeepLinkRoute = MutableStateFlow<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Configure persistent Coil image cache & App Check before any UI, ViewModels, or Firebase operations
    GitHubCacheManager.ensureCoilConfigured(this)
    configureAppCheck(this, intent)
    pendingDeepLinkRoute.value = DeepLinkParser.parseIntent(intent)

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
    DeepLinkParser.parseIntent(intent)?.let { pendingDeepLinkRoute.value = it }
  }
}
