package com.example.data.local

import android.content.Context
import android.util.LruCache
import androidx.annotation.VisibleForTesting
import com.example.data.model.ContributionCalendar
import com.example.data.model.GitHubBranch
import com.example.data.model.GitHubCommitItem
import com.example.data.model.GitHubContentItem
import com.example.data.model.GitHubIssue
import com.example.data.model.GitHubOrg
import com.example.data.model.GitHubProjectV2
import com.example.data.model.GitHubRelease
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubUser
import com.example.data.model.GitHubWorkflowRun
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@JsonClass(generateAdapter = true)
data class CachedRepoSnapshot(
  @Json(name = "repo") val repo: GitHubRepo,
  @Json(name = "branches") val branches: List<GitHubBranch> = emptyList(),
  @Json(name = "readme") val readme: String? = null
)

@JsonClass(generateAdapter = true)
data class CachedHomeSummary(
  @Json(name = "user") val user: GitHubUser? = null,
  @Json(name = "orgs") val orgs: List<GitHubOrg> = emptyList(),
  @Json(name = "open_issues_count") val openIssuesCount: Int? = null,
  @Json(name = "open_prs_count") val openPrsCount: Int? = null
)

@JsonClass(generateAdapter = true)
data class CachedUserProfileBundle(
  @Json(name = "user") val user: GitHubUser,
  @Json(name = "repos") val repos: List<GitHubRepo> = emptyList(),
  @Json(name = "org_members") val orgMembers: List<GitHubUser> = emptyList(),
  @Json(name = "org_projects") val orgProjects: List<GitHubProjectV2> = emptyList(),
  @Json(name = "calendar") val calendar: ContributionCalendar? = null,
  @Json(name = "is_following") val isFollowing: Boolean = false,
  @Json(name = "is_own_profile") val isOwnProfile: Boolean = false
)

@JsonClass(generateAdapter = true)
data class CachedFileContent(
  @Json(name = "sha") val sha: String? = null,
  @Json(name = "content") val content: String
)

@JsonClass(generateAdapter = true)
data class CachedEnvelope(
  @Json(name = "saved_at_ms") val savedAtMs: Long,
  @Json(name = "payload_json") val payloadJson: String
)

data class CacheLookupResult<T>(
  val value: T,
  val isFresh: Boolean,
  val savedAtMs: Long
)

class AppSnapshotCache private constructor(
  context: Context,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

  private val dir = GitHubCacheManager.snapshotCacheDir(context)

  private val moshi: Moshi = Moshi.Builder()
    .addLast(KotlinJsonAdapterFactory())
    .build()

  private val envelopeAdapter = moshi.adapter(CachedEnvelope::class.java)
  private val memoryCache = LruCache<String, CacheEntry>(80)

  private data class CacheEntry(
    val savedAtMs: Long,
    val payloadJson: String
  )

  private fun keyFile(key: String): File {
    val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
    val hex = digest.joinToString("") { "%02x".format(it) }.take(28)
    return File(dir, "$hex.json")
  }

  private val pinnedFile = File(dir, PINNED_INDEX_NAME)

  /** Keys that must survive pruning and staleness, typically repositories saved by the user. */
  private fun pinnedKeys(): Set<String> = try {
    if (!pinnedFile.exists()) emptySet()
    else pinnedFile.readLines(Charsets.UTF_8).filter { it.isNotBlank() }.toSet()
  } catch (_: Exception) {
    emptySet()
  }

  private fun writePinnedKeys(keys: Set<String>) {
    try {
      if (keys.isEmpty()) pinnedFile.delete()
      else pinnedFile.writeText(keys.sorted().joinToString("\n"), Charsets.UTF_8)
    } catch (_: Exception) { }
  }

  private fun isPinnedKey(key: String): Boolean = key in pinnedKeys()

  /**
   * `dir:owner/repo:branch:path`, `file:owner/repo:...` and `tree:owner/repo:branch` all start
   * with their repository slug, so pinning a repo protects every entry of that repo instead of
   * only the `repo:` snapshot. Without this the file tree of a saved repository was pruned or
   * expired after a week and the repo stopped opening offline.
   */
  private fun repoSlugOf(key: String): String? {
    val kindEnd = key.indexOf(':')
    if (kindEnd <= 0) return null
    val rest = key.substring(kindEnd + 1)
    val slugEnd = rest.indexOf(':')
    return (if (slugEnd < 0) rest else rest.substring(0, slugEnd)).lowercase()
  }

  private fun isRepoPinned(key: String): Boolean {
    val slug = repoSlugOf(key) ?: return false
    return "repo:$slug" in pinnedKeys()
  }

  private fun addPinnedKey(key: String) {
    val keys = pinnedKeys().toMutableSet()
    if (keys.add(key)) writePinnedKeys(keys)
  }

  suspend fun setPinned(key: String, pinned: Boolean) = withContext(ioDispatcher) {
    val keys = pinnedKeys().toMutableSet()
    val changed = if (pinned) keys.add(key) else keys.remove(key)
    if (changed) writePinnedKeys(keys)
  }

  suspend fun isPinned(key: String): Boolean = withContext(ioDispatcher) { isPinnedKey(key) }

  suspend fun pinRepo(owner: String, repo: String) = setPinned(repoKey(owner, repo), true)

  suspend fun unpinRepo(owner: String, repo: String) = withContext(ioDispatcher) {
    val slug = "${owner.lowercase()}/${repo.lowercase()}"
    val keys = pinnedKeys().filterNot { repoSlugOf(it) == slug }.toSet()
    writePinnedKeys(keys)
  }

  private fun repoKey(owner: String, repo: String) = "repo:${owner.lowercase()}/${repo.lowercase()}"

  suspend fun <T> save(key: String, value: T, rawClass: Class<T>) = withContext(ioDispatcher) {
    try {
      val adapter = moshi.adapter(rawClass)
      val payload = adapter.toJson(value)
      writeRaw(key, payload)
    } catch (_: Exception) { }
  }

  suspend fun <T> load(
    key: String,
    rawClass: Class<T>,
    freshTtlMs: Long = DEFAULT_FRESH_TTL_MS,
    maxStaleMs: Long = DEFAULT_MAX_STALE_MS
  ): CacheLookupResult<T>? = withContext(ioDispatcher) {
    try {
      val entry = readRaw(key, maxStaleMs) ?: return@withContext null
      val adapter = moshi.adapter(rawClass)
      val parsed = adapter.fromJson(entry.payloadJson) ?: return@withContext null
      val age = (System.currentTimeMillis() - entry.savedAtMs).coerceAtLeast(0L)
      CacheLookupResult(
        value = parsed,
        isFresh = age <= freshTtlMs,
        savedAtMs = entry.savedAtMs
      )
    } catch (_: Exception) {
      null
    }
  }

  suspend fun <T> saveList(key: String, items: List<T>, elementClass: Class<T>) =
    withContext(ioDispatcher) {
      try {
        val type = Types.newParameterizedType(List::class.java, elementClass)
        val adapter = moshi.adapter<List<T>>(type)
        val payload = adapter.toJson(items)
        writeRaw(key, payload)
      } catch (_: Exception) { }
    }

  suspend fun <T> loadList(
    key: String,
    elementClass: Class<T>,
    freshTtlMs: Long = DEFAULT_FRESH_TTL_MS,
    maxStaleMs: Long = DEFAULT_MAX_STALE_MS
  ): CacheLookupResult<List<T>>? = withContext(ioDispatcher) {
    try {
      val entry = readRaw(key, maxStaleMs) ?: return@withContext null
      val type = Types.newParameterizedType(List::class.java, elementClass)
      val adapter = moshi.adapter<List<T>>(type)
      val parsed = adapter.fromJson(entry.payloadJson) ?: return@withContext null
      val age = (System.currentTimeMillis() - entry.savedAtMs).coerceAtLeast(0L)
      CacheLookupResult(
        value = parsed,
        isFresh = age <= freshTtlMs,
        savedAtMs = entry.savedAtMs
      )
    } catch (_: Exception) {
      null
    }
  }

  suspend fun saveRepoSnapshot(owner: String, repo: String, snapshot: CachedRepoSnapshot) {
    save(repoKey(owner, repo), snapshot, CachedRepoSnapshot::class.java)
  }

  suspend fun loadRepoSnapshot(
    owner: String,
    repo: String,
    freshTtlMs: Long = 3L * 60_000L
  ): CacheLookupResult<CachedRepoSnapshot>? =
    load(repoKey(owner, repo), CachedRepoSnapshot::class.java, freshTtlMs)

  suspend fun saveDirContents(
    owner: String,
    repo: String,
    branch: String,
    path: String,
    items: List<GitHubContentItem>
  ) {
    saveList(
      key = "dir:${owner.lowercase()}/${repo.lowercase()}:$branch:$path",
      items = items,
      elementClass = GitHubContentItem::class.java
    )
  }

  suspend fun loadDirContents(
    owner: String,
    repo: String,
    branch: String,
    path: String,
    freshTtlMs: Long = 5L * 60_000L
  ): CacheLookupResult<List<GitHubContentItem>>? =
    loadList(
      key = "dir:${owner.lowercase()}/${repo.lowercase()}:$branch:$path",
      elementClass = GitHubContentItem::class.java,
      freshTtlMs = freshTtlMs
    )

  private fun repoScope(owner: String, repo: String) = "${owner.lowercase()}/${repo.lowercase()}"

  fun commitsKey(owner: String, repo: String, branch: String) =
    "commits:${repoScope(owner, repo)}:$branch"

  fun issuesKey(owner: String, repo: String, state: String) =
    "issues:${repoScope(owner, repo)}:$state"

  fun workflowsKey(owner: String, repo: String) = "workflows:${repoScope(owner, repo)}"

  fun releasesKey(owner: String, repo: String) = "releases:${repoScope(owner, repo)}"

  suspend fun saveCommits(
    owner: String,
    repo: String,
    branch: String,
    items: List<GitHubCommitItem>
  ) = saveList(commitsKey(owner, repo, branch), items, GitHubCommitItem::class.java)

  suspend fun loadCommits(owner: String, repo: String, branch: String) =
    loadList(commitsKey(owner, repo, branch), GitHubCommitItem::class.java)

  suspend fun saveIssues(owner: String, repo: String, state: String, items: List<GitHubIssue>) =
    saveList(issuesKey(owner, repo, state), items, GitHubIssue::class.java)

  suspend fun loadIssues(owner: String, repo: String, state: String) =
    loadList(issuesKey(owner, repo, state), GitHubIssue::class.java)

  suspend fun saveWorkflowRuns(owner: String, repo: String, runs: List<GitHubWorkflowRun>) =
    saveList(workflowsKey(owner, repo), runs, GitHubWorkflowRun::class.java)

  suspend fun loadWorkflowRuns(owner: String, repo: String) =
    loadList(workflowsKey(owner, repo), GitHubWorkflowRun::class.java)

  suspend fun saveReleases(owner: String, repo: String, releases: List<GitHubRelease>) =
    saveList(releasesKey(owner, repo), releases, GitHubRelease::class.java)

  suspend fun loadReleases(owner: String, repo: String) =
    loadList(releasesKey(owner, repo), GitHubRelease::class.java)

  private fun fileKey(owner: String, repo: String, branch: String, path: String) =
    "file:${repoScope(owner, repo)}:$branch:$path"

  /**
   * Cheap existence check (no JSON parsing) so the file list can flag the entries that were never
   * downloaded and therefore cannot be opened without network.
   */
  fun hasFileContent(owner: String, repo: String, branch: String, path: String): Boolean {
    val key = fileKey(owner, repo, branch, path)
    return memoryCache.get(key) != null || keyFile(key).exists()
  }

  suspend fun saveFileContent(
    owner: String,
    repo: String,
    branch: String,
    path: String,
    sha: String?,
    content: String
  ) {
    save(
      key = fileKey(owner, repo, branch, path),
      value = CachedFileContent(sha = sha, content = content),
      rawClass = CachedFileContent::class.java
    )
  }

  suspend fun loadFileContent(
    owner: String,
    repo: String,
    branch: String,
    path: String,
    freshTtlMs: Long = 30L * 60_000L
  ): CacheLookupResult<CachedFileContent>? =
    load(
      key = fileKey(owner, repo, branch, path),
      rawClass = CachedFileContent::class.java,
      freshTtlMs = freshTtlMs
    )

  private fun writeRaw(key: String, payloadJson: String) {
    val now = System.currentTimeMillis()
    memoryCache.put(key, CacheEntry(now, payloadJson))
    val file = keyFile(key)
    val envelope = CachedEnvelope(savedAtMs = now, payloadJson = payloadJson)
    file.writeText(envelopeAdapter.toJson(envelope), Charsets.UTF_8)
    if (isRepoPinned(key)) addPinnedKey(key)
    pruneIfNeeded()
  }

  private fun readRaw(key: String, maxStaleMs: Long): CacheEntry? {
    val now = System.currentTimeMillis()
    memoryCache.get(key)?.let { mem ->
      if ((now - mem.savedAtMs) <= maxStaleMs) return mem
      memoryCache.remove(key)
    }
    val file = keyFile(key)
    if (!file.exists() || file.length() == 0L) return null
    val envelope = envelopeAdapter.fromJson(file.readText(Charsets.UTF_8)) ?: return null
    val effectiveMaxStale = if (isPinnedKey(key)) Long.MAX_VALUE else maxStaleMs
    if ((now - envelope.savedAtMs) > effectiveMaxStale) {
      file.delete()
      return null
    }
    val entry = CacheEntry(envelope.savedAtMs, envelope.payloadJson)
    memoryCache.put(key, entry)
    return entry
  }

  private fun pruneIfNeeded() {
    try {
      val files = dir.listFiles()?.filter { it.isFile && it.name != PINNED_INDEX_NAME } ?: return
      val totalBytes = files.sumOf { it.length() }
      if (files.size <= MAX_FILES && totalBytes <= MAX_DISK_BYTES) return
      val protectedNames = pinnedKeys().mapTo(HashSet()) { keyFile(it).name }
      val sorted = files.sortedBy { it.lastModified() }
      var currentCount = files.size
      var currentBytes = totalBytes
      for (file in sorted) {
        if (currentCount <= MAX_FILES && currentBytes <= MAX_DISK_BYTES) break
        if (file.name in protectedNames) continue
        val len = file.length()
        if (file.delete()) {
          currentCount--
          currentBytes -= len
        }
      }
    } catch (_: Exception) { }
  }

  suspend fun stats(): Pair<Int, Long> = withContext(ioDispatcher) {
    try {
      val files = dir.listFiles()?.filter { it.isFile && it.name != PINNED_INDEX_NAME }.orEmpty()
      files.size to files.sumOf { it.length() }
    } catch (_: Exception) {
      0 to 0L
    }
  }

  suspend fun clear(): Int = withContext(ioDispatcher) {
    memoryCache.evictAll()
    pinnedFile.delete()
    try {
      val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
      var count = 0
      files.forEach { if (it.delete()) count++ }
      count
    } catch (_: Exception) {
      0
    }
  }

  companion object {
    const val DEFAULT_FRESH_TTL_MS = 3L * 60_000L
    const val DEFAULT_MAX_STALE_MS = 7L * 24L * 60L * 60L * 1000L
    private const val PINNED_INDEX_NAME = "pinned.keys"
    private const val MAX_FILES = 350
    private const val MAX_DISK_BYTES = 25L * 1024L * 1024L

    @Volatile
    private var INSTANCE: AppSnapshotCache? = null

    @VisibleForTesting
    internal fun createForTest(context: Context, ioDispatcher: CoroutineDispatcher): AppSnapshotCache =
      AppSnapshotCache(context.applicationContext, ioDispatcher)

    fun getInstance(context: Context): AppSnapshotCache =
      INSTANCE ?: synchronized(this) {
        INSTANCE ?: AppSnapshotCache(context.applicationContext).also { INSTANCE = it }
      }
  }
}
