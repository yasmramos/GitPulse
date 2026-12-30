package com.example.data.local

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import java.io.File

object GitHubCacheManager {
  const val HTTP_CACHE_SIZE_BYTES = 50L * 1024L * 1024L
  const val IMAGE_CACHE_SIZE_BYTES = 100L * 1024L * 1024L

  @Volatile
  private var coilConfigured = false

  // Offline data lives in filesDir: the OS is free to wipe cacheDir whenever storage is tight,
  // which silently emptied the offline copies exactly when the user had no connection.
  fun httpCacheDir(context: Context): File = durableDir(context, "github_http_cache")

  fun imageCacheDir(context: Context): File = durableDir(context, "image_cache")

  fun snapshotCacheDir(context: Context): File = durableDir(context, "api_snapshots")

  private fun durableDir(context: Context, name: String): File {
    val appCtx = context.applicationContext
    val legacy = File(appCtx.cacheDir, name)
    if (legacy.exists()) deleteDirContents(legacy)
    return File(appCtx.filesDir, name).apply { if (!exists()) mkdirs() }
  }

  fun ensureCoilConfigured(context: Context) {
    if (coilConfigured) return
    synchronized(this) {
      if (coilConfigured) return
      val appCtx = context.applicationContext
      val loader = ImageLoader.Builder(appCtx)
        .memoryCache {
          MemoryCache.Builder(appCtx)
            .maxSizePercent(0.25)
            .build()
        }
        .diskCache {
          DiskCache.Builder()
            .directory(imageCacheDir(appCtx))
            .maxSizeBytes(IMAGE_CACHE_SIZE_BYTES)
            .build()
        }
        .respectCacheHeaders(false)
        .crossfade(true)
        .build()
      Coil.setImageLoader(loader)
      coilConfigured = true
    }
  }

  fun isNetworkConnected(context: Context): Boolean {
    return try {
      val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return true
      val network = cm.activeNetwork ?: return false
      val caps = cm.getNetworkCapabilities(network) ?: return false
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (_: SecurityException) {
      true
    } catch (_: Exception) {
      true
    }
  }

  fun httpCacheStats(context: Context): Pair<Int, Long> = dirStats(httpCacheDir(context))

  fun imageCacheStats(context: Context): Pair<Int, Long> = dirStats(imageCacheDir(context))

  fun clearHttpCache(context: Context): Int = deleteDirContents(httpCacheDir(context))

  fun clearImageCache(context: Context): Int {
    val count = deleteDirContents(imageCacheDir(context))
    runCatching {
      val loader = Coil.imageLoader(context.applicationContext)
      loader.memoryCache?.clear()
    }
    return count
  }

  suspend fun clearAllCaches(context: Context): Int {
    val appCtx = context.applicationContext
    var removed = 0
    removed += clearHttpCache(appCtx)
    removed += clearImageCache(appCtx)
    removed += AppSnapshotCache.getInstance(appCtx).clear()
    removed += ReadmeCache(appCtx).clear()
    removed += BookmarksOfflineRepository(appCtx).clear()
    return removed
  }

  private fun dirStats(dir: File): Pair<Int, Long> = try {
    if (!dir.exists()) {
      0 to 0L
    } else {
      val files = dir.walkTopDown().filter { it.isFile }.toList()
      files.size to files.sumOf { it.length() }
    }
  } catch (_: Exception) {
    0 to 0L
  }

  private fun deleteDirContents(dir: File): Int = try {
    if (!dir.exists()) {
      0
    } else {
      var count = 0
      dir.listFiles()?.forEach { child ->
        if (child.isDirectory) {
          count += deleteDirContents(child)
          child.delete()
        } else if (child.delete()) {
          count++
        }
      }
      count
    }
  } catch (_: Exception) {
    0
  }
}
