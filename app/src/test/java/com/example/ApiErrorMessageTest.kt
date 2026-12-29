package com.example

import com.example.data.util.GitHubFormatters
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.HttpException
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ApiErrorMessageTest {

  private fun httpException(code: Int, vararg headers: Pair<String, String>): HttpException {
    val raw = okhttp3.Response.Builder()
      .request(Request.Builder().url("https://api.github.com/user").build())
      .protocol(Protocol.HTTP_1_1)
      .code(code)
      .message("error")
      .apply { headers.forEach { (name, value) -> header(name, value) } }
      .build()
    return HttpException(Response.error<Any>("{}".toResponseBody(null), raw))
  }

  @Test
  fun `expired token explains how to fix it`() {
    val message = GitHubFormatters.errorMessageSpanish(httpException(401))
    assertTrue(message.contains("Token"))
    assertTrue(message.contains("401"))
  }

  @Test
  fun `rate limit reports when the quota resets`() {
    val reset = System.currentTimeMillis() / 1000 + 125
    val message = GitHubFormatters.errorMessageSpanish(
      httpException(403, "X-RateLimit-Remaining" to "0", "X-RateLimit-Reset" to reset.toString())
    )
    assertTrue(message.contains("Límite"))
    assertTrue(message.contains("2 min"))
  }

  @Test
  fun `forbidden without exhausted quota mentions permissions`() {
    val message = GitHubFormatters.errorMessageSpanish(
      httpException(403, "X-RateLimit-Remaining" to "42")
    )
    assertTrue(message.contains("permisos"))
  }

  @Test
  fun `too many requests honours retry after`() {
    val message = GitHubFormatters.errorMessageSpanish(
      httpException(429, "Retry-After" to "30")
    )
    assertTrue(message.contains("429"))
    assertTrue(message.contains("30 s"))
  }

  @Test
  fun `server errors suggest retrying later`() {
    val message = GitHubFormatters.errorMessageSpanish(httpException(503))
    assertTrue(message.contains("no está disponible"))
    assertTrue(message.contains("503"))
  }

  @Test
  fun `network failures are described in plain spanish`() {
    assertTrue(
      GitHubFormatters.errorMessageSpanish(UnknownHostException("api.github.com"))
        .contains("Sin conexión")
    )
    assertTrue(
      GitHubFormatters.errorMessageSpanish(SocketTimeoutException("timeout"))
        .contains("Tiempo de espera")
    )
    assertTrue(
      GitHubFormatters.errorMessageSpanish(IOException("boom"))
        .contains("No se pudo conectar")
    )
  }

  @Test
  fun `plain throwables keep the legacy message mapping`() {
    assertTrue(GitHubFormatters.errorMessageSpanish(RuntimeException("HTTP 403")).contains("403"))
    assertTrue(GitHubFormatters.errorMessageSpanish(RuntimeException("HTTP 404")).contains("404"))
  }
}
