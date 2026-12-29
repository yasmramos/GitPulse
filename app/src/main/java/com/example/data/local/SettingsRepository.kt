package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val key: String) {
  SYSTEM("system"),
  DARK("dark"),
  LIGHT("light");

  companion object {
    fun fromKey(key: String?): ThemeMode =
      entries.firstOrNull { it.key == key } ?: DARK
  }
}

class SettingsRepository(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences(
    PREFS_NAME,
    Context.MODE_PRIVATE
  )

  private val _token = MutableStateFlow(prefs.getString(KEY_GITHUB_PAT, "").orEmpty())
  val token: StateFlow<String> = _token.asStateFlow()

  private val _themeMode = MutableStateFlow(
    ThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, ThemeMode.DARK.key))
  )
  val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

  private val _recentSearches = MutableStateFlow(loadList(KEY_RECENT_SEARCHES))
  val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

  private val _recentRepos = MutableStateFlow(loadList(KEY_RECENT_REPOS))
  val recentRepos: StateFlow<List<String>> = _recentRepos.asStateFlow()

  private val _notificationsEnabled = MutableStateFlow(
    prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, false)
  )
  val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

  fun currentToken(): String = _token.value.trim()

  fun saveToken(newToken: String) {
    val clean = newToken.trim()
    prefs.edit().putString(KEY_GITHUB_PAT, clean).apply()
    _token.value = clean
  }

  fun clearToken() {
    prefs.edit().remove(KEY_GITHUB_PAT).apply()
    _token.value = ""
  }

  fun setThemeMode(mode: ThemeMode) {
    prefs.edit().putString(KEY_THEME_MODE, mode.key).apply()
    _themeMode.value = mode
  }

  fun addRecentSearch(query: String) {
    val clean = query.trim()
    if (clean.length < 2) return
    val updated = (listOf(clean) + _recentSearches.value.filterNot {
      it.equals(clean, ignoreCase = true)
    }).take(6)
    prefs.edit().putString(KEY_RECENT_SEARCHES, updated.joinToString(SEPARATOR)).apply()
    _recentSearches.value = updated
  }

  fun addRecentRepo(fullName: String) {
    val clean = fullName.trim()
    if (!clean.contains("/")) return
    val updated = (listOf(clean) + _recentRepos.value.filterNot {
      it.equals(clean, ignoreCase = true)
    }).take(8)
    prefs.edit().putString(KEY_RECENT_REPOS, updated.joinToString(SEPARATOR)).apply()
    _recentRepos.value = updated
  }

  fun clearRecentRepos() {
    prefs.edit().remove(KEY_RECENT_REPOS).apply()
    _recentRepos.value = emptyList()
  }

  fun setNotificationsEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply()
    _notificationsEnabled.value = enabled
  }

  fun getLastSeenNotificationId(): String? = prefs.getString(KEY_LAST_NOTIF_ID, null)

  fun saveLastSeenNotificationId(id: String) {
    prefs.edit().putString(KEY_LAST_NOTIF_ID, id).apply()
  }

  private fun loadList(key: String): List<String> {
    val raw = prefs.getString(key, "").orEmpty()
    if (raw.isBlank()) return emptyList()
    return raw.split(SEPARATOR).filter { it.isNotBlank() }
  }

  companion object {
    private const val PREFS_NAME = "gitpulse_settings"
    private const val KEY_GITHUB_PAT = "github_pat"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_RECENT_SEARCHES = "recent_searches"
    private const val KEY_RECENT_REPOS = "recent_repos"
    private const val KEY_NOTIFICATIONS_ENABLED = "bg_notifications_enabled"
    private const val KEY_LAST_NOTIF_ID = "last_seen_notif_id"
    private const val SEPARATOR = "\u001F"
  }
}
