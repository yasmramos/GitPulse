package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Guards the two locale files against drift: a key that exists only in `values/` leaves English
 * users reading Spanish, and a key that exists only in `values-en/` is dead weight.
 */
class StringResourceParityTest {

  private fun stringsFile(locale: String): File {
    val relative = if (locale == "values") {
      "app/src/main/res/values/strings.xml"
    } else {
      "app/src/main/res/values-$locale/strings.xml"
    }
    val direct = File(relative)
    if (direct.exists()) return direct
    var dir: File? = File(System.getProperty("user.dir")).absoluteFile
    while (dir != null) {
      val candidate = File(dir, relative)
      if (candidate.exists()) return candidate
      dir = dir.parentFile
    }
    throw AssertionError("No se encontró $relative")
  }

  private fun keys(file: File): Set<String> =
    Regex("""<string name="([^"]+)"""")
      .findAll(file.readText())
      .map { it.groupValues[1] }
      .toSet()

  @Test
  fun `both locales define exactly the same keys`() {
    val spanish = keys(stringsFile("values"))
    val english = keys(stringsFile("en"))

    val missingInEnglish = (spanish - english).sorted()
    val missingInSpanish = (english - spanish).sorted()

    assertTrue("Faltan en values-en: $missingInEnglish", missingInEnglish.isEmpty())
    assertTrue("Sobran en values-en (no están en values): $missingInSpanish", missingInSpanish.isEmpty())
  }

  @Test
  fun `the pull request sheet is fully translated`() {
    val spanish = stringsFile("values").readText()
    val english = stringsFile("en").readText()

    val keys = Regex("""<string name="((?:pr_detail|common)_[^"]+)"""")
      .findAll(spanish)
      .map { it.groupValues[1] }
      .toSet()

    assertTrue("La hoja del PR debería usar recursos", keys.size >= 60)
    val missing = keys.filterNot { english.contains("name=\"$it\"") }
    assertEquals("Claves del PR sin traducción: $missing", emptyList<String>(), missing)
  }

  @Test
  fun `the inbox screen is fully translated`() {
    val spanish = stringsFile("values").readText()
    val english = stringsFile("en").readText()

    val inboxKeys = Regex("""<string name="(inbox_[^"]+)"""")
      .findAll(spanish)
      .map { it.groupValues[1] }
      .toSet()

    assertTrue("La pantalla Buzón debería usar recursos", inboxKeys.size >= 28)
    val missing = inboxKeys.filterNot { english.contains("name=\"$it\"") }
    assertEquals("Claves de Buzón sin traducción: $missing", emptyList<String>(), missing)
  }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en")
class InboxStringsEnglishTest {

  private val context: Context = ApplicationProvider.getApplicationContext()

  @Test
  fun `the inbox reads in english`() {
    assertEquals("All caught up", context.getString(R.string.inbox_caught_up_title))
    assertEquals("Load more", context.getString(R.string.inbox_load_more))
    assertEquals("starred", context.getString(R.string.inbox_event_star))
  }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "es")
class InboxStringsSpanishTest {

  private val context: Context = ApplicationProvider.getApplicationContext()

  @Test
  fun `the inbox reads in spanish`() {
    assertEquals("Todo al día", context.getString(R.string.inbox_caught_up_title))
    assertEquals("Cargar más", context.getString(R.string.inbox_load_more))
    assertEquals("dio estrella a", context.getString(R.string.inbox_event_star))
  }

  @Test
  fun `the translations are actually translated`() {
    assertNotEquals(
      context.getString(R.string.inbox_no_token_subtitle),
      ApplicationProvider.getApplicationContext<Context>()
        .createConfigurationContext(android.content.res.Configuration().apply { setLocale(java.util.Locale.ENGLISH) })
        .getString(R.string.inbox_no_token_subtitle)
    )
  }
}
