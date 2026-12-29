package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CodeFontScale
import com.example.data.local.ReadmeCache
import com.example.data.local.SavedAccount
import com.example.data.local.SettingsRepository
import com.example.data.local.StartTab
import com.example.data.local.ThemeMode
import com.example.data.util.DeepLinkParser
import com.example.data.util.GitHubFormatters
import com.example.notifications.NotificationsScheduler
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.GitPulseTheme
import org.junit.Assert.assertEquals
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
}
