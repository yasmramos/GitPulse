package com.example.data.local

import android.content.Context
import com.example.data.model.GitHubBranch
import com.example.data.model.GitHubContentItem
import com.example.data.model.GitHubRepo
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

class BookmarksOfflineRepository(context: Context) {
  private val appContext = context.applicationContext
  private val dir = File(appContext.filesDir, "offline_repos").apply {
    if (!exists()) mkdirs()
  }
  private val readmeCache = ReadmeCache(appContext)
  private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
  private val listType = Types.newParameterizedType(List::class.java, GitHubContentItem::class.java)
  private val listAdapter = moshi.adapter<List<GitHubContentItem>>(listType)

  private fun treeFile(owner: String, repo: String): File {
    val key = "${owner.lowercase()}/${repo.lowercase()}"
    val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
    val hex = digest.joinToString("") { "%02x".format(it) }.take(24)
    return File(dir, "$hex.json")
  }

  fun saveRootContents(owner: String, repo: String, items: List<GitHubContentItem>) {
    try {
      treeFile(owner, repo).writeText(listAdapter.toJson(items), Charsets.UTF_8)
    } catch (_: Exception) { }
  }

  fun loadRootContents(owner: String, repo: String): List<GitHubContentItem>? = try {
    val file = treeFile(owner, repo)
    if (file.exists() && file.length() > 0L) {
      listAdapter.fromJson(file.readText(Charsets.UTF_8))
    } else null
  } catch (_: Exception) {
    null
  }

  fun isSynced(owner: String, repo: String): Boolean {
    return treeFile(owner, repo).exists() || readmeCache.load(owner, repo) != null
  }

  suspend fun syncRepo(apiService: GitHubApiService, owner: String, repo: String): Boolean =
    withContext(Dispatchers.IO) {
      val snapshotCache = AppSnapshotCache.getInstance(appContext)
      snapshotCache.pinRepo(owner, repo)
      var syncedAny = false
      var repoInfo: GitHubRepo? = null
      var branches: List<GitHubBranch> = emptyList()
      var readme: String? = null

      try {
        repoInfo = apiService.getRepository(owner, repo)
        syncedAny = true
      } catch (_: Exception) { }
      try {
        branches = apiService.getBranches(owner, repo)
      } catch (_: Exception) { }
      try {
        val decoded = GitHubFormatters.decodeBase64Content(apiService.getReadme(owner, repo).content)
        if (decoded.isNotBlank()) {
          readmeCache.save(owner, repo, decoded)
          readme = decoded
          syncedAny = true
        }
      } catch (_: Exception) { }
      try {
        val rootItems = apiService.getRootContents(owner, repo)
          .sortedWith(compareBy({ it.type != "dir" }, { it.name.lowercase() }))
        saveRootContents(owner, repo, rootItems)
        syncedAny = true
      } catch (_: Exception) { }

      // The full snapshot is what lets RepoDetailScreen open the repo with no network: without
      // it the screen had no repository object and showed a bare error even though the README
      // and file tree were already on disk.
      if (repoInfo != null) {
        snapshotCache.saveRepoSnapshot(
          owner = owner,
          repo = repo,
          snapshot = CachedRepoSnapshot(repo = repoInfo, branches = branches, readme = readme)
        )
      }
      syncedAny
    }

  fun stats(): Pair<Int, Long> = try {
    val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
    files.size to files.sumOf { it.length() }
  } catch (_: Exception) {
    0 to 0L
  }

  fun clear(): Int = try {
    val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
    var count = 0
    files.forEach { if (it.delete()) count++ }
    count
  } catch (_: Exception) {
    0
  }
}
