package com.example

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
import com.example.ui.GitPulseApp
import com.example.ui.theme.GitPulseTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Configure App Check with launch intent before any UI, ViewModels, or Firebase operations
    configureAppCheck(this, intent)

    enableEdgeToEdge()
    setContent {
      val settingsRepository = remember { SettingsRepository(applicationContext) }
      val themeMode by settingsRepository.themeMode.collectAsStateWithLifecycle()
      val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
      }
      GitPulseTheme(darkTheme = isDark) {
        GitPulseApp(settingsRepository = settingsRepository)
      }
    }
  }
}
