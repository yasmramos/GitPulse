package com.example

import com.example.notifications.NotificationAlertPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationAlertPolicyTest {

  private fun shouldNotify(newest: String?, lastSeen: String?, force: Boolean = false) =
    NotificationAlertPolicy.shouldNotify(newest, lastSeen, force)

  @Test
  fun `notifies when there is no previous watermark`() {
    assertTrue(shouldNotify("2026-12-29T10:00:00Z", null))
  }

  @Test
  fun `notifies when the newest thread is newer than the watermark`() {
    assertTrue(shouldNotify("2026-12-29T10:00:01Z", "2026-12-29T10:00:00Z"))
  }

  @Test
  fun `does not repeat an alert for the same timestamp`() {
    assertFalse(shouldNotify("2026-12-29T10:00:00Z", "2026-12-29T10:00:00Z"))
  }

  @Test
  fun `does not alert when an older thread becomes the first unread one`() {
    assertFalse(shouldNotify("2026-12-28T09:00:00Z", "2026-12-29T10:00:00Z"))
  }

  @Test
  fun `force always notifies`() {
    assertTrue(shouldNotify("2026-12-28T09:00:00Z", "2026-12-29T10:00:00Z", force = true))
  }

  @Test
  fun `missing timestamps never alert unless forced`() {
    assertFalse(shouldNotify(null, "2026-12-29T10:00:00Z"))
    assertFalse(shouldNotify("", "2026-12-29T10:00:00Z"))
    assertTrue(shouldNotify(null, "2026-12-29T10:00:00Z", force = true))
  }
}
