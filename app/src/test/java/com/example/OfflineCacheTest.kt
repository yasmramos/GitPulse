package com.example

import com.example.data.remote.HttpCachePolicy
import com.example.data.remote.HttpCacheResponseInterceptor
import com.example.data.remote.OfflineCacheInterceptor
import com.example.data.remote.OfflineCacheMissException
import java.io.File
import java.util.concurrent.TimeUnit
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OfflineCacheTest {

  @get:Rule
  val temp = TemporaryFolder()

  private lateinit var server: MockWebServer
  private lateinit var cache: Cache

  @Before
  fun setUp() {
    server = MockWebServer()
    server.start()
    cache = Cache(File(temp.newFolder(), "http"), 5L * 1024L * 1024L)
  }

  @After
  fun tearDown() {
    runCatching { server.shutdown() }
    cache.close()
  }

  private fun client(online: Boolean): OkHttpClient = OkHttpClient.Builder()
    .cache(cache)
    .addInterceptor(OfflineCacheInterceptor(isOnline = { online }))
    .addNetworkInterceptor(HttpCacheResponseInterceptor())
    .build()

  private fun authorizedRequest(path: String): Request = Request.Builder()
    .url(server.url(path))
    .header("Authorization", "Bearer token")
    .build()

  @Test
  fun `authorized response is stored and reused while offline`() {
    val body = """{"full_name":"yasmramos/GitPulse"}"""
    server.enqueue(MockResponse().setBody(body))

    client(online = true).newCall(authorizedRequest("/repos/yasmramos/GitPulse")).execute().use {
      assertEquals(200, it.code)
      assertEquals("public, max-age=120", it.header("Cache-Control"))
    }

    server.shutdown()

    client(online = false).newCall(authorizedRequest("/repos/yasmramos/GitPulse")).execute().use {
      assertEquals(200, it.code)
      assertEquals(body, it.body?.string())
    }
  }

  @Test
  fun `response is reused when the network fails mid-session`() {
    server.enqueue(MockResponse().setBody("cached"))
    client(online = true).newCall(authorizedRequest("/user/repos")).execute().use {
      assertEquals(200, it.code)
    }

    server.shutdown()

    // isOnline() still reports true, so the fallback has to recover from the IOException.
    client(online = true).newCall(authorizedRequest("/user/repos")).execute().use {
      assertEquals(200, it.code)
      assertEquals("cached", it.body?.string())
    }
  }

  @Test
  fun `entry survives a 304 revalidation and is still served offline`() {
    server.enqueue(
      MockResponse()
        .setBody("body-v1")
        .setHeader("ETag", "\"v1\"")
        .setHeader("Cache-Control", "no-cache")
    )
    val request = authorizedRequest("/repos/yasmramos/GitPulse")

    client(online = true).newCall(request).execute().use { assertEquals(200, it.code) }

    server.enqueue(
      MockResponse()
        .setResponseCode(304)
        .setHeader("ETag", "\"v1\"")
        .setHeader("Cache-Control", "no-cache")
    )
    val revalidate = request.newBuilder()
      .cacheControl(CacheControl.Builder().maxAge(0, TimeUnit.SECONDS).build())
      .build()
    client(online = true).newCall(revalidate).execute().use { assertEquals(200, it.code) }

    server.shutdown()

    client(online = false).newCall(request).execute().use {
      assertEquals(200, it.code)
      assertEquals("body-v1", it.body?.string())
    }
  }

  @Test
  fun `missing offline copy reports a dedicated error`() {
    server.shutdown()
    try {
      client(online = false).newCall(authorizedRequest("/repos/unknown/repo")).execute()
      fail("Expected OfflineCacheMissException")
    } catch (expected: OfflineCacheMissException) {
      assertTrue(expected is java.io.IOException)
    }
  }

  @Test
  fun `cache policy marks api responses as storable and skips downloads`() {
    assertEquals("public, max-age=120", HttpCachePolicy.cacheControlHeader("/repos/o/r"))
    assertEquals("public, max-age=20", HttpCachePolicy.cacheControlHeader("/notifications"))
    assertEquals("public, max-age=300", HttpCachePolicy.cacheControlHeader("/repos/o/r/commits/main"))
    assertNull(HttpCachePolicy.cacheControlHeader("/repos/o/r/zipball/main"))
    assertNull(HttpCachePolicy.cacheControlHeader("/repos/o/r/releases/assets/42"))
    assertNull(HttpCachePolicy.cacheControlHeader("/repos/o/r/actions/artifacts/7/zip"))
  }
}
