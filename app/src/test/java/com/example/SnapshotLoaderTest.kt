package com.example

import com.example.data.local.CacheLookupResult
import com.example.data.local.SnapshotLoader
import com.example.data.local.SnapshotLoader.Event
import java.io.IOException
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapshotLoaderTest {

  private val stale: CacheLookupResult<List<String>> =
    CacheLookupResult(value = listOf("old"), isFresh = false, savedAtMs = 1L)
  private val fresh: CacheLookupResult<List<String>> =
    CacheLookupResult(value = listOf("old"), isFresh = true, savedAtMs = 2L)

  @Test
  fun `a fresh cached copy is shown and no request is made`() = runTest {
    var fetched = 0
    var saved = 0

    val events = SnapshotLoader.load(
      cached = fresh,
      fetch = { fetched++; listOf("new") },
      save = { saved++ }
    ).toList()

    assertEquals(listOf<Event<List<String>>>(Event.Cached(listOf("old"))), events)
    assertEquals(0, fetched)
    assertEquals(0, saved)
  }

  @Test
  fun `a stale cached copy is shown first and then replaced by the network`() = runTest {
    val saved = mutableListOf<List<String>>()

    val events = SnapshotLoader.load(
      cached = stale,
      fetch = { listOf("new") },
      save = { saved.add(it) }
    ).toList()

    assertEquals(listOf(Event.Cached(listOf("old")), Event.Fresh(listOf("new"))), events)
    assertEquals(listOf(listOf("new")), saved)
  }

  @Test
  fun `a failed request keeps the stale copy and reports no error`() = runTest {
    val events = SnapshotLoader.load(
      cached = stale,
      fetch = { throw IOException("boom") },
      save = { }
    ).toList()

    assertEquals(listOf<Event<List<String>>>(Event.Cached(listOf("old"))), events)
  }

  @Test
  fun `without a cached copy the screen gets the loading state and the data`() = runTest {
    val events = SnapshotLoader.load(
      cached = null,
      fetch = { listOf("new") },
      save = { }
    ).toList()

    assertEquals(listOf(Event.Loading, Event.Fresh(listOf("new"))), events)
  }

  @Test
  fun `without a cached copy a failure becomes a readable message`() = runTest {
    val events = SnapshotLoader.load<String>(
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
    val events = SnapshotLoader.load(
      cached = null,
      fetch = { listOf("new") },
      save = { throw IOException("disk full") }
    ).toList()

    assertEquals(listOf(Event.Loading, Event.Fresh(listOf("new"))), events)
  }

  @Test
  fun `a single value works the same as a list`() = runTest {
    val cachedFile: CacheLookupResult<String> =
      CacheLookupResult(value = "old text", isFresh = false, savedAtMs = 3L)
    val saved = mutableListOf<String>()

    val events = SnapshotLoader.load(
      cached = cachedFile,
      fetch = { "new text" },
      save = { saved.add(it) }
    ).toList()

    assertEquals(listOf(Event.Cached("old text"), Event.Fresh("new text")), events)
    assertEquals(listOf("new text"), saved)
  }

  @Test
  fun `the caller can replace the error message`() = runTest {
    val events = SnapshotLoader.load<String>(
      cached = null,
      fetch = { throw IOException("boom") },
      save = { },
      errorMessage = { "Este archivo no está descargado" }
    ).toList()

    assertEquals(listOf(Event.Loading, Event.Failed("Este archivo no está descargado")), events)
  }

  @Test
  fun `saving is optional`() = runTest {
    val events = SnapshotLoader.load(
      cached = null,
      fetch = { listOf("new") }
    ).toList()

    assertEquals(listOf(Event.Loading, Event.Fresh(listOf("new"))), events)
  }
}
