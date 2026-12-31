package com.example.ui.bookmarks

import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppSnapshotCache
import com.example.data.local.BookmarkEntity
import com.example.data.local.BookmarksOfflineRepository
import com.example.data.local.GitHubCacheManager
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubUser
import com.example.data.remote.GitHubApiService
import com.example.data.util.SyncAge
import com.example.data.util.SyncAgeFormatter
import com.example.ui.components.EmptyStateView
import com.example.ui.components.RepoItemCard
import com.example.ui.theme.GithubGreenLight
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(
  bookmarks: List<BookmarkEntity>,
  onToggleBookmark: (GitHubRepo) -> Unit,
  onRepoClick: (String, String) -> Unit,
  apiService: GitHubApiService? = null,
  onBackClick: (() -> Unit)? = null
) {
  val context = LocalContext.current
  val offlineRepo = remember(context) { BookmarksOfflineRepository(context) }
  val scope = rememberCoroutineScope()
  var isSyncingOffline by remember { mutableStateOf(false) }
  var syncRevision by remember { mutableIntStateOf(0) }
  var diskUsage by remember { mutableStateOf<Long?>(null) }
  val syncDoneTemplate = stringResource(R.string.saved_sync_all_done)
  val snapshotCache = remember(context) { AppSnapshotCache.getInstance(context) }

  fun syncAll() {
    val api = apiService ?: return
    isSyncingOffline = true
    scope.launch {
      var synced = 0
      bookmarks.forEach { bm ->
        if (offlineRepo.syncRepo(api, bm.ownerLogin, bm.name)) synced++
      }
      diskUsage = snapshotCache.stats().second
      syncRevision++
      isSyncingOffline = false
      Toast.makeText(
        context,
        String.format(syncDoneTemplate, synced, bookmarks.size),
        Toast.LENGTH_SHORT
      ).show()
    }
  }

  LaunchedEffect(syncRevision) {
    diskUsage = snapshotCache.stats().second
  }

  // A saved copy that is months old is worse than no copy: refresh the stale ones once, when the
  // user opens this screen with network. Never-synced bookmarks stay manual so we do not download
  // every saved repo behind the user's back.
  LaunchedEffect(bookmarks.size, apiService) {
    val api = apiService ?: return@LaunchedEffect
    if (!GitHubCacheManager.isNetworkConnected(context)) return@LaunchedEffect
    val now = System.currentTimeMillis()
    val stale = bookmarks.filter { bm ->
      val syncedAt = offlineRepo.lastSyncedAt(bm.ownerLogin, bm.name) ?: return@filter false
      now - syncedAt > STALE_SYNC_MS
    }
    if (stale.isEmpty()) return@LaunchedEffect
    var refreshed = 0
    stale.forEach { if (offlineRepo.syncRepo(api, it.ownerLogin, it.name)) refreshed++ }
    if (refreshed > 0) {
      diskUsage = snapshotCache.stats().second
      syncRevision++
    }
  }

  var filterText by remember { mutableStateOf("") }
  val filtered by remember(bookmarks, filterText) {
    derivedStateOf {
      val q = filterText.trim().lowercase()
      if (q.isEmpty()) bookmarks
      else bookmarks.filter {
        it.name.lowercase().contains(q) ||
          it.ownerLogin.lowercase().contains(q) ||
          (it.description?.lowercase()?.contains(q) == true) ||
          (it.language?.lowercase()?.contains(q) == true)
      }
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    TopAppBar(
      title = {
        Column {
          Text(stringResource(R.string.saved_title))
          if (bookmarks.isNotEmpty()) {
            val size = diskUsage?.takeIf { it > 0L }
              ?.let { stringResource(R.string.saved_size_suffix, Formatter.formatShortFileSize(context, it)) }
            Text(
              text = if (size == null) "${bookmarks.size} repositorio(s)" else "${bookmarks.size} repositorio(s) $size",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      },
      navigationIcon = {
        if (onBackClick != null) {
          IconButton(onClick = onBackClick, modifier = Modifier.testTag("bookmarks_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
          }
        }
      },
      actions = {
        if (bookmarks.isNotEmpty() && apiService != null) {
          OutlinedButton(
            enabled = !isSyncingOffline,
            onClick = { syncAll() },
            modifier = Modifier
              .padding(end = 8.dp)
              .testTag("sync_bookmarks_offline_btn")
          ) {
            if (isSyncingOffline) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
              Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = if (isSyncingOffline) "Sincronizando…" else stringResource(R.string.sync_offline),
              style = MaterialTheme.typography.labelSmall
            )
          }
        }
      }
    )

    if (bookmarks.isNotEmpty()) {
      OutlinedTextField(
        value = filterText,
        onValueChange = { filterText = it },
        placeholder = { Text(stringResource(R.string.saved_filter_hint)) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
          if (filterText.isNotEmpty()) {
            IconButton(onClick = { filterText = "" }) {
              Icon(
                Icons.Default.Close,
                contentDescription = "Limpiar filtro",
                modifier = Modifier.size(18.dp)
              )
            }
          }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp)
          .testTag("saved_filter_input")
      )
    }

    when {
      bookmarks.isEmpty() -> {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .weight(1f),
          contentAlignment = Alignment.Center
        ) {
          EmptyStateView(
            icon = Icons.Outlined.Bookmarks,
            title = stringResource(R.string.saved_empty_title),
            subtitle = stringResource(R.string.saved_empty_body)
          )
        }
      }
      filtered.isEmpty() -> {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .weight(1f),
          contentAlignment = Alignment.Center
        ) {
          EmptyStateView(
            icon = Icons.Outlined.SearchOff,
            title = "Sin coincidencias",
            subtitle = "Ningún repositorio guardado coincide con \"$filterText\"."
          )
        }
      }
      else -> {
        LazyColumn(
          modifier = Modifier
            .fillMaxSize()
            .weight(1f),
          contentPadding = PaddingValues(vertical = 8.dp)
        ) {
          items(filtered, key = { it.id }) { bookmark ->
            val synced = remember(bookmark.id, syncRevision) {
              offlineRepo.isSynced(bookmark.ownerLogin, bookmark.name)
            }
            val repo = GitHubRepo(
              id = bookmark.id,
              name = bookmark.name,
              fullName = bookmark.fullName,
              description = bookmark.description,
              htmlUrl = bookmark.htmlUrl,
              stargazersCount = bookmark.stargazersCount,
              forksCount = bookmark.forksCount,
              language = bookmark.language,
              owner = GitHubUser(
                id = 0L,
                login = bookmark.ownerLogin,
                avatarUrl = bookmark.ownerAvatarUrl
              )
            )
            Column(modifier = Modifier.fillMaxWidth()) {
              RepoItemCard(
                repo = repo,
                isBookmarked = true,
                onRepoClick = { onRepoClick(bookmark.ownerLogin, bookmark.name) },
                onBookmarkClick = { onToggleBookmark(repo) }
              )
              if (synced) {
                val syncedAt = remember(bookmark.id, syncRevision) {
                  offlineRepo.lastSyncedAt(bookmark.ownerLogin, bookmark.name)
                }
                val age = SyncAgeFormatter.of(syncedAt)
                Row(
                  modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Icon(
                    Icons.Default.CloudDone,
                    contentDescription = null,
                    tint = GithubGreenLight,
                    modifier = Modifier.size(14.dp)
                  )
                  Text(
                    text = when (age.age) {
                      SyncAge.TODAY -> stringResource(R.string.sync_age_today)
                      SyncAge.YESTERDAY -> stringResource(R.string.sync_age_yesterday)
                      SyncAge.DAYS -> stringResource(R.string.sync_age_days, age.days)
                      SyncAge.NEVER -> stringResource(R.string.sync_never)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = GithubGreenLight
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

private const val STALE_SYNC_MS = 3L * 24L * 60L * 60L * 1000L
