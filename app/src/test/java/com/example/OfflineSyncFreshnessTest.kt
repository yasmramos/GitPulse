package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.data.local.BookmarksOfflineRepository
import com.example.data.local.ReadmeCache
import com.example.data.model.GitHubBranch
import com.example.data.model.GitHubCommitDetail
import com.example.data.model.GitHubCommitItem
import com.example.data.model.GitHubContentItem
import com.example.data.model.GitHubIssue
import com.example.data.model.GitHubRelease
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubTree
import com.example.data.model.GitHubTreeEntry
import com.example.data.model.GitHubUser
import com.example.data.model.GitHubWorkflowRun
import com.example.data.model.GitHubWorkflowRunsResponse
import com.example.data.model.ReadmeResponse
import com.example.data.remote.GitHubApiService
import com.example.data.util.SyncAge
import com.example.data.util.SyncAgeFormatter
import com.example.ui.bookmarks.BookmarksScreen
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

class SyncAgeFormatterTest {

  private val now = 1_700_000_000_000L

  @Test
  fun `never synced is reported as never`() {
    assertEquals(SyncAge.NEVER, SyncAgeFormatter.of(null, now).age)
    assertEquals(SyncAge.NEVER, SyncAgeFormatter.of(0L, now).age)
    assertEquals(SyncAge.NEVER, SyncAgeFormatter.of(-5L, now).age)
  }

  @Test
  fun `same day and yesterday are named instead of a day count`() {
    assertEquals(SyncAge.TODAY, SyncAgeFormatter.of(now, now).age)
    assertEquals(SyncAge.TODAY, SyncAgeFormatter.of(now - 60_000L, now).age)
    assertEquals(SyncAge.YESTERDAY, SyncAgeFormatter.of(now - 25L * 3_600_000L, now).age)
  }

  @Test
  fun `older copies report the number of days`() {
    val value = SyncAgeFormatter.of(now - 3L * 86_400_000L, now)
    assertEquals(SyncAge.DAYS, value.age)
    assertEquals(3, value.days)
  }

  @Test
  fun `a clock that went backwards still reads as synced today`() {
    assertEquals(SyncAge.TODAY, SyncAgeFormatter.of(now + 3_600_000L, now).age)
  }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfflineSyncFreshnessTest {

  @get:Rule
  val composeRule = createComposeRule()

  private val context: Context = ApplicationProvider.getApplicationContext()

  private fun fakeApi(): GitHubApiService {
    val handler = InvocationHandler { _, method, _ ->
      when (method.name) {
        "getRepository" -> GitHubRepo(
          id = 42L,
          name = "demo",
          fullName = "octo/demo",
          defaultBranch = "main",
          htmlUrl = "https://github.com/octo/demo",
          stargazersCount = 0,
          forksCount = 0,
          owner = GitHubUser(id = 1L, login = "octo", avatarUrl = "")
        )
        "getBranches" -> listOf(GitHubBranch(name = "main", commit = null))
        "getRootContents" -> listOf(GitHubContentItem(name = "src", path = "src", type = "dir"))
        "getReadme" -> ReadmeResponse(
          name = "README.md",
          content = android.util.Base64.encodeToString("# Demo".toByteArray(), 0)
        )
        "getTree" -> GitHubTree(
          sha = "t",
          tree = listOf(GitHubTreeEntry(path = "src", type = "tree", sha = "b"))
        )
        "getCommits" -> listOf(
          GitHubCommitItem(
            sha = "abc",
            htmlUrl = "https://github.com/octo/demo/commit/abc",
            commit = GitHubCommitDetail(message = "c")
          )
        )
        "getIssues" -> listOf(
          GitHubIssue(id = 1L, number = 1, title = "i", state = "open", htmlUrl = "https://x/1")
        )
        "getWorkflowRuns" -> GitHubWorkflowRunsResponse(
          workflowRuns = listOf(
            GitHubWorkflowRun(id = 9L, status = "completed", htmlUrl = "https://x/9")
          )
        )
        "getReleases" -> listOf(
          GitHubRelease(id = 3L, tagName = "v1", htmlUrl = "https://x/v1")
        )
        else -> throw UnsupportedOperationException(method.name)
      }
    }
    return Proxy.newProxyInstance(
      GitHubApiService::class.java.classLoader,
      arrayOf(GitHubApiService::class.java),
      handler
    ) as GitHubApiService
  }

  @Test
  fun `a synced repo records when it was downloaded`() = runBlocking {
    val offline = BookmarksOfflineRepository(context)
    assertNull(offline.lastSyncedAt("octo", "freshness"))

    val before = System.currentTimeMillis()
    assertTrue(offline.syncRepo(fakeApi(), "octo", "freshness"))
    val syncedAt = offline.lastSyncedAt("octo", "freshness")

    assertNotNull(syncedAt)
    assertTrue("La marca de sincronización debe ser reciente", syncedAt!! >= before)
    assertEquals(SyncAge.TODAY, SyncAgeFormatter.of(syncedAt).age)
  }

  @Test
  fun `saved repos without a sync date are labelled as not synced`() {
    ReadmeCache(context).save("octo", "manual", "# Manual")
    val offline = BookmarksOfflineRepository(context)
    assertTrue(offline.isSynced("octo", "manual"))
    assertNull(offline.lastSyncedAt("octo", "manual"))

    val bookmark = com.example.data.local.BookmarkEntity(
      id = 7L,
      name = "manual",
      fullName = "octo/manual",
      description = null,
      htmlUrl = "https://github.com/octo/manual",
      stargazersCount = 0,
      forksCount = 0,
      language = null,
      ownerLogin = "octo",
      ownerAvatarUrl = ""
    )

    composeRule.setContent {
      BookmarksScreen(
        bookmarks = listOf(bookmark),
        onToggleBookmark = {},
        onRepoClick = { _, _ -> }
      )
    }

    composeRule.onNodeWithText(context.getString(R.string.sync_never)).assertIsDisplayed()
    composeRule.onNodeWithText("1 repositorio(s)", substring = true).assertIsDisplayed()
  }
}
