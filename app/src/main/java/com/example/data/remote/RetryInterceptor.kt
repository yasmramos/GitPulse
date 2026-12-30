package com.example.data.remote

import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Retries idempotent GETs on transient failures (502/503/504 and network errors) with
 * exponential backoff. GitHub occasionally returns 5xx under load and the app otherwise
 * shows a hard error for something that succeeds 500 ms later.
 */
internal class RetryInterceptor(
  private val maxRetries: Int = 2,
  private val baseDelayMs: Long = 500L,
  private val sleeper: (Long) -> Unit = { TimeUnit.MILLISECONDS.sleep(it) }
) : Interceptor {

  override fun intercept(chain: Interceptor.Chain): Response {
    val request = chain.request()
    if (!request.method.equals("GET", ignoreCase = true) || request.cacheControl.onlyIfCached) {
      return chain.proceed(request)
    }

    var attempt = 0
    while (true) {
      try {
        val response = chain.proceed(request)
        if (attempt >= maxRetries || response.code !in RETRYABLE_CODES) return response
        val retryAfterMs = response.header("Retry-After")?.toLongOrNull()?.times(1000)
        response.close()
        sleeper(delayFor(attempt, retryAfterMs))
      } catch (error: IOException) {
        if (attempt >= maxRetries) throw error
        sleeper(delayFor(attempt, retryAfterMs = null))
      }
      attempt++
    }
  }

  private fun delayFor(attempt: Int, retryAfterMs: Long?): Long =
    (retryAfterMs ?: (baseDelayMs shl attempt)).coerceAtMost(MAX_DELAY_MS)

  companion object {
    private const val MAX_DELAY_MS = 5_000L
    private val RETRYABLE_CODES = setOf(502, 503, 504)
  }
}
