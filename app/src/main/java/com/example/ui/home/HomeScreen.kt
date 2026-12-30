package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ViewKanban
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ai.AiRepository
import com.example.data.local.AppSnapshotCache
import com.example.data.local.BookmarkEntity
import com.example.data.local.CachedHomeSummary
import com.example.data.local.SettingsRepository
import com.example.data.model.GitHubOrg
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubUser
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.detail.CreateRepoDialog
import com.example.ui.theme.GithubAmber
import com.example.ui.theme.GithubBlue
import com.example.ui.theme.GithubGreenLight
import com.example.ui.theme.GithubPurple
import com.example.ui.theme.GithubStarYellow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
  apiService: GitHubApiService,
  settingsRepository: SettingsRepository,
  aiRepository: AiRepository,
  bookmarks: List<BookmarkEntity>,
  bookmarkedIds: Set<Long>,
  onToggleBookmark: (GitHubRepo) -> Unit,
  onRepoClick: (String, String) -> Unit,
  onUserClick: (String) -> Unit,
  onOpenExplore: () -> Unit,
  onOpenBookmarks: () -> Unit,
  onOpenSettings: () -> Unit
) {
  val token by settingsRepository.token.collectAsStateWithLifecycle()
  val recentRepos by settingsRepository.recentRepos.collectAsStateWithLifecycle()
  val hasToken = token.isNotBlank()

  var currentUser by remember { mutableStateOf<GitHubUser?>(null) }
  var orgs by remember { mutableStateOf<List<GitHubOrg>>(emptyList()) }
  var openIssuesCount by remember { mutableStateOf<Int?>(null) }
  var openPrsCount by remember { mutableStateOf<Int?>(null) }
  var isRefreshing by remember { mutableStateOf(false) }

  var showIssuesSheet by remember { mutableStateOf(false) }
  var showPrsSheet by remember { mutableStateOf(false) }
  var showDiscussionsSheet by remember { mutableStateOf(false) }
  var showProjectsSheet by remember { mutableStateOf(false) }
  var showOrgsSheet by remember { mutableStateOf(false) }
  var showGistsSheet by remember { mutableStateOf(false) }
  var showCreateRepoDialog by remember { mutableStateOf(false) }
  var repoSheetMode by remember { mutableStateOf<RepoListMode?>(null) }

  val context = LocalContext.current
  val snapshotCache = remember(context) { AppSnapshotCache.getInstance(context) }
  val scope = rememberCoroutineScope()

  fun loadHomeData(fromRefresh: Boolean = false) {
    if (!hasToken) {
      currentUser = null
      orgs = emptyList()
      openIssuesCount = null
      openPrsCount = null
      return
    }
    val cacheKey = "home:summary"
    scope.launch {
      val cached = if (!fromRefresh) {
        snapshotCache.load(cacheKey, CachedHomeSummary::class.java, freshTtlMs = 2L * 60_000L)
      } else {
        null
      }
      if (cached != null) {
        currentUser = cached.value.user
        orgs = cached.value.orgs
        openIssuesCount = cached.value.openIssuesCount
        openPrsCount = cached.value.openPrsCount
        if (cached.isFresh) return@launch
      }
      if (fromRefresh) isRefreshing = true
      var loadedUser = currentUser
      var loadedOrgs = orgs
      var loadedIssues = openIssuesCount
      var loadedPrs = openPrsCount
      try {
        loadedUser = apiService.getAuthenticatedUser()
        currentUser = loadedUser
      } catch (_: Exception) { }
      try {
        loadedOrgs = apiService.getMyOrgs(perPage = 15)
        orgs = loadedOrgs
      } catch (_: Exception) { }
      try {
        loadedIssues = apiService.searchIssues("is:issue is:open involves:@me", perPage = 1).totalCount
        openIssuesCount = loadedIssues
      } catch (_: Exception) { }
      try {
        loadedPrs = apiService.searchIssues("is:pr is:open involves:@me", perPage = 1).totalCount
        openPrsCount = loadedPrs
      } catch (_: Exception) { }
      if (loadedUser != null) {
        snapshotCache.save(
          cacheKey,
          CachedHomeSummary(
            user = loadedUser,
            orgs = loadedOrgs,
            openIssuesCount = loadedIssues,
            openPrsCount = loadedPrs
          ),
          CachedHomeSummary::class.java
        )
      }
      isRefreshing = false
    }
  }

  LaunchedEffect(hasToken) { loadHomeData() }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
  ) {
    TopAppBar(
      title = {
        Text(
          text = stringResource(R.string.home_title),
          fontWeight = FontWeight.Bold
        )
      },
      actions = {
        if (hasToken) {
          IconButton(
            onClick = { showCreateRepoDialog = true },
            modifier = Modifier.testTag("home_create_repo_btn")
          ) {
            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.create_repo))
          }
        }
        IconButton(
          onClick = onOpenExplore,
          modifier = Modifier.testTag("home_search_shortcut_btn")
        ) {
          Icon(Icons.Default.Search, contentDescription = stringResource(R.string.nav_explore))
        }
        IconButton(
          onClick = {
            val login = currentUser?.login
            if (login != null) onUserClick(login) else onOpenSettings()
          },
          modifier = Modifier.testTag("home_profile_btn")
        ) {
          if (!currentUser?.avatarUrl.isNullOrEmpty()) {
            AsyncImage(
              model = currentUser?.avatarUrl,
              contentDescription = currentUser?.login ?: "Perfil",
              modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
            )
          } else {
            Icon(Icons.Default.Person, contentDescription = "Perfil")
          }
        }
      }
    )

    PullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = { loadHomeData(fromRefresh = true) },
      modifier = Modifier
        .fillMaxSize()
        .weight(1f)
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        // Signed-in Profile Greeting or PAT Prompt
        item {
          if (hasToken && currentUser != null) {
            val user = currentUser!!
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable { onUserClick(user.login) }
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                AsyncImage(
                  model = user.avatarUrl,
                  contentDescription = user.login,
                  modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = user.name?.takeIf { it.isNotBlank() } ?: "@${user.login}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                  )
                  Text(
                    text = "@${user.login}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                Icon(
                  Icons.AutoMirrored.Filled.KeyboardArrowRight,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          } else if (!hasToken) {
            Card(
              modifier = Modifier.fillMaxWidth(),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(40.dp)
                ) {
                  Icon(
                    Icons.Default.Key,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(9.dp)
                  )
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Conecta tu cuenta de GitHub",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                  )
                  Text(
                    text = "Verás tus issues, PRs, repos y organizaciones aquí.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                Button(
                  onClick = onOpenSettings,
                  modifier = Modifier.testTag("home_connect_pat_btn")
                ) {
                  Text("Conectar")
                }
              }
            }
          }
        }

        // Official GitHub App Style "Mi trabajo" Card
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = stringResource(R.string.my_work_title),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
              modifier = Modifier.padding(horizontal = 4.dp)
            )
            Card(
              modifier = Modifier.fillMaxWidth(),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
              Column {
                MyWorkRow(
                  icon = Icons.Default.ErrorOutline,
                  badgeColor = GithubGreenLight,
                  title = stringResource(R.string.my_work_issues),
                  countBadge = openIssuesCount?.toString(),
                  onClick = { if (hasToken) showIssuesSheet = true else onOpenSettings() },
                  testTag = "my_work_issues_row"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = 58.dp))
                MyWorkRow(
                  icon = Icons.Default.MergeType,
                  badgeColor = GithubBlue,
                  title = stringResource(R.string.my_work_prs),
                  countBadge = openPrsCount?.toString(),
                  onClick = { if (hasToken) showPrsSheet = true else onOpenSettings() },
                  testTag = "my_work_prs_row"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = 58.dp))
                MyWorkRow(
                  icon = Icons.Default.Forum,
                  badgeColor = GithubPurple,
                  title = stringResource(R.string.my_work_discussions),
                  countBadge = null,
                  onClick = { if (hasToken) showDiscussionsSheet = true else onOpenSettings() },
                  testTag = "my_work_discussions_row"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = 58.dp))
                MyWorkRow(
                  icon = Icons.Default.ViewKanban,
                  badgeColor = Color(0xFF4B5563),
                  title = stringResource(R.string.my_work_projects),
                  countBadge = null,
                  onClick = { if (hasToken) showProjectsSheet = true else onOpenSettings() },
                  testTag = "my_work_projects_row"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = 58.dp))
                MyWorkRow(
                  icon = Icons.Default.FolderCopy,
                  badgeColor = Color(0xFF2D333B),
                  title = stringResource(R.string.my_work_repos),
                  countBadge = null,
                  onClick = { if (hasToken) repoSheetMode = RepoListMode.MY_REPOS else onOpenSettings() },
                  testTag = "my_work_repos_row"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = 58.dp))
                MyWorkRow(
                  icon = Icons.Default.Business,
                  badgeColor = Color(0xFFFB8500),
                  title = stringResource(R.string.my_work_orgs),
                  countBadge = if (orgs.isNotEmpty()) orgs.size.toString() else null,
                  onClick = { if (hasToken) showOrgsSheet = true else onOpenSettings() },
                  testTag = "my_work_orgs_row"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = 58.dp))
                MyWorkRow(
                  icon = Icons.Default.Star,
                  badgeColor = GithubStarYellow,
                  title = stringResource(R.string.my_work_starred),
                  countBadge = null,
                  onClick = { if (hasToken) repoSheetMode = RepoListMode.STARRED else onOpenSettings() },
                  testTag = "my_work_starred_row"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = 58.dp))
                MyWorkRow(
                  icon = Icons.Default.Code,
                  badgeColor = Color(0xFF0EA5E9),
                  title = stringResource(R.string.my_work_gists),
                  countBadge = null,
                  onClick = { showGistsSheet = true },
                  testTag = "my_work_gists_row"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = 58.dp))
                MyWorkRow(
                  icon = Icons.Default.Bookmark,
                  badgeColor = GithubAmber,
                  title = stringResource(R.string.my_work_saved),
                  countBadge = if (bookmarks.isNotEmpty()) bookmarks.size.toString() else null,
                  onClick = onOpenBookmarks,
                  testTag = "my_work_saved_row"
                )
              }
            }
          }
        }

        // Organizations (when connected)
        if (orgs.isNotEmpty()) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = stringResource(R.string.home_orgs),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp)
              )
              LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(orgs, key = { it.id }) { org ->
                  Card(
                    modifier = Modifier
                      .clip(MaterialTheme.shapes.medium)
                      .clickable { onUserClick(org.login) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                      if (!org.avatarUrl.isNullOrEmpty()) {
                        AsyncImage(
                          model = org.avatarUrl,
                          contentDescription = org.login,
                          modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(6.dp))
                        )
                      } else {
                        Icon(Icons.Default.Business, contentDescription = null, modifier = Modifier.size(22.dp))
                      }
                      Text(
                        text = org.login,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // Recent Repositories Quick Jump
        if (recentRepos.isNotEmpty()) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 4.dp)
              ) {
                Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Text(
                  text = stringResource(R.string.home_recent),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold
                )
              }
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                recentRepos.take(8).forEach { fullName ->
                  val parts = fullName.split("/", limit = 2)
                  if (parts.size == 2) {
                    AssistChip(
                      onClick = { onRepoClick(parts[0], parts[1]) },
                      label = { Text(fullName, style = MaterialTheme.typography.labelSmall) }
                    )
                  }
                }
              }
            }
          }
        }

        // Offline Bookmarks Preview ("Favoritos")
        if (bookmarks.isNotEmpty()) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = stringResource(R.string.nav_saved),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onOpenBookmarks) {
                  Text(stringResource(R.string.home_see_all))
                }
              }
              Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
              ) {
                Column {
                  bookmarks.take(4).forEachIndexed { idx, bm ->
                    if (idx > 0) {
                      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = 52.dp))
                    }
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onRepoClick(bm.ownerLogin, bm.name) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      if (!bm.ownerAvatarUrl.isNullOrEmpty()) {
                        AsyncImage(
                          model = bm.ownerAvatarUrl,
                          contentDescription = bm.ownerLogin,
                          modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                        )
                      } else {
                        Icon(Icons.Default.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                      }
                      Spacer(modifier = Modifier.width(10.dp))
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = bm.fullName,
                          style = MaterialTheme.typography.titleSmall,
                          fontWeight = FontWeight.SemiBold,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                        if (!bm.description.isNullOrBlank()) {
                          Text(
                            text = bm.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                          )
                        }
                      }
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(
                        text = GitHubFormatters.formatCount(bm.stargazersCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    }
                  }
                }
              }
            }
          }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
      }
    }
  }

  // Sheets
  if (showIssuesSheet) {
    MyWorkIssuesSheet(
      isPullRequests = false,
      apiService = apiService,
      aiRepository = aiRepository,
      onOpenRepo = onRepoClick,
      onDismiss = { showIssuesSheet = false }
    )
  }

  if (showPrsSheet) {
    MyWorkIssuesSheet(
      isPullRequests = true,
      apiService = apiService,
      aiRepository = aiRepository,
      onOpenRepo = onRepoClick,
      onDismiss = { showPrsSheet = false }
    )
  }

  if (showDiscussionsSheet) {
    MyWorkDiscussionsSheet(
      apiService = apiService,
      onOpenRepo = onRepoClick,
      onDismiss = { showDiscussionsSheet = false }
    )
  }

  if (showProjectsSheet) {
    MyWorkProjectsSheet(
      apiService = apiService,
      onOpenRepo = onRepoClick,
      onDismiss = { showProjectsSheet = false }
    )
  }

  if (showOrgsSheet) {
    MyWorkOrgsSheet(
      orgs = orgs,
      apiService = apiService,
      onOrgClick = onUserClick,
      onDismiss = { showOrgsSheet = false }
    )
  }

  if (showGistsSheet) {
    MyWorkGistsSheet(
      apiService = apiService,
      aiRepository = aiRepository,
      hasToken = hasToken,
      onDismiss = { showGistsSheet = false }
    )
  }

  repoSheetMode?.let { mode ->
    MyWorkReposSheet(
      mode = mode,
      apiService = apiService,
      bookmarkedIds = bookmarkedIds,
      onToggleBookmark = onToggleBookmark,
      onOpenRepo = onRepoClick,
      onDismiss = { repoSheetMode = null }
    )
  }

  if (showCreateRepoDialog) {
    CreateRepoDialog(
      apiService = apiService,
      onCreated = { created ->
        onRepoClick(created.owner.login, created.name)
      },
      onDismiss = { showCreateRepoDialog = false }
    )
  }
}

@Composable
private fun MyWorkRow(
  icon: ImageVector,
  badgeColor: Color,
  title: String,
  countBadge: String?,
  onClick: () -> Unit,
  testTag: String
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 12.dp)
      .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Surface(
      shape = RoundedCornerShape(8.dp),
      color = badgeColor,
      modifier = Modifier.size(32.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.padding(6.dp)
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.bodyLarge,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f)
    )
    if (!countBadge.isNullOrBlank()) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant
      ) {
        Text(
          text = countBadge,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
      }
      Spacer(modifier = Modifier.width(4.dp))
    }
    Icon(
      imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
}
