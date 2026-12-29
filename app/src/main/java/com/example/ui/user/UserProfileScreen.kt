package com.example.ui.user

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubUser
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.components.ErrorStateView
import com.example.ui.components.RepoItemCard
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(
  username: String,
  apiService: GitHubApiService,
  bookmarkedIds: Set<Long>,
  onToggleBookmark: (GitHubRepo) -> Unit,
  onRepoClick: (String, String) -> Unit,
  onBackClick: () -> Unit
) {
  var user by remember { mutableStateOf<GitHubUser?>(null) }
  var userRepos by remember { mutableStateOf<List<GitHubRepo>>(emptyList()) }
  var isLoading by remember { mutableStateOf(true) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  fun loadProfile() {
    isLoading = true
    errorMessage = null
    scope.launch {
      try {
        user = apiService.getUser(username)
        userRepos = apiService.getUserRepos(username)
      } catch (e: Exception) {
        errorMessage = GitHubFormatters.errorMessageSpanish(e)
      } finally {
        isLoading = false
      }
    }
  }

  LaunchedEffect(username) { loadProfile() }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("@$username") },
        navigationIcon = {
          IconButton(onClick = onBackClick, modifier = Modifier.testTag("user_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
          }
        },
        actions = {
          user?.htmlUrl?.let { url ->
            IconButton(
              onClick = {
                val share = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_TEXT, "@$username en GitHub: $url")
                }
                context.startActivity(Intent.createChooser(share, "@$username"))
              }
            ) {
              Icon(Icons.Default.Share, contentDescription = stringResource(R.string.share))
            }
            IconButton(
              onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
              }
            ) {
              Icon(Icons.Default.OpenInBrowser, contentDescription = stringResource(R.string.open_in_browser))
            }
          }
        }
      )
    }
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
    ) {
      when {
        isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        errorMessage != null -> ErrorStateView(
          message = errorMessage.orEmpty(),
          onRetry = { loadProfile() },
          modifier = Modifier.align(Alignment.Center)
        )
        user != null -> {
          val u = user!!
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 20.dp)
          ) {
            item {
              Card(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                  horizontalAlignment = Alignment.CenterHorizontally
                ) {
                  if (!u.avatarUrl.isNullOrEmpty()) {
                    AsyncImage(
                      model = u.avatarUrl,
                      contentDescription = u.login,
                      modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                  }

                  Text(
                    text = u.name?.takeIf { it.isNotBlank() } ?: u.login,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                  )
                  Text(
                    text = "@${u.login}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                  )

                  if (!u.bio.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                      text = u.bio,
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      textAlign = TextAlign.Center
                    )
                  }

                  Spacer(modifier = Modifier.height(14.dp))
                  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                  Spacer(modifier = Modifier.height(14.dp))

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                  ) {
                    ProfileCounter(GitHubFormatters.formatCount(u.followers ?: 0), "Seguidores")
                    ProfileCounter(GitHubFormatters.formatCount(u.following ?: 0), "Siguiendo")
                    ProfileCounter(GitHubFormatters.formatCount(u.publicRepos ?: 0), "Repos")
                  }

                  if (!u.company.isNullOrBlank() || !u.location.isNullOrBlank() || !u.blog.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                      modifier = Modifier.fillMaxWidth(),
                      verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                      u.company?.takeIf { it.isNotBlank() }?.let {
                        ProfileMetaRow(Icons.Default.Business, it)
                      }
                      u.location?.takeIf { it.isNotBlank() }?.let {
                        ProfileMetaRow(Icons.Default.LocationOn, it)
                      }
                      u.blog?.takeIf { it.isNotBlank() }?.let {
                        ProfileMetaRow(Icons.Default.Link, it)
                      }
                    }
                  }
                }
              }
            }

            item {
              Text(
                text = "Repositorios públicos (${userRepos.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
              )
            }

            items(userRepos, key = { it.id }) { repo ->
              RepoItemCard(
                repo = repo,
                isBookmarked = bookmarkedIds.contains(repo.id),
                onRepoClick = { onRepoClick(repo.owner.login, repo.name) },
                onBookmarkClick = { onToggleBookmark(repo) }
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ProfileCounter(value: String, label: String) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurface
    )
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
}

@Composable
private fun ProfileMetaRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  text: String
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(16.dp)
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = text,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurface
    )
  }
}
