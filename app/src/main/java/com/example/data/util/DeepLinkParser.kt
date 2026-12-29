package com.example.data.util

import android.content.Intent
import android.net.Uri
import com.example.notifications.AppShortcutsManager
import com.example.notifications.NotificationsScheduler

object DeepLinkParser {
  private val reservedRoots = setOf(
    "explore", "topics", "trending", "notifications", "settings",
    "login", "signup", "features", "marketplace", "sponsors", "orgs", "search"
  )

  fun parseIntent(intent: Intent?): String? {
    if (intent == null) return null
    val shortcutRoute = intent.getStringExtra(AppShortcutsManager.EXTRA_SHORTCUT_ROUTE)
    if (!shortcutRoute.isNullOrBlank()) {
      return shortcutRoute
    }
    val notifOwner = intent.getStringExtra(NotificationsScheduler.EXTRA_REPO_OWNER)
    val notifRepo = intent.getStringExtra(NotificationsScheduler.EXTRA_REPO_NAME)
    if (!notifOwner.isNullOrBlank() && !notifRepo.isNullOrBlank()) {
      return "repo_detail/${Uri.encode(notifOwner)}/${Uri.encode(notifRepo)}"
    }
    val data = intent.data ?: return null
    return parseUri(data)
  }

  fun parseUrl(url: String): String? = try {
    parseUri(Uri.parse(url.trim()))
  } catch (_: Exception) {
    null
  }

  fun parseUri(data: Uri): String? {
    val scheme = data.scheme?.lowercase()
    val host = data.host?.lowercase() ?: return null
    if (scheme == "gitpulse" && host == "nav") {
      val target = data.pathSegments.orEmpty().firstOrNull()?.lowercase()
      return when (target) {
        "home", "inbox", "explore", "bookmarks", "settings", "ai_hub" -> target
        else -> null
      }
    }
    if (host != "github.com" && host != "www.github.com") return null
    val segments = data.pathSegments.orEmpty().filter { it.isNotBlank() }
    if (segments.isEmpty()) return null
    val first = segments[0]
    if (first.lowercase() in reservedRoots) return null

    if (segments.size >= 2) {
      val owner = Uri.encode(first)
      val repo = Uri.encode(segments[1])
      if (segments.size >= 4 && (segments[2].equals("issues", ignoreCase = true) || segments[2].equals("pull", ignoreCase = true))) {
        val issueNum = segments[3].toIntOrNull()
        if (issueNum != null && issueNum > 0) {
          return "repo_detail/$owner/$repo?issue=$issueNum"
        }
      }
      return "repo_detail/$owner/$repo"
    }
    return "user_profile/${Uri.encode(first)}"
  }
}
