package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppSnapshotCache
import com.example.data.local.CachedHomeSummary
import java.util.concurrent.Executors
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppSnapshotCacheTest {

  @Test
  fun `cache operations run on the injected dispatcher instead of the caller thread`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val caller = Thread.currentThread()
    val executor = Executors.newSingleThreadExecutor()
    val observed = mutableListOf<Thread>()
    val dispatcher = object : CoroutineDispatcher() {
      override fun dispatch(context: CoroutineContext, block: Runnable) {
        executor.execute {
          observed += Thread.currentThread()
          block.run()
        }
      }
    }
    val cache = AppSnapshotCache.createForTest(context, dispatcher)

    cache.save("home:summary", CachedHomeSummary(openIssuesCount = 5), CachedHomeSummary::class.java)
    val loaded = cache.load("home:summary", CachedHomeSummary::class.java)
    val (count, bytes) = cache.stats()

    assertEquals(5, loaded?.value?.openIssuesCount)
    assertEquals(1, count)
    assertTrue(bytes > 0L)
    assertTrue(observed.isNotEmpty())
    assertTrue(observed.none { it === caller })

    executor.shutdown()
  }
}
