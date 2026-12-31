package com.example.ui.inbox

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.NotificationsOff
import android.widget.Toast
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AppSnapshotCache
import com.example.data.local.SettingsRepository
import com.example.data.model.GitHubEvent
import com.example.data.model.GitHubNotification
import com.example.data.model.GitHubRepo
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.RepoItemCard
import com.example.ui.theme.GithubAmber
import com.example.ui.theme.GithubGreenLight
import com.example.ui.theme.GithubPurple
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.launch

enum class InboxSection { NOTIFICATIONS, TRENDING, MY_REPOS }

@OptIn(ExperimentalMaterial3Api::class)
private const val NOTIFICATIONS_PAGE_SIZE = 40

@Composable
fun InboxScreen(
  apiService: GitHubApiService,
  settingsRepository: SettingsRepository,
  bookmarkedIds: Set<Long>,
  onToggleBookmark: (GitHubRepo) -> Unit,
  onRepoClick: (String, String) -> Unit,
  onOpenIssue: (String, String, Int) -> Unit = { owner, repo, _ -> onRepoClick(owner, repo) },
  onOpenSettings: () -> Unit
) {
  val context = LocalContext.current
  val mutedToast = stringResource(R.string.inbox_muted_toast)
  val muteFailedTemplate = stringResource(R.string.inbox_mute_failed)
  val token by settingsRepository.token.collectAsStateWithLifecycle()
  val recentRepos by settingsRepository.recentRepos.collectAsStateWithLifecycle()
  val hasToken = token.isNotBlank()

  var selectedSection by rememberSaveable {
    mutableStateOf(if (hasToken) InboxSection.NOTIFICATIONS else InboxSection.TRENDING)
  }
  var showAllNotifications by rememberSaveable { mutableStateOf(settingsRepository.inboxDefaultAll.value) }
  var reasonFilter by rememberSaveable { mutableStateOf("all") }

  val snapshotCache = remember(context) { AppSnapshotCache.getInstance(context) }
  var notifications by remember { mutableStateOf<List<GitHubNotification>>(emptyList()) }
  var notificationPage by remember { mutableStateOf(1) }
  var hasMoreNotifications by remember { mutableStateOf(false) }
  var isLoadingMoreNotifications by remember { mutableStateOf(false) }
  var trendingRepos by remember { mutableStateOf<List<GitHubRepo>>(emptyList()) }
  var myRepos by remember { mutableStateOf<List<GitHubRepo>>(emptyList()) }
  var events by remember { mutableStateOf<List<GitHubEvent>>(emptyList()) }

  var isLoading by remember { mutableStateOf(false) }
  var isRefreshing by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  fun recentDateIso(daysAgo: Int): String {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
      timeZone = TimeZone.getTimeZone("UTC")
    }
    return sdf.format(cal.time)
  }

  fun loadSection(section: InboxSection, fromRefresh: Boolean = false) {
    errorMessage = null
    val notifKey = "inbox:notifications:all=$showAllNotifications"
    val eventsKey = "inbox:events"
    val trendingKey = "inbox:trending:${recentDateIso(7)}"
    val myReposKey = "inbox:my_repos"

    scope.launch {
      val hasCachedFallback = when (section) {
        InboxSection.NOTIFICATIONS -> {
          if (!hasToken) {
            isLoading = false
            isRefreshing = false
            return@launch
          }
          val cachedNotifs = if (!fromRefresh) {
            snapshotCache.loadList(notifKey, GitHubNotification::class.java, freshTtlMs = 60_000L)
          } else null
          val cachedEvents = if (!fromRefresh) {
            snapshotCache.loadList(eventsKey, GitHubEvent::class.java, freshTtlMs = 2L * 60_000L)
          } else null
          if (cachedNotifs != null) {
            notifications = cachedNotifs.value
            if (cachedEvents != null) events = cachedEvents.value
            isLoading = false
            if (cachedNotifs.isFresh) return@launch
            true
          } else {
            false
          }
        }
        InboxSection.TRENDING -> {
          val cachedTrending = if (!fromRefresh) {
            snapshotCache.loadList(trendingKey, GitHubRepo::class.java, freshTtlMs = 10L * 60_000L)
          } else null
          if (cachedTrending != null) {
            trendingRepos = cachedTrending.value
            isLoading = false
            if (cachedTrending.isFresh) return@launch
            true
          } else {
            false
          }
        }
        InboxSection.MY_REPOS -> {
          if (!hasToken) {
            isLoading = false
            isRefreshing = false
            return@launch
          }
          val cachedMine = if (!fromRefresh) {
            snapshotCache.loadList(myReposKey, GitHubRepo::class.java, freshTtlMs = 3L * 60_000L)
          } else null
          if (cachedMine != null) {
            myRepos = cachedMine.value
            isLoading = false
            if (cachedMine.isFresh) return@launch
            true
          } else {
            false
          }
        }
      }

      if (fromRefresh) isRefreshing = true else if (!hasCachedFallback) isLoading = true

      try {
        when (section) {
          InboxSection.NOTIFICATIONS -> {
            val freshNotifs = apiService.getNotifications(all = showAllNotifications)
            notifications = freshNotifs
            notificationPage = 1
            hasMoreNotifications = freshNotifs.size >= NOTIFICATIONS_PAGE_SIZE
            snapshotCache.saveList(notifKey, freshNotifs, GitHubNotification::class.java)
            try {
              val me = apiService.getAuthenticatedUser()
              val freshEvents = apiService.getReceivedEvents(me.login, perPage = 15)
              events = freshEvents
              snapshotCache.saveList(eventsKey, freshEvents, GitHubEvent::class.java)
            } catch (_: Exception) {
              // Events are supplementary
            }
          }
          InboxSection.TRENDING -> {
            val query = "created:>${recentDateIso(7)} stars:>5"
            val freshTrending = apiService.searchRepositories(
              query = query,
              sort = "stars",
              order = "desc",
              perPage = 25
            ).items
            trendingRepos = freshTrending
            snapshotCache.saveList(trendingKey, freshTrending, GitHubRepo::class.java)
          }
          InboxSection.MY_REPOS -> {
            val freshMine = apiService.getMyRepos(sort = "pushed", perPage = 30)
            myRepos = freshMine
            snapshotCache.saveList(myReposKey, freshMine, GitHubRepo::class.java)
          }
        }
      } catch (e: Exception) {
        if (!hasCachedFallback) {
          errorMessage = GitHubFormatters.errorMessageSpanish(e)
        }
      } finally {
        isLoading = false
        isRefreshing = false
      }
    }
  }

  fun loadMoreNotifications() {
    if (isLoadingMoreNotifications || !hasMoreNotifications) return
    isLoadingMoreNotifications = true
    val notifKey = "inbox:notifications:all=$showAllNotifications"
    scope.launch {
      try {
        val nextPage = notificationPage + 1
        val more = apiService.getNotifications(
          all = showAllNotifications,
          perPage = NOTIFICATIONS_PAGE_SIZE,
          page = nextPage
        )
        if (more.isEmpty()) {
          hasMoreNotifications = false
        } else {
          val known = notifications.mapTo(HashSet()) { it.id }
          notifications = notifications + more.filterNot { it.id in known }
          notificationPage = nextPage
          hasMoreNotifications = more.size >= NOTIFICATIONS_PAGE_SIZE
          snapshotCache.saveList(notifKey, notifications, GitHubNotification::class.java)
        }
      } catch (e: Exception) {
        Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
      } finally {
        isLoadingMoreNotifications = false
      }
    }
  }

  LaunchedEffect(selectedSection, showAllNotifications, hasToken) {
    loadSection(selectedSection)
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
  ) {
    TopAppBar(
      title = {
        Text(
          text = stringResource(R.string.inbox_title),
          fontWeight = FontWeight.Bold
        )
      },
      actions = {
        if (selectedSection == InboxSection.NOTIFICATIONS && hasToken && notifications.any { it.unread }) {
          IconButton(
            onClick = {
              scope.launch {
                try {
                  apiService.markAllNotificationsRead()
                  notifications = notifications.map { it.copy(unread = false) }
                  snapshotCache.saveList(
                    "inbox:notifications:all=$showAllNotifications",
                    notifications,
                    GitHubNotification::class.java
                  )
                } catch (_: Exception) { }
              }
            },
            modifier = Modifier.testTag("mark_all_read_btn")
          ) {
            Icon(
              Icons.Default.DoneAll,
              contentDescription = stringResource(R.string.mark_all_read)
            )
          }
        }
      }
    )

    // Section Filter Chips
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      FilterChip(
        selected = selectedSection == InboxSection.TRENDING,
        onClick = { selectedSection = InboxSection.TRENDING },
        leadingIcon = { Icon(Icons.Default.Whatshot, contentDescription = null, modifier = Modifier.size(16.dp)) },
        label = { Text(stringResource(R.string.inbox_trending)) },
        modifier = Modifier.testTag("inbox_trending_chip")
      )
      FilterChip(
        selected = selectedSection == InboxSection.NOTIFICATIONS,
        onClick = { selectedSection = InboxSection.NOTIFICATIONS },
        leadingIcon = { Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp)) },
        label = { Text(stringResource(R.string.inbox_notifications)) },
        modifier = Modifier.testTag("inbox_notifications_chip")
      )
      FilterChip(
        selected = selectedSection == InboxSection.MY_REPOS,
        onClick = { selectedSection = InboxSection.MY_REPOS },
        label = { Text(stringResource(R.string.inbox_my_repos)) },
        modifier = Modifier.testTag("inbox_my_repos_chip")
      )
    }

    // Recent Repos Quick Jump Bar (Daily Shortcut)
    if (recentRepos.isNotEmpty()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(
          Icons.Default.History,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(16.dp)
        )
        recentRepos.take(6).forEach { fullName ->
          val parts = fullName.split("/", limit = 2)
          if (parts.size == 2) {
            AssistChip(
              onClick = { onRepoClick(parts[0], parts[1]) },
              label = { Text(parts[1], style = MaterialTheme.typography.labelSmall) }
            )
          }
        }
      }
    }

    PullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = { loadSection(selectedSection, fromRefresh = true) },
      modifier = Modifier
        .fillMaxSize()
        .weight(1f)
    ) {
      when {
        (selectedSection == InboxSection.NOTIFICATIONS || selectedSection == InboxSection.MY_REPOS) && !hasToken -> {
          TokenRequiredCard(
            onOpenSettings = onOpenSettings,
            modifier = Modifier
              .align(Alignment.Center)
              .padding(24.dp)
          )
        }
        isLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
        errorMessage != null -> ErrorStateView(
          message = errorMessage.orEmpty(),
          onRetry = { loadSection(selectedSection, fromRefresh = true) },
          modifier = Modifier.align(Alignment.Center)
        )
        selectedSection == InboxSection.TRENDING -> {
          if (trendingRepos.isEmpty()) {
            EmptyStateView(
              icon = Icons.Default.Whatshot,
              title = stringResource(R.string.inbox_trending_empty_title),
              subtitle = stringResource(R.string.inbox_trending_empty_subtitle),
              modifier = Modifier.align(Alignment.Center)
            )
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(top = 6.dp, bottom = 20.dp)
            ) {
              item {
                Text(
                  text = stringResource(R.string.inbox_trending_subtitle),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
              }
              items(trendingRepos, key = { it.id }) { repo ->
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
        selectedSection == InboxSection.MY_REPOS -> {
          if (myRepos.isEmpty()) {
            EmptyStateView(
              icon = Icons.Default.Notifications,
              title = stringResource(R.string.inbox_my_repos_empty_title),
              subtitle = stringResource(R.string.inbox_my_repos_empty_subtitle),
              modifier = Modifier.align(Alignment.Center)
            )
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(top = 6.dp, bottom = 20.dp)
            ) {
              items(myRepos, key = { it.id }) { repo ->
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
        else -> {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            item {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                FilterChip(
                  selected = !showAllNotifications,
                  onClick = { showAllNotifications = false },
                  label = { Text(stringResource(R.string.inbox_filter_unread)) }
                )
                FilterChip(
                  selected = showAllNotifications,
                  onClick = { showAllNotifications = true },
                  label = { Text(stringResource(R.string.inbox_filter_all)) }
                )
                listOf(
                  "all" to stringResource(R.string.inbox_reason_all),
                  "mention" to stringResource(R.string.inbox_reason_mention),
                  "review_requested" to stringResource(R.string.inbox_reason_review),
                  "assign" to stringResource(R.string.inbox_reason_assign)
                ).forEach { (key, label) ->
                  FilterChip(
                    selected = reasonFilter == key,
                    onClick = { reasonFilter = key },
                    label = { Text(label) }
                  )
                }
              }
            }

            val visibleNotifications = if (reasonFilter == "all") {
              notifications
            } else {
              notifications.filter { it.reason == reasonFilter }
            }

            if (visibleNotifications.isEmpty()) {
              item {
                EmptyStateView(
                  icon = Icons.Outlined.NotificationsNone,
                  title = stringResource(R.string.inbox_caught_up_title),
                  subtitle = if (showAllNotifications) {
                    stringResource(R.string.inbox_caught_up_all)
                  } else {
                    stringResource(R.string.inbox_caught_up_unread)
                  }
                )
              }
            } else {
              items(visibleNotifications, key = { it.id }) { notif ->
                val issueNum = remember(notif.subject.url) {
                  val url = notif.subject.url.orEmpty()
                  if (url.contains("/issues/") || url.contains("/pulls/")) {
                    url.substringAfterLast('/').toIntOrNull()
                  } else null
                }
                NotificationCard(
                  notification = notif,
                  onOpen = {
                    if (issueNum != null) {
                      onOpenIssue(notif.repository.owner.login, notif.repository.name, issueNum)
                    } else {
                      onRepoClick(notif.repository.owner.login, notif.repository.name)
                    }
                  },
                  onMarkRead = {
                    scope.launch {
                      try {
                        apiService.markThreadRead(notif.id)
                        notifications = notifications.map {
                          if (it.id == notif.id) it.copy(unread = false) else it
                        }
                        snapshotCache.saveList(
                          "inbox:notifications:all=$showAllNotifications",
                          notifications,
                          GitHubNotification::class.java
                        )
                      } catch (_: Exception) { }
                    }
                  },
                  onMute = {
                    scope.launch {
                      try {
                        val resp = apiService.unsubscribeNotificationThread(notif.id)
                        if (resp.isSuccessful) {
                          notifications = notifications.filterNot { it.id == notif.id }
                          snapshotCache.saveList(
                            "inbox:notifications:all=$showAllNotifications",
                            notifications,
                            GitHubNotification::class.java
                          )
                          Toast.makeText(context, mutedToast, Toast.LENGTH_SHORT).show()
                        } else {
                          Toast.makeText(context, String.format(muteFailedTemplate, resp.code()), Toast.LENGTH_SHORT).show()
                        }
                      } catch (e: Exception) {
                        Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                      }
                    }
                  }
                )
              }
              if (hasMoreNotifications) {
                item {
                  Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    OutlinedButton(
                      onClick = { loadMoreNotifications() },
                      enabled = !isLoadingMoreNotifications,
                      modifier = Modifier.testTag("load_more_notifications_btn")
                    ) {
                      if (isLoadingMoreNotifications) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                      } else {
                        Text(stringResource(R.string.inbox_load_more))
                      }
                    }
                  }
                }
              }
            }

            if (events.isNotEmpty()) {
              item {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                  text = stringResource(R.string.inbox_recent_activity),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(vertical = 4.dp)
                )
              }
              items(events.take(10), key = { it.id }) { event ->
                EventCard(
                  event = event,
                  onOpenRepo = {
                    val parts = event.repo.name.split("/", limit = 2)
                    if (parts.size == 2) onRepoClick(parts[0], parts[1])
                  }
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun NotificationCard(
  notification: GitHubNotification,
  onOpen: () -> Unit,
  onMarkRead: () -> Unit,
  onMute: () -> Unit
) {
  val (icon, tint) = when (notification.subject.type) {
    "PullRequest" -> Icons.Default.MergeType to GithubPurple
    "Release" -> Icons.Default.LocalOffer to GithubAmber
    else -> Icons.Default.ErrorOutline to GithubGreenLight
  }

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.medium)
      .clickable(onClick = onOpen),
    colors = CardDefaults.cardColors(
      containerColor = if (notification.unread) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
      } else {
        MaterialTheme.colorScheme.surface
      }
    ),
    border = BorderStroke(
      1.dp,
      if (notification.unread) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
      else MaterialTheme.colorScheme.outline
    )
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = notification.repository.fullName,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = notification.subject.title,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = if (notification.unread) FontWeight.SemiBold else FontWeight.Normal,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
        val rel = GitHubFormatters.formatRelativeTime(notification.updatedAt)
        Text(
          text = "${notification.reason}${if (rel.isNotEmpty()) " · $rel" else ""}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      IconButton(onClick = onMute) {
        Icon(
          Icons.Outlined.NotificationsOff,
          contentDescription = stringResource(R.string.mute_thread),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp)
        )
      }
      if (notification.unread) {
        IconButton(onClick = onMarkRead) {
          Icon(
            Icons.Default.Check,
            contentDescription = stringResource(R.string.inbox_mark_read),
            tint = MaterialTheme.colorScheme.primary
          )
        }
      }
    }
  }
}

@Composable
private fun EventCard(
  event: GitHubEvent,
  onOpenRepo: () -> Unit
) {
  val actionText = when (event.type) {
    "WatchEvent" -> stringResource(R.string.inbox_event_star)
    "ForkEvent" -> stringResource(R.string.inbox_event_fork)
    "PushEvent" -> stringResource(R.string.inbox_event_push)
    "PullRequestEvent" -> stringResource(R.string.inbox_event_pr)
    "IssuesEvent" -> stringResource(R.string.inbox_event_issue)
    "CreateEvent" -> stringResource(R.string.inbox_event_create)
    "ReleaseEvent" -> stringResource(R.string.inbox_event_release)
    else -> stringResource(R.string.inbox_event_activity)
  }

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.small)
      .clickable(onClick = onOpenRepo),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      if (!event.actor.avatarUrl.isNullOrEmpty()) {
        AsyncImage(
          model = event.actor.avatarUrl,
          contentDescription = event.actor.login,
          modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
        )
        Spacer(modifier = Modifier.width(10.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "@${event.actor.login} $actionText ${event.repo.name}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
        val rel = GitHubFormatters.formatRelativeTime(event.createdAt)
        if (rel.isNotEmpty()) {
          Text(
            text = rel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }
  }
}

@Composable
private fun TokenRequiredCard(
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
  ) {
    Column(
      modifier = Modifier.padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(60.dp)
      ) {
        Icon(
          Icons.Default.Key,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(16.dp)
        )
      }
      Spacer(modifier = Modifier.height(14.dp))
      Text(
        text = stringResource(R.string.inbox_no_token_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = stringResource(R.string.inbox_no_token_subtitle),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Spacer(modifier = Modifier.height(16.dp))
      Button(
        onClick = onOpenSettings,
        modifier = Modifier.testTag("go_to_settings_btn")
      ) {
        Text(stringResource(R.string.inbox_go_to_settings))
      }
    }
  }
}
