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
import com.example.data.model.GitHubUser
import com.example.data.model.ReadmeResponse
import com.example.data.remote.GitHubApiService
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
}
