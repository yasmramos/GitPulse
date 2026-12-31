package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppSnapshotCache
import com.example.data.local.BookmarksOfflineRepository
import com.example.data.model.GitHubContentItem
import com.example.data.model.GitHubTreeEntry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfflineContentsFallbackTest {

  private val context: Context = ApplicationProvider.getApplicationContext()
  private lateinit var cache: AppSnapshotCache
  private lateinit var offline: BookmarksOfflineRepository

  private val rootItems = listOf(GitHubContentItem(name = "root.txt", path = "root.txt", type = "file"))
  private val branchItems = listOf(GitHubContentItem(name = "branch.txt", path = "branch.txt", type = "file"))
  private val treeEntries = listOf(
    GitHubTreeEntry(path = "src", type = "tree"),
    GitHubTreeEntry(path = "src/main.kt", type = "blob", size = 10)
  )

  @Before
  fun setUp() {
    cache = AppSnapshotCache.getInstance(context)
    offline = BookmarksOfflineRepository(context)
    runBlocking {
      cache.clear()
      offline.clear()
    }
  }

  @Test
  fun `the snapshot of the branch wins over every other source`() = runBlocking {
    cache.saveDirContents("octo", "fallback", "main", "", branchItems)
    cache.saveDirContents("octo", "fallback", "", "", rootItems)
    offline.saveRootContents("octo", "fallback", rootItems)
    offline.saveTree("octo", "fallback", "main", treeEntries)

    assertEquals(listOf("branch.txt"), offline.loadContentsFallback("octo", "fallback", "main", "")!!.map { it.name })
  }

  @Test
  fun `a snapshot saved without branch is still used`() = runBlocking {
    cache.saveDirContents("octo", "nobranch", "", "", rootItems)

    assertEquals(listOf("root.txt"), offline.loadContentsFallback("octo", "nobranch", "main", "")!!.map { it.name })
  }

  @Test
  fun `the saved root copy is used when the snapshot is gone`() = runBlocking {
    offline.saveRootContents("octo", "rootonly", rootItems)

    assertEquals(listOf("root.txt"), offline.loadContentsFallback("octo", "rootonly", "main", "")!!.map { it.name })
  }

  @Test
  fun `the tree resolves folders that no snapshot ever cached`() = runBlocking {
    offline.saveTree("octo", "treed", "main", treeEntries)

    assertEquals(listOf("src"), offline.loadContentsFallback("octo", "treed", "main", "")!!.map { it.name })
    assertEquals(listOf("main.kt"), offline.loadContentsFallback("octo", "treed", "main", "src")!!.map { it.name })
  }

  @Test
  fun `nothing cached means nothing to show`() = runBlocking {
    assertNull(offline.loadContentsFallback("octo", "unknown", "main", ""))
    assertNull(offline.loadContentsFallback("octo", "unknown", "main", "src"))
  }

  @Test
  fun `a folder that the tree does not contain falls through to null`() = runBlocking {
    offline.saveTree("octo", "partial", "main", treeEntries)

    assertNull(offline.loadContentsFallback("octo", "partial", "main", "docs"))
  }
}
