package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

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

data class ImportedBackupResult(
  val bookmarks: List<BookmarkEntity>,
  val appliedSettingsCount: Int
)

class SettingsRepository(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences(
    PREFS_NAME,
    Context.MODE_PRIVATE
  )

  // Credentials live in a dedicated file excluded from cloud backup and device transfer.
  private val secretPrefs = context.applicationContext.getSharedPreferences(
    SECRET_PREFS_NAME,
    Context.MODE_PRIVATE
  )

  init {
    migrateLegacySecrets()
  }

  private fun migrateLegacySecrets() {
    val legacyKeys = listOf(KEY_GITHUB_PAT, KEY_SAVED_ACCOUNTS, KEY_OAUTH_CLIENT_ID)
    val legacy = legacyKeys
      .associateWith { prefs.getString(it, null) }
      .filterValues { !it.isNullOrEmpty() }
    if (legacy.isEmpty()) return

    val secretEditor = secretPrefs.edit()
    legacy.forEach { (key, value) ->
      if (!secretPrefs.contains(key)) secretEditor.putString(key, value)
    }
    secretEditor.apply()

    val legacyEditor = prefs.edit()
    legacy.keys.forEach { legacyEditor.remove(it) }
    legacyEditor.apply()
  }

  private val _token = MutableStateFlow(secretPrefs.getString(KEY_GITHUB_PAT, "").orEmpty())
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
    secretPrefs.edit().putString(KEY_GITHUB_PAT, clean).apply()
    _token.value = clean
  }

  fun clearToken() {
    secretPrefs.edit().remove(KEY_GITHUB_PAT).apply()
    _token.value = ""
  }

  fun currentOAuthClientId(): String =
    secretPrefs.getString(KEY_OAUTH_CLIENT_ID, "").orEmpty().trim()

  fun saveOAuthClientId(clientId: String) {
    val clean = clientId.trim()
    if (clean.isEmpty()) {
      secretPrefs.edit().remove(KEY_OAUTH_CLIENT_ID).apply()
    } else {
      secretPrefs.edit().putString(KEY_OAUTH_CLIENT_ID, clean).apply()
    }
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

  fun getLastSeenNotificationAt(): String? = prefs.getString(KEY_LAST_NOTIF_AT, null)

  fun saveLastSeenNotificationAt(updatedAt: String) {
    prefs.edit().putString(KEY_LAST_NOTIF_AT, updatedAt).apply()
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
    secretPrefs.edit().putString(KEY_SAVED_ACCOUNTS, encoded).apply()
    _savedAccounts.value = accounts
  }

  private fun loadAccounts(): List<SavedAccount> {
    val raw = secretPrefs.getString(KEY_SAVED_ACCOUNTS, "").orEmpty()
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

  fun exportConfigJson(bookmarks: List<BookmarkEntity>): String {
    val root = JSONObject()
    root.put("version", 1)
    root.put("themeMode", _themeMode.value.key)
    root.put("startTab", _startTab.value.key)
    root.put("codeFontScale", _codeFontScale.value.key)
    root.put("codeWordWrap", _codeWordWrap.value)
    root.put("inboxDefaultAll", _inboxDefaultAll.value)
    root.put("recentSearches", JSONArray(_recentSearches.value))
    root.put("recentRepos", JSONArray(_recentRepos.value))

    val bookmarksArray = JSONArray()
    bookmarks.forEach { b ->
      bookmarksArray.put(
        JSONObject().apply {
          put("id", b.id)
          put("name", b.name)
          put("fullName", b.fullName)
          put("description", b.description ?: JSONObject.NULL)
          put("htmlUrl", b.htmlUrl)
          put("stargazersCount", b.stargazersCount)
          put("forksCount", b.forksCount)
          put("language", b.language ?: JSONObject.NULL)
          put("ownerLogin", b.ownerLogin)
          put("ownerAvatarUrl", b.ownerAvatarUrl ?: JSONObject.NULL)
        }
      )
    }
    root.put("bookmarks", bookmarksArray)
    return root.toString(2)
  }

  fun importConfigJson(rawJson: String): ImportedBackupResult {
    val root = JSONObject(rawJson)
    var applied = 0

    if (root.has("themeMode")) {
      setThemeMode(ThemeMode.fromKey(root.optString("themeMode")))
      applied++
    }
    if (root.has("startTab")) {
      setStartTab(StartTab.fromKey(root.optString("startTab")))
      applied++
    }
    if (root.has("codeFontScale")) {
      setCodeFontScale(CodeFontScale.fromKey(root.optString("codeFontScale")))
      applied++
    }
    if (root.has("codeWordWrap")) {
      setCodeWordWrap(root.optBoolean("codeWordWrap", false))
      applied++
    }
    if (root.has("inboxDefaultAll")) {
      setInboxDefaultAll(root.optBoolean("inboxDefaultAll", false))
      applied++
    }

    root.optJSONArray("recentSearches")?.let { arr ->
      val items = (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }.take(6)
      prefs.edit().putString(KEY_RECENT_SEARCHES, items.joinToString(SEPARATOR)).apply()
      _recentSearches.value = items
      applied++
    }

    root.optJSONArray("recentRepos")?.let { arr ->
      val items = (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.contains("/") } }.take(8)
      prefs.edit().putString(KEY_RECENT_REPOS, items.joinToString(SEPARATOR)).apply()
      _recentRepos.value = items
      applied++
    }

    val parsedBookmarks = mutableListOf<BookmarkEntity>()
    root.optJSONArray("bookmarks")?.let { arr ->
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val id = obj.optLong("id", 0L)
        val name = obj.optString("name")
        val fullName = obj.optString("fullName")
        val htmlUrl = obj.optString("htmlUrl")
        val ownerLogin = obj.optString("ownerLogin")
        if (id > 0L && name.isNotBlank() && fullName.isNotBlank() && ownerLogin.isNotBlank()) {
          parsedBookmarks.add(
            BookmarkEntity(
              id = id,
              name = name,
              fullName = fullName,
              description = if (obj.isNull("description")) null else obj.optString("description"),
              htmlUrl = htmlUrl.ifBlank { "https://github.com/$fullName" },
              stargazersCount = obj.optInt("stargazersCount", 0),
              forksCount = obj.optInt("forksCount", 0),
              language = if (obj.isNull("language")) null else obj.optString("language"),
              ownerLogin = ownerLogin,
              ownerAvatarUrl = if (obj.isNull("ownerAvatarUrl")) null else obj.optString("ownerAvatarUrl")
            )
          )
        }
      }
    }
    return ImportedBackupResult(bookmarks = parsedBookmarks, appliedSettingsCount = applied)
  }

  companion object {
    private const val PREFS_NAME = "gitpulse_settings"
    private const val SECRET_PREFS_NAME = "gitpulse_secrets"
    private const val KEY_GITHUB_PAT = "github_pat"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_START_TAB = "start_tab"
    private const val KEY_CODE_FONT_SCALE = "code_font_scale"
    private const val KEY_CODE_WORD_WRAP = "code_word_wrap"
    private const val KEY_INBOX_DEFAULT_ALL = "inbox_default_all"
    private const val KEY_RECENT_SEARCHES = "recent_searches"
    private const val KEY_RECENT_REPOS = "recent_repos"
    private const val KEY_NOTIFICATIONS_ENABLED = "bg_notifications_enabled"
    private const val KEY_LAST_NOTIF_AT = "last_seen_notif_at"
    private const val KEY_SAVED_ACCOUNTS = "saved_accounts"
    private const val KEY_OAUTH_CLIENT_ID = "oauth_client_id"
    private const val SEPARATOR = "\u001F"
    private const val FIELD_SEP = "\u001E"
  }
}
