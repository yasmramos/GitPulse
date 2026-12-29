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

enum class StartTab(val key: String) {
  HOME("home"),
  INBOX("inbox"),
  EXPLORE("explore");

  companion object {
    fun fromKey(key: String?): StartTab =
      entries.firstOrNull { it.key == key } ?: HOME
  }
}

enum class CodeFontScale(val key: String, val spSize: Int) {
  COMPACT("compact", 11),
  NORMAL("normal", 13),
  LARGE("large", 15);

  companion object {
    fun fromKey(key: String?): CodeFontScale =
      entries.firstOrNull { it.key == key } ?: NORMAL
  }
}

data class SavedAccount(
  val label: String,
  val token: String
)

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

  private val _startTab = MutableStateFlow(
    StartTab.fromKey(prefs.getString(KEY_START_TAB, StartTab.HOME.key))
  )
  val startTab: StateFlow<StartTab> = _startTab.asStateFlow()

  private val _codeFontScale = MutableStateFlow(
    CodeFontScale.fromKey(prefs.getString(KEY_CODE_FONT_SCALE, CodeFontScale.NORMAL.key))
  )
  val codeFontScale: StateFlow<CodeFontScale> = _codeFontScale.asStateFlow()

  private val _codeWordWrap = MutableStateFlow(prefs.getBoolean(KEY_CODE_WORD_WRAP, false))
  val codeWordWrap: StateFlow<Boolean> = _codeWordWrap.asStateFlow()

  private val _inboxDefaultAll = MutableStateFlow(prefs.getBoolean(KEY_INBOX_DEFAULT_ALL, false))
  val inboxDefaultAll: StateFlow<Boolean> = _inboxDefaultAll.asStateFlow()

  private val _recentSearches = MutableStateFlow(loadList(KEY_RECENT_SEARCHES))
  val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

  private val _recentRepos = MutableStateFlow(loadList(KEY_RECENT_REPOS))
  val recentRepos: StateFlow<List<String>> = _recentRepos.asStateFlow()

  private val _notificationsEnabled = MutableStateFlow(
    prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, false)
  )
  val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

  private val _savedAccounts = MutableStateFlow(loadAccounts())
  val savedAccounts: StateFlow<List<SavedAccount>> = _savedAccounts.asStateFlow()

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

  fun setStartTab(tab: StartTab) {
    prefs.edit().putString(KEY_START_TAB, tab.key).apply()
    _startTab.value = tab
  }

  fun setCodeFontScale(scale: CodeFontScale) {
    prefs.edit().putString(KEY_CODE_FONT_SCALE, scale.key).apply()
    _codeFontScale.value = scale
  }

  fun setCodeWordWrap(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_CODE_WORD_WRAP, enabled).apply()
    _codeWordWrap.value = enabled
  }

  fun setInboxDefaultAll(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_INBOX_DEFAULT_ALL, enabled).apply()
    _inboxDefaultAll.value = enabled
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

  fun clearRecentSearches() {
    prefs.edit().remove(KEY_RECENT_SEARCHES).apply()
    _recentSearches.value = emptyList()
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

  fun saveAccount(label: String, tokenValue: String) {
    val cleanToken = tokenValue.trim()
    val cleanLabel = label.trim().ifBlank { "Cuenta" }
    if (cleanToken.isEmpty()) return
    val updated = (listOf(SavedAccount(cleanLabel, cleanToken)) +
      _savedAccounts.value.filterNot { it.token == cleanToken }).take(6)
    persistAccounts(updated)
    saveToken(cleanToken)
  }

  fun switchAccount(account: SavedAccount) {
    saveToken(account.token)
  }

  fun removeAccount(tokenValue: String) {
    val updated = _savedAccounts.value.filterNot { it.token == tokenValue }
    persistAccounts(updated)
    if (currentToken() == tokenValue) {
      clearToken()
    }
  }

  private fun persistAccounts(accounts: List<SavedAccount>) {
    val encoded = accounts.joinToString(SEPARATOR) { "${it.label}$FIELD_SEP${it.token}" }
    prefs.edit().putString(KEY_SAVED_ACCOUNTS, encoded).apply()
    _savedAccounts.value = accounts
  }

  private fun loadAccounts(): List<SavedAccount> {
    val raw = prefs.getString(KEY_SAVED_ACCOUNTS, "").orEmpty()
    if (raw.isBlank()) return emptyList()
    return raw.split(SEPARATOR).mapNotNull { entry ->
      val parts = entry.split(FIELD_SEP, limit = 2)
      if (parts.size == 2 && parts[1].isNotBlank()) SavedAccount(parts[0], parts[1]) else null
    }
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
    private const val KEY_START_TAB = "start_tab"
    private const val KEY_CODE_FONT_SCALE = "code_font_scale"
    private const val KEY_CODE_WORD_WRAP = "code_word_wrap"
    private const val KEY_INBOX_DEFAULT_ALL = "inbox_default_all"
    private const val KEY_RECENT_SEARCHES = "recent_searches"
    private const val KEY_RECENT_REPOS = "recent_repos"
    private const val KEY_NOTIFICATIONS_ENABLED = "bg_notifications_enabled"
    private const val KEY_LAST_NOTIF_ID = "last_seen_notif_id"
    private const val KEY_SAVED_ACCOUNTS = "saved_accounts"
    private const val SEPARATOR = "\u001F"
    private const val FIELD_SEP = "\u001E"
  }
}
