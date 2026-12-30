package com.example.data.remote

import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.CacheControl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

/** Raised when the device is offline and the request has no usable copy in the disk cache. */
class OfflineCacheMissException(cause: Throwable? = null) :
  IOException("Sin conexión y sin copia guardada en el dispositivo", cause)

/**
 * Serves GETs from the OkHttp disk cache while offline, and falls back to it when a request
 * fails because the network is unreachable. GitHub answers every request with `no-cache`, so
 * without this the app showed a network error even when the response was already on disk.
 */
internal class OfflineCacheInterceptor(
  private val isOnline: () -> Boolean,
  private val maxStaleDays: Int = DEFAULT_MAX_STALE_DAYS
) : Interceptor {

  private val onlyCached = CacheControl.Builder()
    .onlyIfCached()
    .maxStale(maxStaleDays, TimeUnit.DAYS)
    .build()

  override fun intercept(chain: Interceptor.Chain): Response {
    val request = chain.request()
    if (!request.method.equals("GET", ignoreCase = true)) return chain.proceed(request)
    if (!isOnline()) return cachedOnly(chain, request)

    return try {
      chain.proceed(request)
    } catch (error: IOException) {
      if (request.cacheControl.onlyIfCached) throw error
      cachedOnly(chain, request)
    }
  }

  private fun cachedOnly(chain: Interceptor.Chain, request: Request): Response {
    val cached = try {
      chain.proceed(request.newBuilder().cacheControl(onlyCached).build())
    } catch (error: IOException) {
      throw OfflineCacheMissException(error)
    }
    if (cached.code == UNSATISFIABLE_REQUEST) {
      cached.close()
      throw OfflineCacheMissException()
    }
    return cached
  }

  companion object {
    const val DEFAULT_MAX_STALE_DAYS = 7
    private const val UNSATISFIABLE_REQUEST = 504
  }
}
