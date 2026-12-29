package com.example.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ForkRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubUser
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.theme.GithubStarYellow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StargazersSheet(
  owner: String,
  repoName: String,
  apiService: GitHubApiService,
  onUserClick: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  var users by remember(owner, repoName) { mutableStateOf<List<GitHubUser>>(emptyList()) }
  var page by remember(owner, repoName) { mutableIntStateOf(1) }
  var hasMore by remember(owner, repoName) { mutableStateOf(false) }
  var isLoading by remember(owner, repoName) { mutableStateOf(true) }
  var isLoadingMore by remember(owner, repoName) { mutableStateOf(false) }
  var errorMsg by remember(owner, repoName) { mutableStateOf<String?>(null) }

  LaunchedEffect(owner, repoName) {
    isLoading = true
    errorMsg = null
    try {
      val fetched = apiService.getRepoStargazers(owner, repoName, perPage = 30, page = 1)
      users = fetched
      hasMore = fetched.size >= 30
    } catch (e: Exception) {
      errorMsg = GitHubFormatters.errorMessageSpanish(e)
    } finally {
      isLoading = false
    }
  }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 24.dp)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(Icons.Filled.Star, contentDescription = null, tint = GithubStarYellow, modifier = Modifier.size(20.dp))
        Text(
          text = "${stringResource(R.string.stargazers_title)} · $repoName",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      when {
        isLoading -> Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(180.dp),
          contentAlignment = Alignment.Center
        ) { CircularProgressIndicator() }

        errorMsg != null -> Text(
          text = errorMsg.orEmpty(),
          color = MaterialTheme.colorScheme.error,
          style = MaterialTheme.typography.bodySmall,
          modifier = Modifier.padding(20.dp)
        )

        users.isEmpty() -> Text(
          text = "Este repositorio aún no tiene estrellas.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(20.dp)
        )

        else -> LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
          items(users, key = { it.id }) { user ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  onDismiss()
                  onUserClick(user.login)
                }
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .testTag("stargazer_row_${user.login}"),
              verticalAlignment = Alignment.CenterVertically
            ) {
              AsyncImage(
                model = user.avatarUrl,
                contentDescription = user.login,
                modifier = Modifier
                  .size(34.dp)
                  .clip(CircleShape)
              )
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = "@${user.login}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
              )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          }

          if (hasMore) {
            item {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
              ) {
                if (isLoadingMore) {
                  CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                } else {
                  TextButton(
                    onClick = {
                      val nextPage = page + 1
                      isLoadingMore = true
                      scope.launch {
                        try {
                          val more = apiService.getRepoStargazers(owner, repoName, perPage = 30, page = nextPage)
                          users = (users + more).distinctBy { it.id }
                          page = nextPage
                          hasMore = more.size >= 30
                        } catch (_: Exception) {
                          hasMore = false
                        } finally {
                          isLoadingMore = false
                        }
                      }
                    }
                  ) {
                    Text(stringResource(R.string.load_more))
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForksSheet(
  owner: String,
  repoName: String,
  apiService: GitHubApiService,
  onRepoClick: (String, String) -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  var forks by remember(owner, repoName) { mutableStateOf<List<GitHubRepo>>(emptyList()) }
  var page by remember(owner, repoName) { mutableIntStateOf(1) }
  var hasMore by remember(owner, repoName) { mutableStateOf(false) }
  var isLoading by remember(owner, repoName) { mutableStateOf(true) }
  var isLoadingMore by remember(owner, repoName) { mutableStateOf(false) }
  var errorMsg by remember(owner, repoName) { mutableStateOf<String?>(null) }

  LaunchedEffect(owner, repoName) {
    isLoading = true
    errorMsg = null
    try {
      val fetched = apiService.getRepoForks(owner, repoName, sort = "newest", perPage = 30, page = 1)
      forks = fetched
      hasMore = fetched.size >= 30
    } catch (e: Exception) {
      errorMsg = GitHubFormatters.errorMessageSpanish(e)
    } finally {
      isLoading = false
    }
  }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 24.dp)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          Icons.Outlined.ForkRight,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp)
        )
        Text(
          text = "${stringResource(R.string.forks_title)} · $repoName",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      when {
        isLoading -> Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(180.dp),
          contentAlignment = Alignment.Center
        ) { CircularProgressIndicator() }

        errorMsg != null -> Text(
          text = errorMsg.orEmpty(),
          color = MaterialTheme.colorScheme.error,
          style = MaterialTheme.typography.bodySmall,
          modifier = Modifier.padding(20.dp)
        )

        forks.isEmpty() -> Text(
          text = "Este repositorio aún no tiene forks.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(20.dp)
        )

        else -> LazyColumn(
          modifier = Modifier
            .heightIn(max = 420.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          items(forks, key = { it.id }) { fork ->
            Card(
              modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable {
                  onDismiss()
                  onRepoClick(fork.owner.login, fork.name)
                }
                .testTag("fork_row_${fork.fullName}"),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                AsyncImage(
                  model = fork.owner.avatarUrl,
                  contentDescription = fork.owner.login,
                  modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = fork.fullName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  if (!fork.description.isNullOrBlank()) {
                    Text(
                      text = fork.description,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Filled.Star, contentDescription = null, tint = GithubStarYellow, modifier = Modifier.size(14.dp))
                  Spacer(modifier = Modifier.width(3.dp))
                  Text(
                    text = GitHubFormatters.formatCount(fork.stargazersCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            }
          }

          if (hasMore) {
            item {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
              ) {
                if (isLoadingMore) {
                  CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                } else {
                  TextButton(
                    onClick = {
                      val nextPage = page + 1
                      isLoadingMore = true
                      scope.launch {
                        try {
                          val more = apiService.getRepoForks(owner, repoName, sort = "newest", perPage = 30, page = nextPage)
                          forks = (forks + more).distinctBy { it.id }
                          page = nextPage
                          hasMore = more.size >= 30
                        } catch (_: Exception) {
                          hasMore = false
                        } finally {
                          isLoadingMore = false
                        }
                      }
                    }
                  ) {
                    Text(stringResource(R.string.load_more))
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
