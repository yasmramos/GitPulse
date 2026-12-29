package com.example.data.util

import android.util.Base64
import androidx.compose.ui.graphics.Color
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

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

  fun errorMessageSpanish(throwable: Throwable): String {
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
