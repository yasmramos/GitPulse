package com.example.data.local

import android.content.Context
import android.util.LruCache
import com.example.data.model.ContributionCalendar
import com.example.data.model.GitHubBranch
import com.example.data.model.GitHubContentItem
import com.example.data.model.GitHubOrg
import com.example.data.model.GitHubProjectV2
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubUser
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import java.security.MessageDigest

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

class AppSnapshotCache private constructor(context: Context) {

  private val dir = File(context.applicationContext.cacheDir, "api_snapshots").apply {
    if (!exists()) mkdirs()
  }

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

  fun <T> save(key: String, value: T, rawClass: Class<T>) {
    try {
      val adapter = moshi.adapter(rawClass)
      val payload = adapter.toJson(value)
      writeRaw(key, payload)
    } catch (_: Exception) { }
  }

  fun <T> load(
    key: String,
    rawClass: Class<T>,
    freshTtlMs: Long = DEFAULT_FRESH_TTL_MS,
    maxStaleMs: Long = DEFAULT_MAX_STALE_MS
  ): CacheLookupResult<T>? {
    return try {
      val entry = readRaw(key, maxStaleMs) ?: return null
      val adapter = moshi.adapter(rawClass)
      val parsed = adapter.fromJson(entry.payloadJson) ?: return null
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

  fun <T> saveList(key: String, items: List<T>, elementClass: Class<T>) {
    try {
      val type = Types.newParameterizedType(List::class.java, elementClass)
      val adapter = moshi.adapter<List<T>>(type)
      val payload = adapter.toJson(items)
      writeRaw(key, payload)
    } catch (_: Exception) { }
  }

  fun <T> loadList(
    key: String,
    elementClass: Class<T>,
    freshTtlMs: Long = DEFAULT_FRESH_TTL_MS,
    maxStaleMs: Long = DEFAULT_MAX_STALE_MS
  ): CacheLookupResult<List<T>>? {
    return try {
      val entry = readRaw(key, maxStaleMs) ?: return null
      val type = Types.newParameterizedType(List::class.java, elementClass)
      val adapter = moshi.adapter<List<T>>(type)
      val parsed = adapter.fromJson(entry.payloadJson) ?: return null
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

  fun saveRepoSnapshot(owner: String, repo: String, snapshot: CachedRepoSnapshot) {
    save("repo:${owner.lowercase()}/${repo.lowercase()}", snapshot, CachedRepoSnapshot::class.java)
  }

  fun loadRepoSnapshot(
    owner: String,
    repo: String,
    freshTtlMs: Long = 3L * 60_000L
  ): CacheLookupResult<CachedRepoSnapshot>? =
    load("repo:${owner.lowercase()}/${repo.lowercase()}", CachedRepoSnapshot::class.java, freshTtlMs)

  fun saveDirContents(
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

  fun loadDirContents(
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

  fun saveFileContent(
    owner: String,
    repo: String,
    branch: String,
    path: String,
    sha: String?,
    content: String
  ) {
    save(
      key = "file:${owner.lowercase()}/${repo.lowercase()}:$branch:$path",
      value = CachedFileContent(sha = sha, content = content),
      rawClass = CachedFileContent::class.java
    )
  }

  fun loadFileContent(
    owner: String,
    repo: String,
    branch: String,
    path: String,
    freshTtlMs: Long = 30L * 60_000L
  ): CacheLookupResult<CachedFileContent>? =
    load(
      key = "file:${owner.lowercase()}/${repo.lowercase()}:$branch:$path",
      rawClass = CachedFileContent::class.java,
      freshTtlMs = freshTtlMs
    )

  private fun writeRaw(key: String, payloadJson: String) {
    val now = System.currentTimeMillis()
    memoryCache.put(key, CacheEntry(now, payloadJson))
    val file = keyFile(key)
    val envelope = CachedEnvelope(savedAtMs = now, payloadJson = payloadJson)
    file.writeText(envelopeAdapter.toJson(envelope), Charsets.UTF_8)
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
    if ((now - envelope.savedAtMs) > maxStaleMs) {
      file.delete()
      return null
    }
    val entry = CacheEntry(envelope.savedAtMs, envelope.payloadJson)
    memoryCache.put(key, entry)
    return entry
  }

  private fun pruneIfNeeded() {
    try {
      val files = dir.listFiles()?.filter { it.isFile } ?: return
      val totalBytes = files.sumOf { it.length() }
      if (files.size <= MAX_FILES && totalBytes <= MAX_DISK_BYTES) return
      val sorted = files.sortedBy { it.lastModified() }
      var currentCount = files.size
      var currentBytes = totalBytes
      for (file in sorted) {
        if (currentCount <= MAX_FILES && currentBytes <= MAX_DISK_BYTES) break
        val len = file.length()
        if (file.delete()) {
          currentCount--
          currentBytes -= len
        }
      }
    } catch (_: Exception) { }
  }

  fun stats(): Pair<Int, Long> = try {
    val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
    files.size to files.sumOf { it.length() }
  } catch (_: Exception) {
    0 to 0L
  }

  fun clear(): Int {
    memoryCache.evictAll()
    return try {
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
    private const val MAX_FILES = 350
    private const val MAX_DISK_BYTES = 25L * 1024L * 1024L

    @Volatile
    private var INSTANCE: AppSnapshotCache? = null

    fun getInstance(context: Context): AppSnapshotCache =
      INSTANCE ?: synchronized(this) {
        INSTANCE ?: AppSnapshotCache(context.applicationContext).also { INSTANCE = it }
      }
  }
}
