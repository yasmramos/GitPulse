package com.example.notifications

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R

object AppShortcutsManager {
  const val EXTRA_SHORTCUT_ROUTE = "extra_shortcut_route"

  fun syncDynamicShortcuts(context: Context, recentRepos: List<String>) {
    try {
      val shortcuts = recentRepos
        .filter { it.contains("/") }
        .distinct()
        .take(2)
        .mapIndexed { idx, fullName ->
          val parts = fullName.split("/", limit = 2)
          val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            putExtra(EXTRA_SHORTCUT_ROUTE, "repo_detail/${parts[0]}/${parts[1]}")
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
          }
          ShortcutInfoCompat.Builder(context, "recent_repo_$idx")
            .setShortLabel(parts[1].take(18))
            .setLongLabel(fullName.take(30))
            .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(intent)
            .build()
        }
      ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
    } catch (_: Exception) {
      // Ignore launcher shortcut sync errors on unsupported hosts
    }
  }
}
