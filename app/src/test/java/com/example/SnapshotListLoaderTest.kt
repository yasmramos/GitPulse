package com.example

import com.example.data.local.CacheLookupResult
import com.example.data.local.SnapshotListLoader
import com.example.data.local.SnapshotListLoader.Event
import java.io.IOException
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapshotListLoaderTest {

  private val stale: CacheLookupResult<List<String>> =
    CacheLookupResult(value = listOf("old"), isFresh = false, savedAtMs = 1L)
  private val fresh: CacheLookupResult<List<String>> =
    CacheLookupResult(value = listOf("old"), isFresh = true, savedAtMs = 2L)

  @Test
  fun `a fresh cached copy is shown and no request is made`() = runTest {
    var fetched = 0
    var saved = 0

    val events = SnapshotListLoader.load(
      cached = fresh,
      fetch = { fetched++; listOf("new") },
      save = { saved++ }
    ).toList()

    assertEquals(listOf<Event<String>>(Event.Cached(listOf("old"))), events)
    assertEquals(0, fetched)
    assertEquals(0, saved)
  }

  @Test
  fun `a stale cached copy is shown first and then replaced by the network`() = runTest {
    val saved = mutableListOf<List<String>>()

    val events = SnapshotListLoader.load(
      cached = stale,
      fetch = { listOf("new") },
      save = { saved.add(it) }
    ).toList()

    assertEquals(listOf(Event.Cached(listOf("old")), Event.Fresh(listOf("new"))), events)
    assertEquals(listOf(listOf("new")), saved)
  }

  @Test
  fun `a failed request keeps the stale copy and reports no error`() = runTest {
    val events = SnapshotListLoader.load(
      cached = stale,
      fetch = { throw IOException("boom") },
      save = { }
    ).toList()

    assertEquals(listOf<Event<String>>(Event.Cached(listOf("old"))), events)
  }

  @Test
  fun `without a cached copy the screen gets the loading state and the data`() = runTest {
    val events = SnapshotListLoader.load(
      cached = null,
      fetch = { listOf("new") },
      save = { }
    ).toList()

    assertEquals(listOf(Event.Loading, Event.Fresh(listOf("new"))), events)
  }

  @Test
  fun `without a cached copy a failure becomes a readable message`() = runTest {
    val events = SnapshotListLoader.load<String>(
      cached = null,
      fetch = { throw IOException("boom") },
      save = { }
    ).toList()

    assertEquals(2, events.size)
    assertEquals(Event.Loading, events[0])
    val failure = events[1] as Event.Failed
    assertTrue("El mensaje debe ser el de GitHubFormatters", failure.message.isNotBlank())
    assertTrue("No debe filtrar la excepción cruda", !failure.message.contains("boom"))
  }

  @Test
  fun `a failed cache write never hides the fresh data`() = runTest {
    val events = SnapshotListLoader.load(
      cached = null,
      fetch = { listOf("new") },
      save = { throw IOException("disk full") }
    ).toList()

    assertEquals(listOf(Event.Loading, Event.Fresh(listOf("new"))), events)
  }
}
