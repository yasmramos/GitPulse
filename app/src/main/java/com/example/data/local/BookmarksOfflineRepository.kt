package com.example.data.local

import android.content.Context
import com.example.data.model.GitHubBranch
import com.example.data.model.GitHubContentItem
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubTreeEntry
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

  private fun metaFile(owner: String, repo: String): File =
    File(dir, "${treeFile(owner, repo).name.removeSuffix(".json")}.meta")

  /** When the user (or the automatic refresh) last downloaded this repo for offline use. */
  fun lastSyncedAt(owner: String, repo: String): Long? = try {
    val file = metaFile(owner, repo)
    if (file.exists()) file.readText(Charsets.UTF_8).trim().toLongOrNull() else null
  } catch (_: Exception) {
    null
  }

  private fun saveLastSyncedAt(owner: String, repo: String) {
    try {
      metaFile(owner, repo).writeText(System.currentTimeMillis().toString(), Charsets.UTF_8)
    } catch (_: Exception) { }
  }

  private fun treeKey(owner: String, repo: String, branch: String) =
    "tree:${owner.lowercase()}/${repo.lowercase()}:${branch.lowercase()}"

  suspend fun saveTree(owner: String, repo: String, branch: String, entries: List<GitHubTreeEntry>) {
    if (entries.size > MAX_TREE_ENTRIES) return
    AppSnapshotCache.getInstance(appContext)
      .saveList(treeKey(owner, repo, branch), entries, GitHubTreeEntry::class.java)
  }

  /**
   * Directory listing rebuilt from the saved git tree. One recursive tree request during the
   * sync is what makes every folder of the repository browsable offline, instead of only the
   * root listing that [saveRootContents] keeps.
   */
  suspend fun contentsFromTree(
    owner: String,
    repo: String,
    branch: String,
    path: String
  ): List<GitHubContentItem>? {
    val entries = AppSnapshotCache.getInstance(appContext)
      .loadList(treeKey(owner, repo, branch), GitHubTreeEntry::class.java)
      ?.value
      ?: return null
    return contentsForPath(entries, path)
  }

  /**
   * Single place that decides where the file listing of [path] comes from when the network fails.
   * It used to live inline in the detail screen, and every new source (root copy, tree) had to be
   * remembered there; a missed branch is exactly what left the Código tab showing a 504.
   */
  suspend fun loadContentsFallback(
    owner: String,
    repo: String,
    branch: String,
    path: String
  ): List<GitHubContentItem>? {
    val snapshotCache = AppSnapshotCache.getInstance(appContext)
    snapshotCache.loadDirContents(owner, repo, branch, path)?.value?.let { return it }
    if (branch.isNotBlank()) {
      snapshotCache.loadDirContents(owner, repo, "", path)?.value?.let { return it }
    }
    if (path.isBlank()) {
      loadRootContents(owner, repo)?.let { return it }
    }
    return contentsFromTree(owner, repo, branch, path)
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
      var rootItems: List<GitHubContentItem>? = null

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
        rootItems = apiService.getRootContents(owner, repo)
          .sortedWith(compareBy({ it.type != "dir" }, { it.name.lowercase() }))
        saveRootContents(owner, repo, rootItems)
        syncedAny = true
      } catch (_: Exception) { }

      val defaultBranch = repoInfo?.defaultBranch.orEmpty()
      if (rootItems != null) {
        snapshotCache.saveDirContents(owner, repo, defaultBranch, "", rootItems)
        if (defaultBranch.isNotBlank()) {
          snapshotCache.saveDirContents(owner, repo, "", "", rootItems)
        }
      }
      if (repoInfo != null) {
        try {
          val tree = apiService.getTree(owner, repo, defaultBranch.ifBlank { "HEAD" })
          if (tree.tree.isNotEmpty()) saveTree(owner, repo, defaultBranch, tree.tree)
        } catch (_: Exception) { }
        // The detail tabs only filled their cache when the user opened them, so a repo saved
        // offline showed errors there. One page per tab is enough to read them with no network.
        try {
          snapshotCache.saveCommits(
            owner, repo, defaultBranch,
            apiService.getCommits(owner, repo, sha = defaultBranch.ifBlank { null })
          )
        } catch (_: Exception) { }
        try {
          snapshotCache.saveIssues(owner, repo, "open", apiService.getIssues(owner, repo, state = "open", perPage = 50))
        } catch (_: Exception) { }
        try {
          snapshotCache.saveWorkflowRuns(owner, repo, apiService.getWorkflowRuns(owner, repo).workflowRuns)
        } catch (_: Exception) { }
        try {
          snapshotCache.saveReleases(owner, repo, apiService.getReleases(owner, repo))
        } catch (_: Exception) { }
      }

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
      if (syncedAny) saveLastSyncedAt(owner, repo)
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

  companion object {
    private const val MAX_TREE_ENTRIES = 20_000

    /** Keeps only the direct children of [path] so a tree entry looks like a contents entry. */
    fun contentsForPath(entries: List<GitHubTreeEntry>, path: String): List<GitHubContentItem>? {
      val prefix = path.trim('/').let { if (it.isEmpty()) "" else "$it/" }
      val items = entries.mapNotNull { entry ->
        if (entry.type != "blob" && entry.type != "tree") return@mapNotNull null
        if (!entry.path.startsWith(prefix)) return@mapNotNull null
        val name = entry.path.removePrefix(prefix)
        if (name.isEmpty() || name.contains('/')) return@mapNotNull null
        GitHubContentItem(
          name = name,
          path = entry.path,
          type = if (entry.type == "tree") "dir" else "file",
          size = entry.size
        )
      }
      if (items.isEmpty()) return null
      return items.sortedWith(compareBy({ it.type != "dir" }, { it.name.lowercase() }))
    }
  }
}
