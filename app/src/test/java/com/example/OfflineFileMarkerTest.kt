package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppSnapshotCache
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfflineFileMarkerTest {

  private val context: Context = ApplicationProvider.getApplicationContext()

  @Test
  fun `a file is only marked as downloaded after it was read`() = runBlocking {
    val cache = AppSnapshotCache.getInstance(context)
    cache.clear()

    assertFalse(cache.hasFileContent("octo", "markers", "main", "src/Main.kt"))

    cache.saveFileContent("octo", "markers", "main", "src/Main.kt", "sha1", "fun main() {}")

    assertTrue(cache.hasFileContent("octo", "markers", "main", "src/Main.kt"))
    assertFalse("Otra rama no hereda el archivo", cache.hasFileContent("octo", "markers", "dev", "src/Main.kt"))
    assertFalse("Otra ruta no hereda el archivo", cache.hasFileContent("octo", "markers", "main", "src/Other.kt"))
    assertFalse("Otro repo no hereda el archivo", cache.hasFileContent("octo", "other", "main", "src/Main.kt"))

    // The cheap check and the real read must agree.
    val loaded = cache.loadFileContent("octo", "markers", "main", "src/Main.kt")
    assertNotNull(loaded)
    assertEquals("fun main() {}", loaded!!.value.content)
  }

  @Test
  fun `checking a file does not create it`() = runBlocking {
    val cache = AppSnapshotCache.getInstance(context)
    cache.clear()

    repeat(3) { assertFalse(cache.hasFileContent("octo", "empty", "main", "README.md")) }
    assertEquals(0, cache.stats().first)
  }
}
