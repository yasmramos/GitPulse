package com.example

import android.app.job.JobScheduler
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SettingsRepository
import com.example.data.remote.GitHubApiService
import com.example.data.remote.HttpCachePolicy
import com.example.notifications.NotificationsScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityHardeningTest {

  private val context: Context = ApplicationProvider.getApplicationContext()

  private fun clearPreferences() {
    listOf("gitpulse_settings", "gitpulse_secrets").forEach { name ->
      context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
    }
  }

  @Test
  fun `credentials are persisted only in the secret preferences file`() {
    clearPreferences()
    val repository = SettingsRepository(context)
    repository.saveToken("ghp_personal")
    repository.saveAccount("Trabajo", "ghp_work")
    repository.saveOAuthClientId("oauth-client-123")

    val settings = context.getSharedPreferences("gitpulse_settings", Context.MODE_PRIVATE)
    val secrets = context.getSharedPreferences("gitpulse_secrets", Context.MODE_PRIVATE)

    assertFalse(settings.contains("github_pat"))
    assertFalse(settings.contains("saved_accounts"))
    assertFalse(settings.contains("oauth_client_id"))
    assertEquals("ghp_work", secrets.getString("github_pat", null))
    assertTrue(secrets.getString("saved_accounts", "").orEmpty().contains("ghp_work"))
    assertEquals("oauth-client-123", secrets.getString("oauth_client_id", null))
    assertEquals("ghp_work", repository.token.value)
    assertEquals(1, repository.savedAccounts.value.size)
  }

  @Test
  fun `legacy plaintext credentials migrate to the secret file and are removed`() {
    clearPreferences()
    val legacy = context.getSharedPreferences("gitpulse_settings", Context.MODE_PRIVATE)
    legacy.edit()
      .putString("github_pat", "ghp_legacy")
      .putString("saved_accounts", "Personal\u001Eghp_personal")
      .putString("oauth_client_id", "legacy-client")
      .putString("theme_mode", "light")
      .commit()

    val repository = SettingsRepository(context)

    assertEquals("ghp_legacy", repository.token.value)
    assertEquals("legacy-client", repository.currentOAuthClientId())
    assertEquals(1, repository.savedAccounts.value.size)
    assertFalse(legacy.contains("github_pat"))
    assertFalse(legacy.contains("saved_accounts"))
    assertFalse(legacy.contains("oauth_client_id"))
    // Non-secret settings must stay in the regular file.
    assertEquals("light", legacy.getString("theme_mode", null))
    val secrets = context.getSharedPreferences("gitpulse_secrets", Context.MODE_PRIVATE)
    assertEquals("ghp_legacy", secrets.getString("github_pat", null))
  }

  @Test
  fun `backup rules exclude credentials and private repository caches`() {
    val required = listOf(
      "gitpulse_secrets.xml",
      "readme_cache",
      "offline_repos",
      "ai_chat_history.json"
    )

    val legacyBackupPaths = excludePaths(R.xml.backup_rules)
    required.forEach { path ->
      assertTrue("backup_rules.xml must exclude $path", path in legacyBackupPaths)
    }

    val dataExtractionPaths = excludePaths(R.xml.data_extraction_rules)
    required.forEach { path ->
      assertEquals(
        "data_extraction_rules.xml must exclude $path from cloud backup and device transfer",
        2,
        dataExtractionPaths.count { it == path }
      )
    }
  }

  private fun excludePaths(resId: Int): List<String> {
    val parser = context.resources.getXml(resId)
    val paths = mutableListOf<String>()
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      if (event == XmlPullParser.START_TAG && parser.name == "exclude") {
        parser.getAttributeValue(null, "path")?.let(paths::add)
      }
      event = parser.next()
    }
    return paths
  }

  @Test
  fun `http cache policy skips archive and asset downloads`() {
    listOf(
      "/repos/JetBrains/kotlin/zipball/master",
      "/repos/JetBrains/kotlin/tarball/master",
      "/repos/JetBrains/kotlin/releases/assets/12345",
      "/repos/JetBrains/kotlin/actions/artifacts/77/zip"
    ).forEach { path ->
      assertNull("$path must not be stored in the HTTP cache", HttpCachePolicy.maxAgeSeconds(path))
    }
  }

  @Test
  fun `http cache policy keeps short ttl for volatile endpoints and long ttl for slow ones`() {
    listOf(
      "/notifications",
      "/rate_limit",
      "/user",
      "/repos/JetBrains/kotlin/events",
      "/repos/JetBrains/kotlin/actions/runs"
    ).forEach { path ->
      assertEquals(20, HttpCachePolicy.maxAgeSeconds(path))
    }

    listOf(
      "/repos/JetBrains/kotlin/commits/abc123",
      "/repos/JetBrains/kotlin/git/trees/main",
      "/repos/JetBrains/kotlin/compare/main...dev",
      "/repos/JetBrains/kotlin/releases"
    ).forEach { path ->
      assertEquals(300, HttpCachePolicy.maxAgeSeconds(path))
    }

    listOf(
      "/repos/JetBrains/kotlin",
      "/repos/JetBrains/kotlin/contents/README.md",
      "/users/octocat",
      "/search/repositories"
    ).forEach { path ->
      assertEquals(120, HttpCachePolicy.maxAgeSeconds(path))
    }
  }

  @Test
  fun `github token is only attached to the real api hosts`() {
    assertTrue(GitHubApiService.shouldSendToken("api.github.com", "ghp_token"))
    assertTrue(GitHubApiService.shouldSendToken("uploads.github.com", "ghp_token"))
    assertFalse(GitHubApiService.shouldSendToken("github.com", "ghp_token"))
    assertFalse(GitHubApiService.shouldSendToken("evilgithub.com", "ghp_token"))
    assertFalse(GitHubApiService.shouldSendToken("api.github.com.evil.dev", "ghp_token"))
    assertFalse(GitHubApiService.shouldSendToken("api.github.com", "   "))
  }

  @Test
  fun `notification polling job is persisted and re-scheduling keeps it queued`() {
    NotificationsScheduler.schedule(context)
    val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
    val first = shadowOf(scheduler).getPendingJob(4201)

    NotificationsScheduler.schedule(context)
    val second = shadowOf(scheduler).getPendingJob(4201)

    assertEquals(4201, first.id)
    assertTrue("periodic polling job must be persisted", first.isPersisted)
    assertTrue(first.isPeriodic)
    assertEquals(15L * 60L * 1000L, second.intervalMillis)
  }
}
