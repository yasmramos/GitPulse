package com.example.notifications

/**
 * Decides whether a poll should raise a system notification.
 *
 * GitHub thread ids are stable per conversation, so comparing ids missed new comments in a
 * thread that was already the newest one, and re-alerted when an older thread became the first
 * unread one. The `updated_at` timestamp of the newest unread notification is monotonic, so it
 * is used instead.
 */
internal object NotificationAlertPolicy {

  fun shouldNotify(newestUpdatedAt: String?, lastSeenUpdatedAt: String?, force: Boolean): Boolean {
    if (force) return true
    if (newestUpdatedAt.isNullOrBlank()) return false
    val lastSeen = lastSeenUpdatedAt?.takeIf { it.isNotBlank() } ?: return true
    return newestUpdatedAt > lastSeen
  }
}
