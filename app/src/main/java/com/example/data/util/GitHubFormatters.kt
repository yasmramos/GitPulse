package com.example.data.util

import android.util.Base64
import androidx.compose.ui.graphics.Color
import com.example.data.remote.OfflineCacheMissException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import okhttp3.Headers
import retrofit2.HttpException

object GitHubFormatters {

  fun formatCount(value: Int): String {
    return when {
      value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
      value >= 10_000 -> "${(value / 1_000.0).roundToInt()}k"
      value >= 1_000 -> String.format(Locale.US, "%.1fk", value / 1_000.0)
      else -> value.toString()
    }
  }

  fun formatBytes(bytes: Long): String {
    return when {
      bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
      bytes >= 1_024L -> String.format(Locale.US, "%.1f KB", bytes / 1_024.0)
      else -> "$bytes B"
    }
  }

  fun formatRelativeTime(isoTimestamp: String?): String {
    if (isoTimestamp.isNullOrBlank()) return ""
    return try {
      val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
      }
      val date = sdf.parse(isoTimestamp) ?: return ""
      val diffMs = (System.currentTimeMillis() - date.time).coerceAtLeast(0L)
      val minutes = TimeUnit.MILLISECONDS.toMinutes(diffMs)
      val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
      val days = TimeUnit.MILLISECONDS.toDays(diffMs)
      when {
        minutes < 2 -> "ahora"
        minutes < 60 -> "hace $minutes min"
        hours < 24 -> "hace $hours h"
        days < 30 -> "hace $days d"
        days < 365 -> "hace ${days / 30} m"
        else -> "hace ${days / 365} a"
      }
    } catch (_: Exception) {
      ""
    }
  }

  fun decodeBase64Content(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    return try {
      val cleaned = raw.replace("\n", "").replace("\r", "")
      val bytes = Base64.decode(cleaned, Base64.DEFAULT)
      String(bytes, Charsets.UTF_8)
    } catch (_: Exception) {
      ""
    }
  }

  fun languageColor(language: String?): Color {
    return when (language?.lowercase(Locale.US)) {
      "kotlin" -> Color(0xFFA97BFF)
      "java" -> Color(0xFFB07219)
      "python" -> Color(0xFF3572A5)
      "javascript" -> Color(0xFFF1E05A)
      "typescript" -> Color(0xFF3178C6)
      "rust" -> Color(0xFFDEA584)
      "go" -> Color(0xFF00ADD8)
      "swift" -> Color(0xFFF05138)
      "c" -> Color(0xFF555555)
      "c++" -> Color(0xFFF34B7D)
      "c#" -> Color(0xFF178600)
      "dart" -> Color(0xFF00B4AB)
      "ruby" -> Color(0xFF701516)
      "php" -> Color(0xFF4F5D95)
      "shell" -> Color(0xFF89E051)
      "html" -> Color(0xFFE34C26)
      "css" -> Color(0xFF563D7C)
      "vue" -> Color(0xFF41B883)
      else -> Color(0xFF58A6FF)
    }
  }

  fun parseHexColor(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
      val cleaned = hex.removePrefix("#")
      Color(android.graphics.Color.parseColor("#$cleaned"))
    } catch (_: Exception) {
      fallback
    }
  }

  fun errorMessageSpanish(throwable: Throwable): String = when (throwable) {
    is OfflineCacheMissException ->
      "Sin conexión y esta parte no tiene copia guardada. Ábrelo desde Guardados y pulsa «Sincronizar offline» con red para verlo después sin conexión."
    is HttpException -> httpErrorMessage(throwable)
    is UnknownHostException -> "Sin conexión a internet. Comprueba tu red e inténtalo de nuevo."
    is SocketTimeoutException -> "Tiempo de espera agotado al conectar con GitHub."
    is IOException -> "No se pudo conectar con GitHub. Revisa tu conexión e inténtalo de nuevo."
    else -> legacyErrorMessage(throwable)
  }

  private fun httpErrorMessage(error: HttpException): String {
    val headers = error.response()?.headers()
    return when (error.code()) {
      401 -> "Token de GitHub inválido o caducado (401). Revísalo en Ajustes."
      403 -> rateLimitMessage(headers)
        ?: "GitHub rechazó la petición (403). Comprueba los permisos de tu token en Ajustes."
      404 -> "No se encontró el recurso solicitado en GitHub (404)."
      422 -> "GitHub no pudo procesar la petición (422). Revisa los datos enviados."
      429 -> retryAfterMessage(headers)
      500, 501, 502, 503, 504 ->
        "GitHub no está disponible ahora mismo (${error.code()}). Inténtalo de nuevo en unos minutos."
      else -> "Error de GitHub (${error.code()})."
    }
  }

  private fun rateLimitMessage(headers: Headers?): String? {
    val remaining = headers?.get("X-RateLimit-Remaining")?.toIntOrNull() ?: return null
    if (remaining > 0) return null
    val resetEpochSeconds = headers.get("X-RateLimit-Reset")?.toLongOrNull()
    val minutes = resetEpochSeconds?.let { reset ->
      ((reset * 1000 - System.currentTimeMillis()).coerceAtLeast(0) / 60_000L).toInt()
    }
    val wait = when {
      minutes == null -> ""
      minutes <= 0 -> " Se restablece en menos de un minuto."
      else -> " Se restablece en ~$minutes min."
    }
    return "Límite de peticiones de GitHub alcanzado.$wait Configura un token en Ajustes para ampliar la cuota."
  }

  private fun retryAfterMessage(headers: Headers?): String {
    val seconds = headers?.get("Retry-After")?.toLongOrNull()
    return if (seconds != null) {
      "Demasiadas peticiones a GitHub (429). Reintenta en ~$seconds s."
    } else {
      "Demasiadas peticiones a GitHub (429). Espera un momento e inténtalo de nuevo."
    }
  }

  private fun legacyErrorMessage(throwable: Throwable): String {
    val msg = throwable.message.orEmpty()
    return when {
      "403" in msg -> "Límite de peticiones de GitHub alcanzado (403). Configura un token personal en Ajustes para ampliar la cuota."
      "404" in msg -> "No se encontró el recurso solicitado en GitHub (404)."
      "401" in msg -> "Token de GitHub inválido o caducado (401). Revísalo en Ajustes."
      "Unable to resolve host" in msg -> "Sin conexión a internet. Comprueba tu red e inténtalo de nuevo."
      "timeout" in msg.lowercase(Locale.US) -> "Tiempo de espera agotado al conectar con GitHub."
      else -> throwable.localizedMessage ?: "Error al comunicarse con GitHub."
    }
  }
}
