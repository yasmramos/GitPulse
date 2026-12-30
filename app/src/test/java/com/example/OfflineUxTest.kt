package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.data.local.AppSnapshotCache
import com.example.data.local.CachedFileContent
import com.example.data.local.CachedRepoSnapshot
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubUser
import com.example.ui.components.OfflineBanner
import com.example.ui.theme.GitPulseTheme
import kotlinx.coroutines.runBlocking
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
class OfflineUxTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private val context: Context = ApplicationProvider.getApplicationContext()

  private fun snapshot(name: String) = CachedRepoSnapshot(
    repo = GitHubRepo(
      id = 1L,
      name = name,
      fullName = "octo/$name",
      htmlUrl = "https://github.com/octo/$name",
      stargazersCount = 1,
      forksCount = 0,
      owner = GitHubUser(id = 2L, login = "octo"),
      defaultBranch = "main"
    )
  )

  @Test
  fun `offline banner shows without connectivity and hides with it`() {
    var isOnline by mutableStateOf(false)
    composeTestRule.setContent {
      GitPulseTheme(darkTheme = false) {
        OfflineBanner(isOnline = isOnline)
      }
    }
    composeTestRule.onNodeWithTag("offline_banner").assertIsDisplayed()
    // Locale-independent: Robolectric resolves values-en by default.
    composeTestRule.onNodeWithText(context.getString(R.string.offline_banner)).assertExists()

    composeTestRule.runOnIdle { isOnline = true }
    composeTestRule.onNodeWithTag("offline_banner").assertDoesNotExist()
  }

  @Test
  fun `pinned repos survive pruning and never go stale`() = runBlocking {
    val cache = AppSnapshotCache.getInstance(context)
    cache.clear()

    cache.pinRepo("octo", "pinned")
    cache.saveRepoSnapshot("octo", "pinned", snapshot("pinned"))
    cache.save("repo:octo/plain", snapshot("plain"), CachedRepoSnapshot::class.java)

    assertTrue(cache.isPinned("repo:octo/pinned"))
    assertTrue(cache.load("repo:octo/pinned", CachedRepoSnapshot::class.java, 0L, -1L) != null)
    assertNull(cache.load("repo:octo/plain", CachedRepoSnapshot::class.java, 0L, -1L))

    repeat(420) { index ->
      cache.save("filler:$index", CachedFileContent(content = "x".repeat(160)), CachedFileContent::class.java)
    }

    assertNotNull("El guardado fijado debe sobrevivir al prune", cache.loadRepoSnapshot("octo", "pinned"))
    assertNull("Las entradas no fijadas se descartan", cache.load("filler:0", CachedFileContent::class.java))

    cache.unpinRepo("octo", "pinned")
    assertTrue(!cache.isPinned("repo:octo/pinned"))
  }
}
