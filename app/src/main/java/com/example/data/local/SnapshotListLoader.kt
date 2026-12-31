package com.example.data.local

import com.example.data.util.GitHubFormatters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * The "cached copy first, network second" flow shared by the repository tabs.
 *
 * It was copied by hand into Commits, Issues, Actions and Releases, and the copies drifted: a
 * missing branch there means a stale tab keeps showing a spinner or an error while a perfectly
 * good cached copy sits on disk. Keeping the rules in one place is what makes them testable:
 * the cached copy is shown immediately, a fresh copy skips the request, a failed request only
 * surfaces when there was nothing cached to show, and a failed cache write never hides fresh data.
 */
object SnapshotListLoader {

  sealed interface Event<out T> {
    /** No cached copy: the screen should show its loading state. */
    object Loading : Event<Nothing>

    /** A copy read from disk, possibly stale. */
    data class Cached<T>(val items: List<T>) : Event<T>

    /** The network answered; [items] is already persisted unless the write failed. */
    data class Fresh<T>(val items: List<T>) : Event<T>

    /** The request failed and there was no cached copy to fall back to. */
    data class Failed(val message: String) : Event<Nothing>
  }

  fun <T> load(
    cached: CacheLookupResult<List<T>>?,
    fetch: suspend () -> List<T>,
    save: suspend (List<T>) -> Unit
  ): Flow<Event<T>> = flow {
    if (cached != null) {
      emit(Event.Cached(cached.value))
      if (cached.isFresh) return@flow
    } else {
      emit(Event.Loading)
    }
    val fresh = try {
      fetch()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (cached == null) emit(Event.Failed(GitHubFormatters.errorMessageSpanish(e)))
      return@flow
    }
    emit(Event.Fresh(fresh))
    try {
      save(fresh)
    } catch (_: Exception) {
      // The data is already in memory; a failed cache write must not turn into a UI error.
    }
  }
}
