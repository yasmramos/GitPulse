package com.example.data.local

import android.content.Context
import java.io.File
import java.security.MessageDigest

class ReadmeCache(context: Context) {
  private val dir = File(context.filesDir, "readme_cache").apply {
    if (!exists()) mkdirs()
  }

  private fun cacheFile(owner: String, repo: String): File {
    val key = "${owner.lowercase()}/${repo.lowercase()}"
    val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
    val hex = digest.joinToString("") { "%02x".format(it) }.take(24)
    return File(dir, "$hex.md")
  }

  fun save(owner: String, repo: String, markdown: String) {
    if (markdown.isBlank()) return
    try {
      cacheFile(owner, repo).writeText(markdown, Charsets.UTF_8)
    } catch (_: Exception) { }
  }

  fun load(owner: String, repo: String): String? = try {
    val file = cacheFile(owner, repo)
    if (file.exists() && file.length() > 0L) file.readText(Charsets.UTF_8) else null
  } catch (_: Exception) {
    null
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
