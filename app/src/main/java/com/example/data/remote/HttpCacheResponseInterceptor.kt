package com.example.data.remote

import okhttp3.Interceptor
import okhttp3.Response

/** Replaces GitHub's `no-cache` headers with the freshness rules in [HttpCachePolicy]. */
internal class HttpCacheResponseInterceptor : Interceptor {
  override fun intercept(chain: Interceptor.Chain): Response {
    val request = chain.request()
    val response = chain.proceed(request)
    if (!request.method.equals("GET", ignoreCase = true) || !response.isSuccessful) return response
    val cacheControl = HttpCachePolicy.cacheControlHeader(request.url.encodedPath) ?: return response
    return response.newBuilder()
      .removeHeader("Pragma")
      .header("Cache-Control", cacheControl)
      .build()
  }
}
