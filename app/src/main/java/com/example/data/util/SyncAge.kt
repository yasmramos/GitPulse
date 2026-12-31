package com.example.data.util

/** Human age of the last offline sync of a saved repository. */
enum class SyncAge { NEVER, TODAY, YESTERDAY, DAYS }

data class SyncAgeValue(val age: SyncAge, val days: Int = 0)

object SyncAgeFormatter {
  private const val DAY_MS = 86_400_000L

  fun of(syncedAtMs: Long?, nowMs: Long = System.currentTimeMillis()): SyncAgeValue {
    if (syncedAtMs == null || syncedAtMs <= 0L) return SyncAgeValue(SyncAge.NEVER)
    val days = ((nowMs - syncedAtMs).coerceAtLeast(0L) / DAY_MS).toInt()
    return when {
      days <= 0 -> SyncAgeValue(SyncAge.TODAY)
      days == 1 -> SyncAgeValue(SyncAge.YESTERDAY)
      else -> SyncAgeValue(SyncAge.DAYS, days)
    }
  }
}
