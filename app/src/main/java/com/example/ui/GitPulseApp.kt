package com.example.ui

import android.net.Uri
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.ai.AiRepository
import com.example.data.ai.FirebaseAiRepository
import com.example.data.local.BookmarkDatabase
import com.example.data.local.AppSnapshotCache
import com.example.data.local.BookmarkEntity
import com.example.data.local.BookmarksOfflineRepository
import com.example.data.local.GitHubCacheManager
import com.example.data.local.SettingsRepository
import com.example.data.local.StartTab
import com.example.data.model.GitHubRepo
import com.example.data.remote.GitHubApiService
import com.example.ui.components.OfflineBanner
import com.example.notifications.AppShortcutsManager
import com.example.notifications.GitPulseWidgetProvider
import com.example.notifications.NotificationsScheduler
import com.example.ui.ai.AiHubScreen
import com.example.ui.bookmarks.BookmarksScreen
import com.example.ui.detail.RepoDetailScreen
import com.example.ui.explore.ExploreScreen
import com.example.ui.home.HomeScreen
import com.example.ui.inbox.InboxScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.user.UserProfileScreen
import kotlinx.coroutines.launch

sealed class Screen(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector
) {
  data object Home : Screen("home", R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home)
  data object Inbox : Screen("inbox", R.string.nav_inbox, Icons.Filled.Notifications, Icons.Outlined.Notifications)
  data object Explore : Screen("explore", R.string.nav_explore, Icons.Filled.Search, Icons.Filled.Search)
  data object AiHub : Screen("ai_hub", R.string.nav_ai, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome)
  data object Settings : Screen("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
}

@Composable
fun GitPulseApp(
  settingsRepository: SettingsRepository,
  deepLinkRoute: String? = null,
  onDeepLinkConsumed: () -> Unit = {}
) {
  val navController = rememberNavController()
  val context = LocalContext.current
  val apiService = remember(settingsRepository, context) {
    GitHubApiService.create(
      tokenProvider = { settingsRepository.currentToken() },
      cacheDir = context.applicationContext.filesDir,
      isOnline = { GitHubCacheManager.isNetworkConnected(context) }
    )
  }

  val items = remember {
    listOf(Screen.Home, Screen.Inbox, Screen.Explore, Screen.AiHub, Screen.Settings)
  }
  val recentRepos by settingsRepository.recentRepos.collectAsStateWithLifecycle()

  LaunchedEffect(recentRepos) {
    AppShortcutsManager.syncDynamicShortcuts(context, recentRepos)
    GitPulseWidgetProvider.requestRefresh(context)
  }

  // Re-register the polling job on every launch so a force-stop or cleared job heals itself.
  val notificationsEnabled by settingsRepository.notificationsEnabled.collectAsStateWithLifecycle()
  LaunchedEffect(notificationsEnabled) {
    if (notificationsEnabled) {
      NotificationsScheduler.schedule(context)
    } else {
      NotificationsScheduler.cancel(context)
    }
  }

  LaunchedEffect(deepLinkRoute) {
    val route = deepLinkRoute ?: return@LaunchedEffect
    if (route in items.map { it.route }) {
      navController.navigate(route) {
        popUpTo(navController.graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
      }
    } else {
      navController.navigate(route) {
        launchSingleTop = true
      }
    }
    onDeepLinkConsumed()
  }
  val aiRepository: AiRepository = remember { FirebaseAiRepository() }
  val database = remember(context) { BookmarkDatabase.getDatabase(context) }
  val bookmarkDao = database.bookmarkDao()

  val bookmarks by bookmarkDao.getAllBookmarks().collectAsStateWithLifecycle(initialValue = emptyList())
  val bookmarkedIds = remember(bookmarks) { bookmarks.map { it.id }.toSet() }
  val coroutineScope = rememberCoroutineScope()

  fun toggleBookmark(repo: GitHubRepo) {
    coroutineScope.launch {
      if (bookmarkedIds.contains(repo.id)) {
        bookmarkDao.deleteBookmarkById(repo.id)
        AppSnapshotCache.getInstance(context).unpinRepo(repo.owner.login, repo.name)
      } else {
        // Pinned snapshots survive both the cache prune and the staleness window.
        AppSnapshotCache.getInstance(context).pinRepo(repo.owner.login, repo.name)
        bookmarkDao.insertBookmark(
          BookmarkEntity(
            id = repo.id,
            name = repo.name,
            fullName = repo.fullName,
            description = repo.description,
            htmlUrl = repo.htmlUrl,
            stargazersCount = repo.stargazersCount,
            forksCount = repo.forksCount,
            language = repo.language,
            ownerLogin = repo.owner.login,
            ownerAvatarUrl = repo.owner.avatarUrl
          )
        )
        // Cache the README and root tree right away, so the bookmark is readable offline
        // without waiting for the manual "Sincronizar offline" action.
        if (GitHubCacheManager.isNetworkConnected(context)) {
          BookmarksOfflineRepository(context).syncRepo(apiService, repo.owner.login, repo.name)
        }
      }
    }
  }

  fun navigateTopLevel(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.startDestinationId) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route
  val isImeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
  val showTopLevelNav = currentRoute in items.map { it.route } &&
    !(currentRoute == Screen.AiHub.route && isImeOpen)

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Row(modifier = Modifier.fillMaxSize()) {
      if (useRail && showTopLevelNav) {
        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
          items.forEach { screen ->
            val selected = currentRoute == screen.route
            val label = stringResource(screen.labelRes)
            NavigationRailItem(
              icon = {
                Icon(
                  imageVector = if (selected) screen.selectedIcon else screen.unselectedIcon,
                  contentDescription = label
                )
              },
              label = { Text(label, maxLines = 1) },
              selected = selected,
              onClick = { if (!selected) navigateTopLevel(screen.route) }
            )
          }
        }
      }

      Scaffold(
        modifier = Modifier.weight(1f).fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
          if (!useRail && showTopLevelNav) {
            NavigationBar {
              items.forEach { screen ->
                val selected = currentRoute == screen.route
                val label = stringResource(screen.labelRes)
                NavigationBarItem(
                  icon = {
                    Icon(
                      imageVector = if (selected) screen.selectedIcon else screen.unselectedIcon,
                      contentDescription = label
                    )
                  },
                  label = { Text(label, maxLines = 1) },
                  selected = selected,
                  onClick = { if (!selected) navigateTopLevel(screen.route) }
                )
              }
            }
          }
        }
      ) { innerPadding ->
        val initialDestination = remember {
          when (settingsRepository.startTab.value) {
            StartTab.HOME -> Screen.Home.route
            StartTab.INBOX -> Screen.Inbox.route
            StartTab.EXPLORE -> Screen.Explore.route
          }
        }
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
          OfflineBanner()
          NavHost(
            navController = navController,
            startDestination = initialDestination,
            modifier = Modifier.weight(1f)
          ) {
      composable(Screen.Home.route) {
        HomeScreen(
          apiService = apiService,
          settingsRepository = settingsRepository,
          aiRepository = aiRepository,
          bookmarks = bookmarks,
          bookmarkedIds = bookmarkedIds,
          onToggleBookmark = { toggleBookmark(it) },
          onRepoClick = { owner, repo ->
            navController.navigate("repo_detail/${Uri.encode(owner)}/${Uri.encode(repo)}")
          },
          onUserClick = { username ->
            navController.navigate("user_profile/${Uri.encode(username)}")
          },
          onOpenExplore = { navigateTopLevel(Screen.Explore.route) },
          onOpenBookmarks = { navController.navigate("bookmarks") },
          onOpenSettings = { navigateTopLevel(Screen.Settings.route) }
        )
      }
      composable(Screen.Explore.route) {
        ExploreScreen(
          apiService = apiService,
          settingsRepository = settingsRepository,
          bookmarkedIds = bookmarkedIds,
          onToggleBookmark = { toggleBookmark(it) },
          onRepoClick = { owner, repo ->
            navController.navigate("repo_detail/${Uri.encode(owner)}/${Uri.encode(repo)}")
          },
          onOpenIssue = { owner, repo, number ->
            navController.navigate("repo_detail/${Uri.encode(owner)}/${Uri.encode(repo)}?issue=$number")
          },
          onUserClick = { username ->
            navController.navigate("user_profile/${Uri.encode(username)}")
          }
        )
      }
      composable(Screen.Inbox.route) {
        InboxScreen(
          apiService = apiService,
          settingsRepository = settingsRepository,
          bookmarkedIds = bookmarkedIds,
          onToggleBookmark = { toggleBookmark(it) },
          onRepoClick = { owner, repo ->
            navController.navigate("repo_detail/${Uri.encode(owner)}/${Uri.encode(repo)}")
          },
          onOpenIssue = { owner, repo, number ->
            navController.navigate("repo_detail/${Uri.encode(owner)}/${Uri.encode(repo)}?issue=$number")
          },
          onOpenSettings = { navigateTopLevel(Screen.Settings.route) }
        )
      }
      composable("bookmarks") {
        BookmarksScreen(
          bookmarks = bookmarks,
          onToggleBookmark = { toggleBookmark(it) },
          onRepoClick = { owner, repo ->
            navController.navigate("repo_detail/${Uri.encode(owner)}/${Uri.encode(repo)}")
          },
          apiService = apiService,
          onBackClick = { navController.popBackStack() }
        )
      }
      composable(Screen.AiHub.route) {
        AiHubScreen(
          apiService = apiService,
          settingsRepository = settingsRepository,
          bookmarks = bookmarks
        )
      }
      composable(Screen.Settings.route) {
        SettingsScreen(
          apiService = apiService,
          settingsRepository = settingsRepository,
          bookmarks = bookmarks,
          onRestoreBookmarks = { imported ->
            coroutineScope.launch {
              imported.forEach { bookmarkDao.insertBookmark(it) }
            }
          },
          onUserClick = { username ->
            navController.navigate("user_profile/${Uri.encode(username)}")
          }
        )
      }
      composable(
        route = "repo_detail/{owner}/{repo}?issue={issue}",
        arguments = listOf(
          navArgument("owner") { type = NavType.StringType },
          navArgument("repo") { type = NavType.StringType },
          navArgument("issue") {
            type = NavType.IntType
            defaultValue = -1
          }
        )
      ) { backStackEntry ->
        val owner = backStackEntry.arguments?.getString("owner").orEmpty()
        val repo = backStackEntry.arguments?.getString("repo").orEmpty()
        val issueNum = backStackEntry.arguments?.getInt("issue", -1)?.takeIf { it > 0 }
        RepoDetailScreen(
          owner = owner,
          repoName = repo,
          initialIssueNumber = issueNum,
          apiService = apiService,
          settingsRepository = settingsRepository,
          aiRepository = aiRepository,
          isBookmarked = bookmarks.any { it.fullName.equals("$owner/$repo", ignoreCase = true) },
          onToggleBookmark = { toggleBookmark(it) },
          onOwnerClick = { login ->
            navController.navigate("user_profile/${Uri.encode(login)}")
          },
          onRepoClick = { forkOwner, forkRepo ->
            navController.navigate("repo_detail/${Uri.encode(forkOwner)}/${Uri.encode(forkRepo)}")
          },
          onBackClick = { navController.popBackStack() }
        )
      }
      composable(
        route = "user_profile/{username}",
        arguments = listOf(
          navArgument("username") { type = NavType.StringType }
        )
      ) { backStackEntry ->
        val username = backStackEntry.arguments?.getString("username").orEmpty()
        UserProfileScreen(
          username = username,
          apiService = apiService,
          settingsRepository = settingsRepository,
          bookmarkedIds = bookmarkedIds,
          onToggleBookmark = { toggleBookmark(it) },
          onRepoClick = { owner, repo ->
            navController.navigate("repo_detail/${Uri.encode(owner)}/${Uri.encode(repo)}")
          },
          onUserClick = { login ->
            navController.navigate("user_profile/${Uri.encode(login)}")
          },
          onBackClick = { navController.popBackStack() }
        )
      }
    }
    }
  }
  }
  }
}
