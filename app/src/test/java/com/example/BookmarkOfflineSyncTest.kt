package com.example

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppSnapshotCache
import com.example.data.local.BookmarksOfflineRepository
import com.example.data.local.ReadmeCache
import com.example.data.model.GitHubBranch
import com.example.data.model.GitHubContentItem
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubTree
import com.example.data.model.GitHubTreeEntry
import com.example.data.model.GitHubUser
import com.example.data.model.ReadmeResponse
import com.example.data.remote.GitHubApiService
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BookmarkOfflineSyncTest {

  private val context: Context = ApplicationProvider.getApplicationContext()

  private fun fakeApi(): GitHubApiService {
    val handler = InvocationHandler { _, method, _ ->
      when (method.name) {
        "getRepository" -> GitHubRepo(
          id = 42L,
          name = "demo",
          fullName = "octo/demo",
          description = "Repositorio de prueba",
          htmlUrl = "https://github.com/octo/demo",
          stargazersCount = 7,
          forksCount = 3,
          owner = GitHubUser(id = 1L, login = "octo", avatarUrl = "https://avatars.githubusercontent.com/u/1"),
          defaultBranch = "main"
        )
        "getBranches" -> listOf(GitHubBranch(name = "main"))
        "getReadme" -> ReadmeResponse(
          name = "README.md",
          content = Base64.encodeToString("# Demo\n\nHola".toByteArray(), Base64.NO_WRAP)
        )
        "getRootContents" -> listOf(GitHubContentItem(name = "src", path = "src", type = "dir"))
        "getTree" -> GitHubTree(
          sha = "t",
          tree = listOf(
            GitHubTreeEntry(path = "README.md", type = "blob", sha = "a", size = 10),
            GitHubTreeEntry(path = "src", type = "tree", sha = "b"),
            GitHubTreeEntry(path = "src/main.kt", type = "blob", sha = "c", size = 20),
            GitHubTreeEntry(path = "src/ui", type = "tree", sha = "d"),
            GitHubTreeEntry(path = "src/ui/Screen.kt", type = "blob", sha = "e", size = 30)
          )
        )
        else -> throw UnsupportedOperationException("Llamada inesperada en el test: ${method.name}")
      }
    }
    return Proxy.newProxyInstance(
      GitHubApiService::class.java.classLoader,
      arrayOf(GitHubApiService::class.java),
      handler
    ) as GitHubApiService
  }

  @Test
  fun `syncing a bookmark stores a snapshot that opens without network`() = runBlocking {
    val offline = BookmarksOfflineRepository(context)

    assertTrue(offline.syncRepo(fakeApi(), "octo", "demo"))

    val snapshot = AppSnapshotCache.getInstance(context).loadRepoSnapshot("octo", "demo")
    assertNotNull("El snapshot debe permitir abrir el repo sin red", snapshot)
    assertEquals("octo/demo", snapshot!!.value.repo.fullName)
    assertEquals("main", snapshot.value.repo.defaultBranch)
    assertEquals(listOf("main"), snapshot.value.branches.map { it.name })
    assertTrue(snapshot.value.readme.orEmpty().contains("# Demo"))

    assertNotNull(ReadmeCache(context).load("octo", "demo"))
    assertNotNull(offline.loadRootContents("octo", "demo"))
  }

  @Test
  fun `syncing a bookmark stores every folder so the repo can be browsed offline`() = runBlocking {
    val offline = BookmarksOfflineRepository(context)
    val cache = AppSnapshotCache.getInstance(context)

    assertTrue(offline.syncRepo(fakeApi(), "octo", "demo"))

    // The screen asks the snapshot cache first, keyed by branch.
    val root = cache.loadDirContents("octo", "demo", "main", "")
    assertNotNull("La raíz debe quedar cacheada con la rama del repo", root)
    assertEquals(listOf("src"), root!!.value.map { it.name })

    val rootFromTree = offline.contentsFromTree("octo", "demo", "main", "")
    assertNotNull(rootFromTree)
    assertEquals(listOf("src", "README.md"), rootFromTree!!.map { it.name })

    val nested = offline.contentsFromTree("octo", "demo", "main", "src")
    assertEquals(listOf("ui", "main.kt"), nested!!.map { it.name })
    assertEquals(listOf("dir", "file"), nested.map { it.type })

    val deep = offline.contentsFromTree("octo", "demo", "main", "src/ui")
    assertEquals(listOf("Screen.kt"), deep!!.map { it.name })
    assertEquals("src/ui/Screen.kt", deep.single().path)
  }

  @Test
  fun `tree entries map to contents entries per path`() {
    val entries = listOf(
      GitHubTreeEntry(path = "a.txt", type = "blob", size = 1),
      GitHubTreeEntry(path = "dir", type = "tree"),
      GitHubTreeEntry(path = "dir/b.txt", type = "blob", size = 2),
      GitHubTreeEntry(path = "dir/sub", type = "tree"),
      GitHubTreeEntry(path = "dir/sub/c.txt", type = "blob", size = 3),
      GitHubTreeEntry(path = "dir/sub", type = "commit")
    )

    assertEquals(listOf("dir", "a.txt"), BookmarksOfflineRepository.contentsForPath(entries, "")!!.map { it.name })
    assertEquals(listOf("sub", "b.txt"), BookmarksOfflineRepository.contentsForPath(entries, "dir")!!.map { it.name })
    assertEquals(listOf("c.txt"), BookmarksOfflineRepository.contentsForPath(entries, "/dir/sub/")!!.map { it.name })
    assertNull(BookmarksOfflineRepository.contentsForPath(entries, "missing"))
  }
}
