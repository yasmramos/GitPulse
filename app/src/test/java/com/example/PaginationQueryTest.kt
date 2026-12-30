package com.example

import com.example.data.remote.GitHubApiService
import com.squareup.moshi.Moshi
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

class PaginationQueryTest {

  private lateinit var server: MockWebServer
  private lateinit var api: GitHubApiService

  @Before
  fun setUp() {
    server = MockWebServer()
    server.start()
    api = Retrofit.Builder()
      .baseUrl(server.url("/"))
      .addConverterFactory(MoshiConverterFactory.create(Moshi.Builder().build()))
      .build()
      .create(GitHubApiService::class.java)
  }

  @After
  fun tearDown() {
    server.shutdown()
  }

  @Test
  fun `notification pages are requested explicitly`() = runBlocking {
    server.enqueue(MockResponse().setBody("[]"))

    api.getNotifications(all = false, perPage = 40, page = 2)

    val url = server.takeRequest().requestUrl!!
    assertEquals("2", url.queryParameter("page"))
    assertEquals("40", url.queryParameter("per_page"))
    assertEquals("false", url.queryParameter("all"))
  }

  @Test
  fun `issue pages keep the state filter while appending`() = runBlocking {
    server.enqueue(MockResponse().setBody("[]"))

    api.getIssues("octocat", "hello", state = "closed", perPage = 50, page = 3)

    val url = server.takeRequest().requestUrl!!
    assertEquals("3", url.queryParameter("page"))
    assertEquals("50", url.queryParameter("per_page"))
    assertEquals("closed", url.queryParameter("state"))
  }
}
