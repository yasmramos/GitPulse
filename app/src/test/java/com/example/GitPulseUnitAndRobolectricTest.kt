package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.ChatMessage
import com.example.data.ai.ChatRole
import com.example.data.local.AiChatHistoryStore
import com.example.data.local.AiChatSession
import com.example.data.local.AppSnapshotCache
import kotlinx.coroutines.runBlocking
import com.example.data.local.BookmarkEntity
import com.example.data.local.BookmarksOfflineRepository
import com.example.data.local.CachedHomeSummary
import com.example.data.local.CachedRepoSnapshot
import com.example.data.local.CodeFontScale
import com.example.data.local.GitHubCacheManager
import com.example.data.local.ReadmeCache
import com.example.data.local.SavedAccount
import com.example.data.local.SettingsRepository
import com.example.data.local.StartTab
import com.example.data.local.ThemeMode
import com.example.data.model.CodeScanningAlert
import com.example.data.model.DeviceCodeResponse
import com.example.data.model.GitHubContentItem
import com.example.data.model.GitHubOrg
import com.example.data.model.GitHubPullReviewComment
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubTag
import com.example.data.model.GitHubUser
import com.example.data.model.GraphQLRepoNode
import com.example.data.model.OAuthTokenResponse
import com.example.data.model.ReplyPullReviewCommentRequest
import com.example.data.model.SecretScanningAlert
import com.example.data.util.DeepLinkParser
import com.example.data.util.GitHubFormatters
import com.example.notifications.AppShortcutsManager
import com.example.notifications.NotificationsScheduler
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MarkdownParser
import com.example.ui.components.MarkdownView
import com.example.ui.components.MdAlertType
import com.example.ui.components.MdBlock
import com.example.ui.components.MdTableAlign
import com.example.ui.components.buildInlineMarkdown
import com.example.ui.theme.GitPulseTheme
import androidx.compose.ui.graphics.Color
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GitPulseUnitAndRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `deep link parser resolves repos issues prs users and ignores reserved paths`() {
    assertEquals(
      "repo_detail/JetBrains/kotlin",
      DeepLinkParser.parseUrl("https://github.com/JetBrains/kotlin")
    )
    assertEquals(
      "repo_detail/android/compose-samples?issue=42",
      DeepLinkParser.parseUrl("https://www.github.com/android/compose-samples/issues/42")
    )
    assertEquals(
      "repo_detail/square/okhttp?issue=108",
      DeepLinkParser.parseUrl("https://github.com/square/okhttp/pull/108")
    )
    assertEquals(
      "user_profile/octocat",
      DeepLinkParser.parseUrl("https://github.com/octocat")
    )
    assertNull(DeepLinkParser.parseUrl("https://github.com/explore"))
    assertNull(DeepLinkParser.parseUrl("https://example.com/JetBrains/kotlin"))

    val notifIntent = Intent().apply {
      putExtra(NotificationsScheduler.EXTRA_REPO_OWNER, "google")
      putExtra(NotificationsScheduler.EXTRA_REPO_NAME, "guava")
    }
    assertEquals("repo_detail/google/guava", DeepLinkParser.parseIntent(notifIntent))

    assertEquals("explore", DeepLinkParser.parseUrl("gitpulse://nav/explore"))
    assertEquals("inbox", DeepLinkParser.parseUrl("gitpulse://nav/inbox"))
    assertEquals("bookmarks", DeepLinkParser.parseUrl("gitpulse://nav/bookmarks"))
    val shortcutIntent = Intent().apply {
      putExtra(AppShortcutsManager.EXTRA_SHORTCUT_ROUTE, "repo_detail/JetBrains/kotlin")
    }
    assertEquals("repo_detail/JetBrains/kotlin", DeepLinkParser.parseIntent(shortcutIntent))
  }

  @Test
  fun `settings repository persists preferences recents and multi account state`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = SettingsRepository(context)

    repo.setThemeMode(ThemeMode.LIGHT)
    repo.setStartTab(StartTab.INBOX)
    repo.setCodeFontScale(CodeFontScale.LARGE)
    repo.setCodeWordWrap(true)
    repo.setInboxDefaultAll(true)

    assertEquals(ThemeMode.LIGHT, repo.themeMode.value)
    assertEquals(StartTab.INBOX, repo.startTab.value)
    assertEquals(CodeFontScale.LARGE, repo.codeFontScale.value)
    assertTrue(repo.codeWordWrap.value)
    assertTrue(repo.inboxDefaultAll.value)

    repo.addRecentSearch("compose")
    repo.addRecentSearch("retrofit")
    assertEquals(listOf("retrofit", "compose"), repo.recentSearches.value)
    repo.clearRecentSearches()
    assertTrue(repo.recentSearches.value.isEmpty())

    repo.addRecentRepo("JetBrains/kotlin")
    assertEquals(listOf("JetBrains/kotlin"), repo.recentRepos.value)
    repo.clearRecentRepos()
    assertTrue(repo.recentRepos.value.isEmpty())

    repo.saveAccount("Trabajo", "ghp_work_token")
    repo.saveAccount("Personal", "ghp_personal_token")
    assertEquals("ghp_personal_token", repo.currentToken())
    repo.switchAccount(SavedAccount("Trabajo", "ghp_work_token"))
    assertEquals("ghp_work_token", repo.currentToken())
    repo.removeAccount("ghp_work_token")
    assertEquals("", repo.currentToken())
  }

  @Test
  fun `readme cache stores loads tracks stats and clears`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val cache = ReadmeCache(context)
    cache.clear()

    cache.save("JetBrains", "kotlin", "# Kotlin\nHola mundo")
    val loaded = cache.load("JetBrains", "kotlin")
    assertEquals("# Kotlin\nHola mundo", loaded)

    val (count, bytes) = cache.stats()
    assertEquals(1, count)
    assertTrue(bytes > 0L)

    val deleted = cache.clear()
    assertEquals(1, deleted)
    assertNull(cache.load("JetBrains", "kotlin"))
  }

  @Test
  fun `formatters format counts bytes base64 and localized errors`() {
    assertEquals("950", GitHubFormatters.formatCount(950))
    assertEquals("1.5k", GitHubFormatters.formatCount(1_500))
    assertEquals("12k", GitHubFormatters.formatCount(12_300))
    assertEquals("2.5M", GitHubFormatters.formatCount(2_500_000))

    assertEquals("512 B", GitHubFormatters.formatBytes(512L))
    assertEquals("2.0 KB", GitHubFormatters.formatBytes(2_048L))
    assertEquals("1.0 MB", GitHubFormatters.formatBytes(1_048_576L))

    assertEquals("Hola GitPulse", GitHubFormatters.decodeBase64Content("SG9sYSBHaXRQdWxzZQ==\n"))
    assertTrue(GitHubFormatters.errorMessageSpanish(RuntimeException("HTTP 403")).contains("403"))
    assertTrue(GitHubFormatters.errorMessageSpanish(RuntimeException("HTTP 404")).contains("404"))
  }

  @Test
  fun `empty state view renders title and subtitle`() {
    composeTestRule.setContent {
      GitPulseTheme(darkTheme = true) {
        EmptyStateView(
          icon = Icons.Outlined.Info,
          title = "Sin resultados",
          subtitle = "Prueba con otro término de búsqueda"
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Sin resultados").assertIsDisplayed()
    composeTestRule.onNodeWithText("Prueba con otro término de búsqueda").assertIsDisplayed()
  }

  @Test
  fun `settings backup json exports and imports preferences and bookmarks without leaking token`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = SettingsRepository(context)
    repo.saveToken("ghp_super_secret_token")
    repo.setThemeMode(ThemeMode.LIGHT)
    repo.setStartTab(StartTab.EXPLORE)
    repo.setCodeFontScale(CodeFontScale.LARGE)
    repo.setCodeWordWrap(true)
    repo.setInboxDefaultAll(true)
    repo.addRecentRepo("android/nowinandroid")

    val bookmarks = listOf(
      BookmarkEntity(
        id = 101L,
        name = "nowinandroid",
        fullName = "android/nowinandroid",
        description = "Android reference app",
        htmlUrl = "https://github.com/android/nowinandroid",
        stargazersCount = 15000,
        forksCount = 2500,
        language = "Kotlin",
        ownerLogin = "android",
        ownerAvatarUrl = null
      )
    )
    val json = repo.exportConfigJson(bookmarks)
    assertFalse(json.contains("ghp_super_secret_token"))

    repo.setThemeMode(ThemeMode.DARK)
    repo.setStartTab(StartTab.HOME)
    repo.setCodeWordWrap(false)
    repo.clearRecentRepos()

    val imported = repo.importConfigJson(json)
    assertEquals(ThemeMode.LIGHT, repo.themeMode.value)
    assertEquals(StartTab.EXPLORE, repo.startTab.value)
    assertEquals(CodeFontScale.LARGE, repo.codeFontScale.value)
    assertTrue(repo.codeWordWrap.value)
    assertTrue(repo.inboxDefaultAll.value)
    assertEquals(listOf("android/nowinandroid"), repo.recentRepos.value)
    assertEquals(1, imported.bookmarks.size)
    assertEquals("android/nowinandroid", imported.bookmarks.first().fullName)
  }

  @Test
  fun `offline bookmarks repository saves loads tracks and clears root contents`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val offlineRepo = BookmarksOfflineRepository(context)
    offlineRepo.clear()

    val items = listOf(
      GitHubContentItem(name = "app", path = "app", type = "dir"),
      GitHubContentItem(name = "README.md", path = "README.md", type = "file", size = 1234L)
    )
    offlineRepo.saveRootContents("google", "dagger", items)
    assertTrue(offlineRepo.isSynced("google", "dagger"))

    val loaded = offlineRepo.loadRootContents("google", "dagger")
    assertEquals(2, loaded?.size)
    assertEquals("README.md", loaded?.get(1)?.name)

    val (count, bytes) = offlineRepo.stats()
    assertEquals(1, count)
    assertTrue(bytes > 0L)

    assertEquals(1, offlineRepo.clear())
    assertFalse(offlineRepo.isSynced("google", "dagger"))
  }

  @Test
  fun `dynamic app shortcuts sync safely`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    AppShortcutsManager.syncDynamicShortcuts(context, listOf("JetBrains/kotlin", "square/okhttp"))
  }

  @Test
  fun `ai chat history store saves reloads deletes and clears sessions with repo context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = AiChatHistoryStore(context)
    store.clearAll()

    val older = AiChatSession(
      id = "s1",
      title = "kotlin · Coroutines",
      repoContextName = "JetBrains/kotlin",
      repoContextSummary = "Repositorio: JetBrains/kotlin",
      messages = listOf(
        ChatMessage(id = "m1", role = ChatRole.USER, text = "¿Qué es Flow?"),
        ChatMessage(id = "m2", role = ChatRole.MODEL, text = "Es un flujo asíncrono.")
      ),
      updatedAt = 1000L
    )
    val newer = AiChatSession(
      id = "s2",
      title = "Git merge",
      messages = listOf(ChatMessage(id = "m3", role = ChatRole.USER, text = "Git rebase vs merge")),
      updatedAt = 2000L
    )

    store.saveSession(older)
    val loaded = store.saveSession(newer)
    assertEquals(2, loaded.size)
    assertEquals("s2", loaded.first().id)

    val reloaded = store.loadSessions()
    assertEquals(2, reloaded.size)
    assertEquals("JetBrains/kotlin", reloaded[1].repoContextName)
    assertEquals(2, reloaded[1].messages.size)

    val afterDelete = store.deleteSession("s2")
    assertEquals(1, afterDelete.size)
    assertEquals("s1", afterDelete.first().id)

    assertTrue(store.clearAll().isEmpty())
  }

  @Test
  fun `tag and expanded security alert models hold expected fields`() {
    val tag = GitHubTag(name = "v2.0.0", zipballUrl = "https://api.github.com/repos/a/b/zipball/v2.0.0")
    val codeAlert = CodeScanningAlert(number = 7, state = "open")
    val secretAlert = SecretScanningAlert(number = 3, secretTypeDisplayName = "GitHub PAT")
    assertEquals("v2.0.0", tag.name)
    assertEquals(7, codeAlert.number)
    assertEquals("GitHub PAT", secretAlert.secretTypeDisplayName)
  }

  @Test
  fun `oauth client id persists and pr reply and discussions models hold expected fields`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = SettingsRepository(context)
    repo.saveOAuthClientId("Ov23liTestClient123")
    assertEquals("Ov23liTestClient123", repo.currentOAuthClientId())
    repo.saveOAuthClientId("")
    assertEquals("", repo.currentOAuthClientId())

    val device = DeviceCodeResponse(
      deviceCode = "dev_123",
      userCode = "ABCD-EFGH",
      verificationUri = "https://github.com/login/device"
    )
    val token = OAuthTokenResponse(accessToken = "gho_abc123", tokenType = "bearer")
    val reply = ReplyPullReviewCommentRequest(body = "LGTM", inReplyTo = 99L)
    val reviewComment = GitHubPullReviewComment(
      id = 100L,
      body = "```suggestion\nval x = 2\n```",
      path = "Main.kt",
      inReplyToId = 99L
    )
    val repoNode = GraphQLRepoNode(id = "R_123", hasDiscussionsEnabled = true)

    assertEquals("ABCD-EFGH", device.userCode)
    assertEquals("gho_abc123", token.accessToken)
    assertEquals(99L, reply.inReplyTo)
    assertEquals(99L, reviewComment.inReplyToId)
    assertTrue(repoNode.hasDiscussionsEnabled)
  }

  @Test
  fun `markdown parser handles gfm tables task lists alerts html comments ref links and inline formatting`() {
    val sample = """
      <!-- Hidden comment -->
      # Título principal

      > [!NOTE]
      > Primer aviso importante
      > Segunda línea del aviso

      - [x] Tarea hecha
      - [ ] Tarea pendiente
        - Subitem anidado
      1. Paso uno
      2. Paso dos

      | Nombre | Estado | Puntos |
      | :--- | :---: | ---: |
      | **Core** | `OK` | 100 |

      Visita [Documentación][docs] con `my_snake_case` y ~~texto tachado~~.

      [docs]: https://kotlinlang.org
    """.trimIndent()

    val blocks = MarkdownParser.parse(sample)
    assertTrue(blocks.any { it is MdBlock.Heading && it.level == 1 && it.text == "Título principal" })
    val alertQuote = blocks.filterIsInstance<MdBlock.Quote>().firstOrNull()
    assertEquals(MdAlertType.NOTE, alertQuote?.alertType)
    assertEquals(2, alertQuote?.lines?.size)

    val listItems = blocks.filterIsInstance<MdBlock.ListItem>()
    assertEquals(5, listItems.size)
    assertEquals(true, listItems[0].checked)
    assertEquals(false, listItems[1].checked)
    assertEquals(1, listItems[2].depth)
    assertEquals(1, listItems[3].orderedIndex)
    assertEquals(2, listItems[4].orderedIndex)

    val table = blocks.filterIsInstance<MdBlock.Table>().firstOrNull()
    assertEquals(listOf("Nombre", "Estado", "Puntos"), table?.headers)
    assertEquals(listOf(MdTableAlign.LEFT, MdTableAlign.CENTER, MdTableAlign.RIGHT), table?.alignments)
    assertEquals(1, table?.rows?.size)

    val paragraph = blocks.filterIsInstance<MdBlock.Paragraph>().first()
    assertTrue(paragraph.text.contains("[Documentación](https://kotlinlang.org)"))

    val formatted = buildInlineMarkdown(
      rawText = paragraph.text,
      codeBg = Color.DarkGray,
      codeColor = Color.Cyan,
      linkColor = Color.Blue,
      mutedColor = Color.Gray
    )
    assertFalse(formatted.text.contains("[Documentación]("))
    assertTrue(formatted.text.contains("my_snake_case"))
    assertEquals(
      "https://raw.githubusercontent.com/JetBrains/kotlin/main/docs/logo.png",
      MarkdownParser.resolveRepoImageUrl("./docs/logo.png", "JetBrains", "kotlin", "main")
    )
  }

  @Test
  fun `markdown view renders headings tables task lists and code blocks in compose`() {
    val md = """
      # GitPulse README

      Texto con **negrita** y *cursiva*.

      - [x] Configurado

      | Clave | Valor |
      | --- | --- |
      | Modo | Nativo |
    """.trimIndent()

    composeTestRule.setContent {
      GitPulseTheme(darkTheme = true) {
        MarkdownView(content = md)
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("GitPulse README").assertIsDisplayed()
    composeTestRule.onNodeWithText("Configurado").assertIsDisplayed()
    composeTestRule.onNodeWithText("Nativo").assertIsDisplayed()
  }

  @Test
  fun `firebase app and app check initialize with google services config`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    configureAppCheck(context, Intent())
    val apps = FirebaseApp.getApps(context)
    // CI runs without google-services.json for forks, external PRs and when the secret is missing.
    assumeTrue(
      "google-services.json no configurado: comprobación de Firebase omitida",
      apps.isNotEmpty()
    )
    val defaultApp = FirebaseApp.getInstance()
    try {
      // Never hardcode the project or app id: forks and CI secrets may point to another project.
      assertEquals(context.packageName, defaultApp.options.applicationId)
      assertTrue(!defaultApp.options.projectId.isNullOrBlank())
      assertNotNull(Firebase.ai.generativeModel("gemini-4-hydrogen"))
    } finally {
      // The default app is process-wide state; leaving it configured leaks into other tests.
      runCatching { defaultApp.delete() }
    }
  }

  @Test
  fun `app snapshot cache and github cache manager store hydrate track stats and clear`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val cache = AppSnapshotCache.getInstance(context)
    GitHubCacheManager.clearAllCaches(context)

    val owner = GitHubUser(id = 1L, login = "JetBrains", avatarUrl = "https://example.com/jb.png")
    val repo = GitHubRepo(
      id = 10L,
      name = "kotlin",
      fullName = "JetBrains/kotlin",
      description = "The Kotlin Programming Language",
      htmlUrl = "https://github.com/JetBrains/kotlin",
      stargazersCount = 50000,
      forksCount = 6000,
      owner = owner,
      defaultBranch = "master"
    )
    cache.saveRepoSnapshot(
      owner = "JetBrains",
      repo = "kotlin",
      snapshot = CachedRepoSnapshot(repo = repo, readme = "# Kotlin")
    )
    val loadedRepo = cache.loadRepoSnapshot("JetBrains", "kotlin")
    assertNotNull(loadedRepo)
    assertTrue(loadedRepo!!.isFresh)
    assertEquals("JetBrains/kotlin", loadedRepo.value.repo.fullName)
    assertEquals("# Kotlin", loadedRepo.value.readme)

    val staleLookup = cache.loadRepoSnapshot("JetBrains", "kotlin", freshTtlMs = -1L)
    assertNotNull(staleLookup)
    assertFalse(staleLookup!!.isFresh)

    val dirItems = listOf(GitHubContentItem(name = "src", path = "src", type = "dir"))
    cache.saveDirContents("JetBrains", "kotlin", "master", "", dirItems)
    val loadedDir = cache.loadDirContents("JetBrains", "kotlin", "master", "")
    assertEquals(1, loadedDir?.value?.size)

    cache.saveFileContent("JetBrains", "kotlin", "master", "Main.kt", "sha_1", "fun main() {}")
    val loadedFile = cache.loadFileContent("JetBrains", "kotlin", "master", "Main.kt")
    assertEquals("fun main() {}", loadedFile?.value?.content)
    assertEquals("sha_1", loadedFile?.value?.sha)

    cache.save(
      "home:summary",
      CachedHomeSummary(
        user = owner,
        orgs = listOf(GitHubOrg(id = 2L, login = "kotlin")),
        openIssuesCount = 3,
        openPrsCount = 1
      ),
      CachedHomeSummary::class.java
    )
    val loadedHome = cache.load("home:summary", CachedHomeSummary::class.java)
    assertEquals(3, loadedHome?.value?.openIssuesCount)

    val (count, bytes) = cache.stats()
    assertEquals(4, count)
    assertTrue(bytes > 0L)

    GitHubCacheManager.ensureCoilConfigured(context)
    val httpMarker = java.io.File(GitHubCacheManager.httpCacheDir(context), "entry.bin")
    httpMarker.writeText("cached_http")
    assertTrue(GitHubCacheManager.httpCacheStats(context).first >= 1)

    val removed = GitHubCacheManager.clearAllCaches(context)
    assertTrue(removed >= 5)
    assertEquals(0, cache.stats().first)
    assertEquals(0, GitHubCacheManager.httpCacheStats(context).first)
  }
}
