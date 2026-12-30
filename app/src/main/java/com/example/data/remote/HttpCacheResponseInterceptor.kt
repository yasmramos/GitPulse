package com.example.data.remote

import okhttp3.Interceptor
import okhttp3.Response

/** Replaces GitHub's `no-cache` headers with the freshness rules in [HttpCachePolicy]. */
internal class HttpCacheResponseInterceptor : Interceptor {
  override fun intercept(chain: Interceptor.Chain): Response {
    val request = chain.request()
    val response = chain.proceed(request)
    val cacheable = response.isSuccessful || response.code == NOT_MODIFIED
    if (!request.method.equals("GET", ignoreCase = true) || !cacheable) return response
    val cacheControl = HttpCachePolicy.cacheControlHeader(request.url.encodedPath) ?: return response
    // 304s are merged into the stored entry, so they need the same header: GitHub answers them
    // with `no-cache`, which would make the merged entry unusable offline afterwards.
    return response.newBuilder()
      .removeHeader("Pragma")
      .header("Cache-Control", cacheControl)
      .build()
  }

  private companion object {
    const val NOT_MODIFIED = 304
  }
}
