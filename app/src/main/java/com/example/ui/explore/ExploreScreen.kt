package com.example.ui.explore

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.AppSnapshotCache
import com.example.data.local.SettingsRepository
import com.example.data.model.GitHubCodeSearchItem
import com.example.data.model.GitHubCodeSearchResponse
import com.example.data.model.GitHubIssue
import com.example.data.model.GitHubIssueSearchResponse
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubUser
import com.example.data.model.RepoSearchResponse
import com.example.data.model.UserSearchResponse
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.RepoItemCard
import com.example.ui.components.UserItemCard
import com.example.ui.theme.GithubGreenLight
import com.example.ui.theme.GithubPurple
import com.example.ui.theme.GithubRed
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

enum class SearchType { REPOSITORIES, USERS, ISSUES, CODE }

enum class RepoSort(val apiValue: String, val labelRes: Int) {
  STARS("stars", R.string.sort_stars),
  FORKS("forks", R.string.sort_forks),
  UPDATED("updated", R.string.sort_updated)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
  apiService: GitHubApiService,
  settingsRepository: SettingsRepository,
  bookmarkedIds: Set<Long>,
  onToggleBookmark: (GitHubRepo) -> Unit,
  onRepoClick: (String, String) -> Unit,
  onOpenIssue: (String, String, Int) -> Unit = { owner, repo, _ -> onRepoClick(owner, repo) },
  onUserClick: (String) -> Unit
) {
  var searchQuery by rememberSaveable { mutableStateOf("kotlin android") }
  var searchType by rememberSaveable { mutableStateOf(SearchType.REPOSITORIES) }
  var sortOption by rememberSaveable { mutableStateOf(RepoSort.STARS) }
  var showAdvancedFilters by rememberSaveable { mutableStateOf(false) }
  var selectedLanguage by rememberSaveable { mutableStateOf<String?>(null) }
  var minStarsFilter by rememberSaveable { mutableStateOf<Int?>(null) }
  var updatedWindowDays by rememberSaveable { mutableStateOf<Int?>(null) }
  var currentPage by remember { mutableIntStateOf(1) }
  var totalCount by remember { mutableIntStateOf(0) }

  var repoResults by remember { mutableStateOf<List<GitHubRepo>>(emptyList()) }
  var userResults by remember { mutableStateOf<List<GitHubUser>>(emptyList()) }
  var issueResults by remember { mutableStateOf<List<GitHubIssue>>(emptyList()) }
  var codeResults by remember { mutableStateOf<List<GitHubCodeSearchItem>>(emptyList()) }
  var isLoading by remember { mutableStateOf(false) }
  var isRefreshing by remember { mutableStateOf(false) }
  var isLoadingMore by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  val context = LocalContext.current
  val snapshotCache = remember(context) { AppSnapshotCache.getInstance(context) }
  val token by settingsRepository.token.collectAsStateWithLifecycle()
  val recentSearches by settingsRepository.recentSearches.collectAsStateWithLifecycle()
  val coroutineScope = rememberCoroutineScope()
  val keyboardController = LocalSoftwareKeyboardController.current

  val quickTags = listOf("kotlin", "jetpack-compose", "android", "python", "typescript", "rust", "go", "ai")

  fun buildEffectiveQuery(
    rawQuery: String,
    lang: String?,
    minStars: Int?,
    days: Int?
  ): String {
    val parts = mutableListOf<String>()
    val clean = rawQuery.trim()
    if (clean.isNotEmpty()) parts.add(clean)
    if (!lang.isNullOrBlank()) parts.add("language:$lang")
    if (minStars != null) parts.add("stars:>=$minStars")
    if (days != null) {
      val cal = java.util.Calendar.getInstance().apply {
        add(java.util.Calendar.DAY_OF_YEAR, -days)
      }
      val dateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(cal.time)
      parts.add("pushed:>=$dateStr")
    }
    return parts.joinToString(" ")
  }

  fun executeSearch(
    query: String = searchQuery,
    type: SearchType = searchType,
    sort: RepoSort = sortOption,
    lang: String? = selectedLanguage,
    minStars: Int? = minStarsFilter,
    days: Int? = updatedWindowDays,
    page: Int = 1,
    append: Boolean = false,
    fromRefresh: Boolean = false
  ) {
    val cleanQuery = query.trim()
    if (cleanQuery.isEmpty() && lang == null) return
    val canUseCache = !append && page == 1 && !fromRefresh
    var hasCachedFallback = false
    val repoQuery = buildEffectiveQuery(cleanQuery, lang, minStars, days)
    val codeQuery = if (!lang.isNullOrBlank()) "$cleanQuery language:$lang" else cleanQuery
    val repoKey = "explore:repos:${sort.apiValue}:$repoQuery"
    val userKey = "explore:users:$cleanQuery"
    val issueKey = "explore:issues:$cleanQuery"
    val codeKey = "explore:code:$codeQuery"

    if (!append) {
      if (fromRefresh) isRefreshing = true else if (!hasCachedFallback) isLoading = true
      errorMessage = null
    } else {
      isLoadingMore = true
    }

    coroutineScope.launch {
      if (canUseCache) {
        errorMessage = null
        when (type) {
          SearchType.REPOSITORIES -> {
            val cached = snapshotCache.load(repoKey, RepoSearchResponse::class.java, freshTtlMs = 5L * 60_000L)
            if (cached != null) {
              totalCount = cached.value.totalCount
              repoResults = cached.value.items
              currentPage = 1
              isLoading = false
              if (cached.isFresh) return@launch
              hasCachedFallback = true
            }
          }
          SearchType.USERS -> {
            val cached = snapshotCache.load(userKey, UserSearchResponse::class.java, freshTtlMs = 5L * 60_000L)
            if (cached != null) {
              totalCount = cached.value.totalCount
              userResults = cached.value.items
              currentPage = 1
              isLoading = false
              if (cached.isFresh) return@launch
              hasCachedFallback = true
            }
          }
          SearchType.ISSUES -> {
            val cached = snapshotCache.load(issueKey, GitHubIssueSearchResponse::class.java, freshTtlMs = 5L * 60_000L)
            if (cached != null) {
              totalCount = cached.value.totalCount
              issueResults = cached.value.items
              currentPage = 1
              isLoading = false
              if (cached.isFresh) return@launch
              hasCachedFallback = true
            }
          }
          SearchType.CODE -> if (token.isNotBlank()) {
            val cached = snapshotCache.load(codeKey, GitHubCodeSearchResponse::class.java, freshTtlMs = 5L * 60_000L)
            if (cached != null) {
              totalCount = cached.value.totalCount
              codeResults = cached.value.items
              currentPage = 1
              isLoading = false
              if (cached.isFresh) return@launch
              hasCachedFallback = true
            }
          }
        }
      }

      try {
        when (type) {
          SearchType.REPOSITORIES -> {
            val response = apiService.searchRepositories(
              query = repoQuery,
              sort = sort.apiValue,
              page = page
            )
            totalCount = response.totalCount
            repoResults = if (append) {
              (repoResults + response.items).distinctBy { it.id }
            } else {
              response.items
            }
            if (page == 1 && !append) {
              snapshotCache.save(repoKey, response, RepoSearchResponse::class.java)
            }
          }
          SearchType.USERS -> {
            val response = apiService.searchUsers(query = cleanQuery, page = page)
            totalCount = response.totalCount
            userResults = if (append) {
              (userResults + response.items).distinctBy { it.id }
            } else {
              response.items
            }
            if (page == 1 && !append) {
              snapshotCache.save(userKey, response, UserSearchResponse::class.java)
            }
          }
          SearchType.ISSUES -> {
            val response = apiService.searchIssues(query = cleanQuery, page = page)
            totalCount = response.totalCount
            issueResults = if (append) {
              (issueResults + response.items).distinctBy { it.id }
            } else {
              response.items
            }
            if (page == 1 && !append) {
              snapshotCache.save(issueKey, response, GitHubIssueSearchResponse::class.java)
            }
          }
          SearchType.CODE -> {
            if (token.isBlank()) {
              throw IllegalStateException("GitHub exige conectar un PAT en Ajustes para buscar código globalmente.")
            }
            val response = apiService.searchCode(query = codeQuery, page = page)
            totalCount = response.totalCount
            codeResults = if (append) {
              (codeResults + response.items).distinctBy { "${it.repository?.fullName}:${it.path}" }
            } else {
              response.items
            }
            if (page == 1 && !append) {
              snapshotCache.save(codeKey, response, GitHubCodeSearchResponse::class.java)
            }
          }
        }
        currentPage = page
        if (!append) settingsRepository.addRecentSearch(cleanQuery)
      } catch (e: Exception) {
        if (!append && !hasCachedFallback) {
          errorMessage = if (e is IllegalStateException && e.message?.contains("PAT") == true) {
            e.message
          } else {
            GitHubFormatters.errorMessageSpanish(e)
          }
        }
      } finally {
        isLoading = false
        isRefreshing = false
        isLoadingMore = false
      }
    }
  }

  LaunchedEffect(Unit) {
    if (repoResults.isEmpty() && userResults.isEmpty()) {
      executeSearch(query = searchQuery)
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
  ) {
    // Branded Header + Search Controls
    Surface(
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier
          .background(
            Brush.verticalGradient(
              colors = listOf(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                MaterialTheme.colorScheme.surface
              )
            )
          )
          .statusBarsPadding()
          .padding(horizontal = 16.dp, vertical = 12.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.Code,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.explore_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
              )
            }
            Text(
              text = stringResource(R.string.explore_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          if (token.isNotBlank()) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.secondaryContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  imageVector = Icons.Default.VerifiedUser,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "PAT",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text(stringResource(R.string.search_hint)) },
          leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = null)
          },
          trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { searchQuery = "" }) {
                  Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Limpiar",
                    modifier = Modifier.size(18.dp)
                  )
                }
              }
              IconButton(
                onClick = {
                  keyboardController?.hide()
                  executeSearch()
                },
                modifier = Modifier.testTag("search_button")
              ) {
                Icon(
                  imageVector = Icons.Default.Search,
                  contentDescription = stringResource(R.string.search_action),
                  tint = MaterialTheme.colorScheme.primary
                )
              }
            }
          },
          singleLine = true,
          shape = MaterialTheme.shapes.medium,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(
            onSearch = {
              keyboardController?.hide()
              executeSearch()
            }
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("search_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Search Type + Sort Chips
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          FilterChip(
            selected = searchType == SearchType.REPOSITORIES,
            onClick = {
              if (searchType != SearchType.REPOSITORIES) {
                searchType = SearchType.REPOSITORIES
                executeSearch(type = SearchType.REPOSITORIES)
              }
            },
            label = { Text(stringResource(R.string.tab_repos)) },
            modifier = Modifier.testTag("filter_repos_chip")
          )
          FilterChip(
            selected = searchType == SearchType.USERS,
            onClick = {
              if (searchType != SearchType.USERS) {
                searchType = SearchType.USERS
                executeSearch(type = SearchType.USERS)
              }
            },
            label = { Text(stringResource(R.string.tab_users)) },
            modifier = Modifier.testTag("filter_users_chip")
          )
          FilterChip(
            selected = searchType == SearchType.ISSUES,
            onClick = {
              if (searchType != SearchType.ISSUES) {
                searchType = SearchType.ISSUES
                executeSearch(type = SearchType.ISSUES)
              }
            },
            label = { Text(stringResource(R.string.tab_issues_prs)) },
            modifier = Modifier.testTag("filter_issues_chip")
          )
          FilterChip(
            selected = searchType == SearchType.CODE,
            onClick = {
              if (searchType != SearchType.CODE) {
                searchType = SearchType.CODE
                executeSearch(type = SearchType.CODE)
              }
            },
            label = { Text(stringResource(R.string.tab_code_search)) },
            modifier = Modifier.testTag("filter_code_chip")
          )

          AnimatedVisibility(visible = searchType == SearchType.REPOSITORIES) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              RepoSort.entries.forEach { option ->
                FilterChip(
                  selected = sortOption == option,
                  onClick = {
                    if (sortOption != option) {
                      sortOption = option
                      executeSearch(sort = option)
                    }
                  },
                  label = { Text(stringResource(option.labelRes)) },
                  modifier = Modifier.testTag("sort_${option.apiValue}_chip")
                )
              }
              val hasActiveFilter = selectedLanguage != null || minStarsFilter != null || updatedWindowDays != null
              FilterChip(
                selected = showAdvancedFilters || hasActiveFilter,
                onClick = { showAdvancedFilters = !showAdvancedFilters },
                leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp)) },
                label = { Text(stringResource(R.string.explore_filters)) },
                modifier = Modifier.testTag("explore_filters_toggle_chip")
              )
            }
          }
        }

        AnimatedVisibility(visible = searchType == SearchType.REPOSITORIES && showAdvancedFilters) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val languages = listOf("kotlin", "java", "python", "typescript", "rust", "go", "swift")
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              languages.forEach { lang ->
                val selected = selectedLanguage == lang
                FilterChip(
                  selected = selected,
                  onClick = {
                    val next = if (selected) null else lang
                    selectedLanguage = next
                    executeSearch(lang = next)
                  },
                  label = { Text(lang.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall) }
                )
              }
            }
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              listOf(100 to "100+ ★", 1000 to "1k+ ★", 10000 to "10k+ ★").forEach { (stars, label) ->
                val selected = minStarsFilter == stars
                FilterChip(
                  selected = selected,
                  onClick = {
                    val next = if (selected) null else stars
                    minStarsFilter = next
                    executeSearch(minStars = next)
                  },
                  label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                )
              }
              listOf(7 to "7 días", 30 to "30 días", 365 to "1 año").forEach { (days, label) ->
                val selected = updatedWindowDays == days
                FilterChip(
                  selected = selected,
                  onClick = {
                    val next = if (selected) null else days
                    updatedWindowDays = next
                    executeSearch(days = next)
                  },
                  label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                )
              }
            }
          }
        }

        // Quick Topics / Recent Searches
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          quickTags.forEach { tag ->
            AssistChip(
              onClick = {
                searchQuery = tag
                keyboardController?.hide()
                executeSearch(query = tag)
              },
              label = { Text("#$tag", style = MaterialTheme.typography.labelSmall) }
            )
          }
          if (recentSearches.isNotEmpty()) {
            recentSearches.take(3).forEach { recent ->
              if (recent.lowercase() !in quickTags) {
                AssistChip(
                  onClick = {
                    searchQuery = recent
                    keyboardController?.hide()
                    executeSearch(query = recent)
                  },
                  leadingIcon = {
                    Icon(
                      Icons.Default.History,
                      contentDescription = null,
                      modifier = Modifier.size(14.dp)
                    )
                  },
                  label = { Text(recent, style = MaterialTheme.typography.labelSmall) }
                )
              }
            }
          }
        }
      }
    }

    // Results Area with Pull-to-Refresh & Pagination
    PullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = { executeSearch(fromRefresh = true) },
      modifier = Modifier
        .fillMaxSize()
        .weight(1f)
    ) {
      when {
        isLoading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
        errorMessage != null -> {
          ErrorStateView(
            message = errorMessage.orEmpty(),
            onRetry = { executeSearch(fromRefresh = true) },
            modifier = Modifier.align(Alignment.Center)
          )
        }
        searchType == SearchType.REPOSITORIES && repoResults.isEmpty() -> {
          EmptyStateView(
            icon = Icons.Outlined.SearchOff,
            title = "Sin repositorios",
            subtitle = "Prueba con otro lenguaje, tema o palabra clave.",
            modifier = Modifier.align(Alignment.Center)
          )
        }
        searchType == SearchType.USERS && userResults.isEmpty() -> {
          EmptyStateView(
            icon = Icons.Outlined.PersonSearch,
            title = "Sin usuarios",
            subtitle = "No encontramos perfiles para \"$searchQuery\".",
            modifier = Modifier.align(Alignment.Center)
          )
        }
        searchType == SearchType.ISSUES && issueResults.isEmpty() -> {
          EmptyStateView(
            icon = Icons.Outlined.SearchOff,
            title = "Sin issues o PRs",
            subtitle = "No hay resultados globales para \"$searchQuery\".",
            modifier = Modifier.align(Alignment.Center)
          )
        }
        searchType == SearchType.CODE && codeResults.isEmpty() -> {
          EmptyStateView(
            icon = Icons.Outlined.SearchOff,
            title = "Sin código encontrado",
            subtitle = "Prueba con otro nombre de clase, función o palabra clave.",
            modifier = Modifier.align(Alignment.Center)
          )
        }
        searchType == SearchType.REPOSITORIES -> {
          val canLoadMore = repoResults.size < totalCount && currentPage < 5
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 20.dp)
          ) {
            if (totalCount > 0) {
              item {
                Text(
                  text = "${GitHubFormatters.formatCount(totalCount)} resultados",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
              }
            }
            items(repoResults, key = { it.id }) { repo ->
              RepoItemCard(
                repo = repo,
                isBookmarked = bookmarkedIds.contains(repo.id),
                onRepoClick = { onRepoClick(repo.owner.login, repo.name) },
                onBookmarkClick = { onToggleBookmark(repo) }
              )
            }
            if (canLoadMore) {
              item {
                LoadMoreButton(isLoadingMore = isLoadingMore, testTag = "load_more_repos_btn") {
                  executeSearch(page = currentPage + 1, append = true)
                }
              }
            }
          }
        }
        searchType == SearchType.USERS -> {
          val canLoadMore = userResults.size < totalCount && currentPage < 5
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 20.dp)
          ) {
            items(userResults, key = { it.id }) { user ->
              UserItemCard(
                user = user,
                onUserClick = { onUserClick(user.login) }
              )
            }
            if (canLoadMore) {
              item {
                LoadMoreButton(isLoadingMore = isLoadingMore, testTag = "load_more_users_btn") {
                  executeSearch(page = currentPage + 1, append = true)
                }
              }
            }
          }
        }
        searchType == SearchType.ISSUES -> {
          val canLoadMore = issueResults.size < totalCount && currentPage < 5
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(issueResults, key = { it.id }) { issue ->
              GlobalIssueResultCard(
                issue = issue,
                onClick = {
                  val parts = issue.repoFullName?.split("/")
                  if (parts != null && parts.size == 2) {
                    onOpenIssue(parts[0], parts[1], issue.number)
                  }
                }
              )
            }
            if (canLoadMore) {
              item {
                LoadMoreButton(isLoadingMore = isLoadingMore, testTag = "load_more_issues_btn") {
                  executeSearch(page = currentPage + 1, append = true)
                }
              }
            }
          }
        }
        else -> {
          val canLoadMore = codeResults.size < totalCount && currentPage < 5
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(codeResults, key = { "${it.repository?.fullName}:${it.path}:${it.sha}" }) { match ->
              GlobalCodeResultCard(
                match = match,
                onClick = {
                  val parts = match.repository?.fullName?.split("/")
                  if (parts != null && parts.size == 2) {
                    onRepoClick(parts[0], parts[1])
                  }
                }
              )
            }
            if (canLoadMore) {
              item {
                LoadMoreButton(isLoadingMore = isLoadingMore, testTag = "load_more_code_btn") {
                  executeSearch(page = currentPage + 1, append = true)
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LoadMoreButton(
  isLoadingMore: Boolean,
  testTag: String,
  onClick: () -> Unit
) {
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .padding(16.dp),
    contentAlignment = Alignment.Center
  ) {
    OutlinedButton(
      onClick = onClick,
      enabled = !isLoadingMore,
      modifier = Modifier.testTag(testTag)
    ) {
      if (isLoadingMore) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        Spacer(modifier = Modifier.width(8.dp))
      }
      Text(stringResource(R.string.load_more))
    }
  }
}

@Composable
private fun GlobalIssueResultCard(
  issue: GitHubIssue,
  onClick: () -> Unit
) {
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
      .clickable(onClick = onClick),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.Top
    ) {
      Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp).padding(top = 2.dp))
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        issue.repoFullName?.let { fullName ->
          Text(
            text = "$fullName #${issue.number}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
          )
        }
        Text(
          text = issue.title,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        val rel = GitHubFormatters.formatRelativeTime(issue.updatedAt ?: issue.createdAt)
        val author = issue.user?.login?.let { "@$it" }.orEmpty()
        Text(
          text = listOfNotNull(
            if (issue.state == "open") "Abierto" else "Cerrado",
            author.takeIf { it.isNotEmpty() },
            rel.takeIf { it.isNotEmpty() }
          ).joinToString(" · "),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      if (issue.comments > 0) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp)) {
          Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
          Spacer(modifier = Modifier.width(3.dp))
          Text("${issue.comments}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }
  }
}

@Composable
private fun GlobalCodeResultCard(
  match: GitHubCodeSearchItem,
  onClick: () -> Unit
) {
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.medium)
      .clickable(onClick = onClick),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(
        Icons.AutoMirrored.Filled.InsertDriveFile,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp)
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = match.name,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = match.path,
          fontFamily = JetBrainsMonoFontFamily,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        match.repository?.fullName?.let { repoName ->
          Text(
            text = repoName,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
          )
        }
      }
    }
  }
}

