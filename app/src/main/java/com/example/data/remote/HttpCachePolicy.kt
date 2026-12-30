package com.example.data.remote

/**
 * Freshness rules for successful GitHub API GETs stored by the OkHttp disk cache.
 * A null result means the response must not be stored at all: archive and asset
 * downloads are tens of megabytes and would evict every useful entry from the
 * 50 MB cache while also keeping dead weight on disk.
 */
internal object HttpCachePolicy {
  private const val VOLATILE_MAX_AGE_SECONDS = 20
  private const val SLOW_MAX_AGE_SECONDS = 300
  private const val DEFAULT_MAX_AGE_SECONDS = 120

  /**
   * Cache-Control written for responses we may store. It must be `public`: OkHttp refuses to
   * keep a response to a request that carried `Authorization` unless it is public, s-maxage or
   * must-revalidate, so the previous `private, max-age=...` silently disabled the disk cache
   * for every signed-in user. The cache directory is app-private, so `public` exposes nothing.
   */
  fun cacheControlHeader(path: String): String? {
    val maxAge = maxAgeSeconds(path) ?: return null
    return "public, max-age=$maxAge"
  }

  fun maxAgeSeconds(path: String): Int? {
    if (isDownload(path)) return null
    return when {
      isVolatile(path) -> VOLATILE_MAX_AGE_SECONDS
      isSlowMoving(path) -> SLOW_MAX_AGE_SECONDS
      else -> DEFAULT_MAX_AGE_SECONDS
    }
  }

  private fun isDownload(path: String): Boolean =
    path.contains("/zipball/") ||
      path.contains("/tarball/") ||
      path.contains("/releases/assets/") ||
      (path.contains("/actions/artifacts/") && path.endsWith("/zip"))

  private fun isVolatile(path: String): Boolean =
    path.endsWith("/notifications") ||
      path.endsWith("/rate_limit") ||
      path.endsWith("/user") ||
      path.contains("/events") ||
      path.contains("/actions/runs")

  private fun isSlowMoving(path: String): Boolean =
    path.contains("/commits/") ||
      path.contains("/git/trees/") ||
      path.contains("/compare/") ||
      path.contains("/releases")
}
