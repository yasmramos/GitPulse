package com.example.ui.bookmarks

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BookmarkEntity
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubUser
import com.example.ui.components.EmptyStateView
import com.example.ui.components.RepoItemCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(
  bookmarks: List<BookmarkEntity>,
  onToggleBookmark: (GitHubRepo) -> Unit,
  onRepoClick: (String, String) -> Unit,
  onBackClick: (() -> Unit)? = null
) {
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
            Text(
              text = "${bookmarks.size} repositorio(s)",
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
            RepoItemCard(
              repo = repo,
              isBookmarked = true,
              onRepoClick = { onRepoClick(bookmark.ownerLogin, bookmark.name) },
              onBookmarkClick = { onToggleBookmark(repo) }
            )
          }
        }
      }
    }
  }
}
