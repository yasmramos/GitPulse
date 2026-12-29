package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiRepository
import com.example.data.model.GitHubIssue
import com.example.data.model.GitHubRepo
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.RepoItemCard
import com.example.ui.detail.IssueDetailSheet
import com.example.ui.detail.PullRequestDetailSheet
import com.example.ui.theme.GithubGreenLight
import com.example.ui.theme.GithubPurple
import com.example.ui.theme.GithubRed
import kotlinx.coroutines.launch

enum class WorkScope(val label: String, val qualifier: String) {
  INVOLVES("Participación", "involves:@me"),
  AUTHOR("Creados", "author:@me"),
  ASSIGNED("Asignados", "assignee:@me"),
  REVIEW("Por revisar", "review-requested:@me")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyWorkIssuesSheet(
  isPullRequests: Boolean,
  apiService: GitHubApiService,
  aiRepository: AiRepository,
  onOpenRepo: (String, String) -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()

  val availableScopes = remember(isPullRequests) {
    if (isPullRequests) listOf(WorkScope.INVOLVES, WorkScope.AUTHOR, WorkScope.REVIEW, WorkScope.ASSIGNED)
    else listOf(WorkScope.INVOLVES, WorkScope.AUTHOR, WorkScope.ASSIGNED)
  }

  var workScope by remember(isPullRequests) { mutableStateOf(WorkScope.INVOLVES) }
  var stateFilter by remember(isPullRequests) { mutableStateOf("open") }
  var itemsList by remember(isPullRequests) { mutableStateOf<List<GitHubIssue>>(emptyList()) }
  var isLoading by remember(isPullRequests) { mutableStateOf(true) }
  var errorMsg by remember(isPullRequests) { mutableStateOf<String?>(null) }
  var activeIssue by remember { mutableStateOf<GitHubIssue?>(null) }

  fun load() {
    isLoading = true
    errorMsg = null
    scope.launch {
      try {
        val typeQualifier = if (isPullRequests) "is:pr" else "is:issue"
        val query = "$typeQualifier is:$stateFilter ${workScope.qualifier}"
        itemsList = apiService.searchIssues(query = query, perPage = 30).items
      } catch (e: Exception) {
        errorMsg = GitHubFormatters.errorMessageSpanish(e)
      } finally {
        isLoading = false
      }
    }
  }

  LaunchedEffect(isPullRequests, workScope, stateFilter) { load() }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 20.dp)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = if (isPullRequests) Icons.Default.MergeType else Icons.Default.ErrorOutline,
          contentDescription = null,
          tint = if (isPullRequests) GithubPurple else GithubGreenLight
        )
        Text(
          text = if (isPullRequests) "Mis Pull Requests" else "Mis Issues",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        FilterChip(
          selected = stateFilter == "open",
          onClick = { stateFilter = "open" },
          label = { Text("Abiertos") }
        )
        FilterChip(
          selected = stateFilter == "closed",
          onClick = { stateFilter = "closed" },
          label = { Text("Cerrados") }
        )
        availableScopes.forEach { sc ->
          FilterChip(
            selected = workScope == sc,
            onClick = { workScope = sc },
            label = { Text(sc.label) },
            modifier = Modifier.testTag("my_work_scope_${sc.name.lowercase()}")
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 240.dp, max = 460.dp)
      ) {
        when {
          isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
          errorMsg != null -> ErrorStateView(
            message = errorMsg.orEmpty(),
            onRetry = { load() },
            modifier = Modifier.align(Alignment.Center)
          )
          itemsList.isEmpty() -> EmptyStateView(
            icon = if (isPullRequests) Icons.Default.MergeType else Icons.Default.ErrorOutline,
            title = "Todo limpio",
            subtitle = "No tienes ${if (isPullRequests) "Pull Requests" else "issues"} en esta vista.",
            modifier = Modifier.align(Alignment.Center)
          )
          else -> LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(itemsList, key = { it.id }) { issue ->
              val iconTint = when {
                issue.isPullRequest -> GithubPurple
                issue.state == "open" -> GithubGreenLight
                else -> GithubRed
              }
              val icon = when {
                issue.isPullRequest -> Icons.Default.MergeType
                issue.state == "open" -> Icons.Default.ErrorOutline
                else -> Icons.Default.CheckCircle
              }
              Card(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(MaterialTheme.shapes.medium)
                  .clickable { activeIssue = issue },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
              ) {
                Column(modifier = Modifier.padding(12.dp)) {
                  Row(verticalAlignment = Alignment.Top) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.padding(top = 2.dp).size(18.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      issue.repoFullName?.let { fullName ->
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.SpaceBetween,
                          modifier = Modifier.fillMaxWidth()
                        ) {
                          Text(
                            text = fullName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                          )
                          Text(
                            text = "#${issue.number}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                          )
                        }
                      }
                      Spacer(modifier = Modifier.height(2.dp))
                      Text(
                        text = issue.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                      )
                      Spacer(modifier = Modifier.height(4.dp))
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                      ) {
                        val rel = GitHubFormatters.formatRelativeTime(issue.updatedAt ?: issue.createdAt)
                        Text(
                          text = listOfNotNull(
                            issue.user?.login?.let { "@$it" },
                            rel.takeIf { it.isNotEmpty() }
                          ).joinToString(" · "),
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (issue.comments > 0) {
                          Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                              Icons.Outlined.ChatBubbleOutline,
                              contentDescription = null,
                              modifier = Modifier.size(13.dp),
                              tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                              text = issue.comments.toString(),
                              style = MaterialTheme.typography.labelSmall,
                              color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                          }
                        }
                      }
                    }
                  }
                  issue.repoFullName?.let { fullName ->
                    val parts = fullName.split("/", limit = 2)
                    if (parts.size == 2) {
                      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                          onClick = {
                            onDismiss()
                            onOpenRepo(parts[0], parts[1])
                          }
                        ) {
                          Text("Ir al repo", style = MaterialTheme.typography.labelSmall)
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
    }
  }

  activeIssue?.let { issue ->
    val parts = issue.repoFullName?.split("/", limit = 2)
    if (parts != null && parts.size == 2) {
      val owner = parts[0]
      val repo = parts[1]
      val onStateChanged: (String) -> Unit = { newState ->
        itemsList = itemsList.mapNotNull {
          if (it.id == issue.id) {
            if (newState != stateFilter) null else it.copy(state = newState)
          } else it
        }
      }
      val onCommentPosted: () -> Unit = {
        itemsList = itemsList.map {
          if (it.id == issue.id) it.copy(comments = it.comments + 1) else it
        }
      }
      if (issue.isPullRequest) {
        PullRequestDetailSheet(
          owner = owner,
          repoName = repo,
          issue = issue,
          apiService = apiService,
          aiRepository = aiRepository,
          hasToken = true,
          onCommentPosted = onCommentPosted,
          onStateChanged = onStateChanged,
          onDismiss = { activeIssue = null }
        )
      } else {
        IssueDetailSheet(
          owner = owner,
          repoName = repo,
          issue = issue,
          apiService = apiService,
          hasToken = true,
          onCommentPosted = onCommentPosted,
          onStateChanged = onStateChanged,
          onDismiss = { activeIssue = null }
        )
      }
    }
  }
}

enum class RepoListMode { MY_REPOS, STARRED }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyWorkReposSheet(
  mode: RepoListMode,
  apiService: GitHubApiService,
  bookmarkedIds: Set<Long>,
  onToggleBookmark: (GitHubRepo) -> Unit,
  onOpenRepo: (String, String) -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var repos by remember(mode) { mutableStateOf<List<GitHubRepo>>(emptyList()) }
  var isLoading by remember(mode) { mutableStateOf(true) }
  var errorMsg by remember(mode) { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  fun load() {
    isLoading = true
    errorMsg = null
    scope.launch {
      try {
        repos = when (mode) {
          RepoListMode.MY_REPOS -> apiService.getMyRepos(sort = "pushed", perPage = 40)
          RepoListMode.STARRED -> apiService.getStarredRepos(sort = "created", perPage = 40)
        }
      } catch (e: Exception) {
        errorMsg = GitHubFormatters.errorMessageSpanish(e)
      } finally {
        isLoading = false
      }
    }
  }

  LaunchedEffect(mode) { load() }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 20.dp)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = if (mode == RepoListMode.STARRED) Icons.Default.Star else Icons.Default.Bookmark,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary
        )
        Text(
          text = if (mode == RepoListMode.STARRED) "Repositorios con estrella" else "Mis repositorios",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
          Text(
            text = repos.size.toString(),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
          )
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 240.dp, max = 460.dp)
      ) {
        when {
          isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
          errorMsg != null -> ErrorStateView(
            message = errorMsg.orEmpty(),
            onRetry = { load() },
            modifier = Modifier.align(Alignment.Center)
          )
          repos.isEmpty() -> EmptyStateView(
            icon = Icons.Default.Star,
            title = "Lista vacía",
            subtitle = if (mode == RepoListMode.STARRED) "Aún no has dado estrella a ningún repositorio." else "No se encontraron repositorios en tu cuenta.",
            modifier = Modifier.align(Alignment.Center)
          )
          else -> LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 8.dp)
          ) {
            items(repos, key = { it.id }) { repo ->
              RepoItemCard(
                repo = repo,
                isBookmarked = bookmarkedIds.contains(repo.id),
                onRepoClick = {
                  onDismiss()
                  onOpenRepo(repo.owner.login, repo.name)
                },
                onBookmarkClick = { onToggleBookmark(repo) }
              )
            }
          }
        }
      }
    }
  }
}
