package com.example

import com.example.data.remote.RetryInterceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RetryInterceptorTest {

  private lateinit var server: MockWebServer
  private val delays = mutableListOf<Long>()

  @Before
  fun setUp() {
    server = MockWebServer()
    server.start()
    delays.clear()
  }

  @After
  fun tearDown() {
    server.shutdown()
  }

  private fun client(): OkHttpClient = OkHttpClient.Builder()
    .retryOnConnectionFailure(false)
    .addInterceptor(RetryInterceptor(sleeper = { delays += it }))
    .build()

  private fun get(path: String = "/repos/octocat/hello") =
    client().newCall(Request.Builder().url(server.url(path)).build()).execute()

  @Test
  fun `retries transient 503 and returns the successful response`() {
    server.enqueue(MockResponse().setResponseCode(503))
    server.enqueue(MockResponse().setResponseCode(200).setBody("ok"))

    get().use { response ->
      assertEquals(200, response.code)
      assertEquals("ok", response.body?.string())
    }
    assertEquals(2, server.requestCount)
    assertEquals(listOf(500L), delays)
  }

  @Test
  fun `honours Retry-After before the next attempt`() {
    server.enqueue(MockResponse().setResponseCode(503).addHeader("Retry-After", "2"))
    server.enqueue(MockResponse().setResponseCode(200))

    get().use { response -> assertEquals(200, response.code) }

    assertEquals(listOf(2_000L), delays)
  }

  @Test
  fun `gives up after the configured retries`() {
    repeat(3) { server.enqueue(MockResponse().setResponseCode(503)) }

    get().use { response -> assertEquals(503, response.code) }

    assertEquals(3, server.requestCount)
    assertEquals(listOf(500L, 1_000L), delays)
  }

  @Test
  fun `does not retry non-idempotent requests`() {
    server.enqueue(MockResponse().setResponseCode(503))
    server.enqueue(MockResponse().setResponseCode(200))

    client().newCall(
      Request.Builder()
        .url(server.url("/repos/octocat/hello/issues"))
        .post("".toRequestBody())
        .build()
    ).execute().use { response -> assertEquals(503, response.code) }

    assertEquals(1, server.requestCount)
    assertTrue(delays.isEmpty())
  }

  @Test
  fun `does not retry client errors`() {
    server.enqueue(MockResponse().setResponseCode(404))

    get().use { response -> assertEquals(404, response.code) }

    assertEquals(1, server.requestCount)
    assertTrue(delays.isEmpty())
  }
}
