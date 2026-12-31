package com.example.ui.detail

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ForkRight
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.example.data.ai.AiUiState
import com.example.data.local.AppSnapshotCache
import com.example.data.local.BookmarksOfflineRepository
import com.example.data.local.CachedFileContent
import com.example.data.local.CachedRepoSnapshot
import com.example.data.local.ReadmeCache
import com.example.data.local.SettingsRepository
import com.example.data.local.SnapshotLoader
import com.example.data.model.GitHubBranch
import com.example.data.model.GitHubCodeSearchItem
import com.example.data.model.GitHubCommitItem
import com.example.data.model.GitHubContentItem
import com.example.data.model.GitHubIssue
import com.example.data.model.GitHubLabel
import com.example.data.model.GitHubRelease
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubWorkflowRun
import com.example.data.model.UpdateSubscriptionRequest
import com.example.data.remote.GitHubApiService
import com.example.data.util.DownloadsHelper
import com.example.data.util.GitHubFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.MarkdownView
import com.example.ui.components.rememberIsOnline
import com.example.ui.theme.GithubGreenLight
import com.example.ui.theme.GithubPurple
import com.example.ui.theme.GithubRed
import com.example.ui.theme.GithubStarYellow
import kotlinx.coroutines.launch

enum class DetailTab(val labelRes: Int) {
  README(R.string.tab_readme),
  CODE(R.string.tab_code),
  COMMITS(R.string.tab_commits),
  ISSUES(R.string.tab_issues),
  DISCUSSIONS(R.string.tab_discussions),
  ACTIONS(R.string.tab_actions),
  RELEASES(R.string.tab_releases),
  AI_SUMMARY(R.string.tab_ai_summary)
}

private enum class IssueTypeFilter { ALL, ISSUES, PRS }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RepoDetailScreen(
  owner: String,
  repoName: String,
  apiService: GitHubApiService,
  settingsRepository: SettingsRepository,
  aiRepository: AiRepository,
  isBookmarked: Boolean,
  onToggleBookmark: (GitHubRepo) -> Unit,
  onOwnerClick: (String) -> Unit,
  onRepoClick: (String, String) -> Unit = { _, _ -> },
  initialIssueNumber: Int? = null,
  onBackClick: () -> Unit
) {
  val token by settingsRepository.token.collectAsStateWithLifecycle()
  val codeFontScale by settingsRepository.codeFontScale.collectAsStateWithLifecycle()
  val codeWordWrap by settingsRepository.codeWordWrap.collectAsStateWithLifecycle()
  val hasToken = token.isNotBlank()

  var repo by remember { mutableStateOf<GitHubRepo?>(null) }
  var isStarred by remember { mutableStateOf(false) }
  var isTogglingStar by remember { mutableStateOf(false) }
  var isWatching by remember { mutableStateOf(false) }
  var isTogglingWatch by remember { mutableStateOf(false) }
  var showForkDialog by remember { mutableStateOf(false) }
  var isForking by remember { mutableStateOf(false) }
  var readmeText by remember { mutableStateOf<String?>(null) }
  var isReadmeOfflineCopy by remember { mutableStateOf(false) }
  var aiState by remember { mutableStateOf<AiUiState>(AiUiState.Idle) }
  var selectedTab by rememberSaveable { mutableStateOf(DetailTab.README) }
  var isLoading by remember { mutableStateOf(true) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  // Branches
  var selectedBranch by rememberSaveable { mutableStateOf("main") }
  var branches by remember { mutableStateOf<List<GitHubBranch>>(emptyList()) }
  var showBranchPicker by remember { mutableStateOf(false) }
  var showCreateBranchDialog by remember { mutableStateOf(false) }
  var showCompareBranchesSheet by remember { mutableStateOf(false) }

  // Code Explorer State
  var currentPath by rememberSaveable { mutableStateOf("") }
  var contents by remember { mutableStateOf<List<GitHubContentItem>>(emptyList()) }
  var isCodeLoading by remember { mutableStateOf(false) }
  var codeError by remember { mutableStateOf<String?>(null) }
  var viewingFileName by remember { mutableStateOf<String?>(null) }
  var viewingFileContent by remember { mutableStateOf<String?>(null) }
  var viewingFileSha by remember { mutableStateOf<String?>(null) }
  var cachedFilesRevision by remember { mutableIntStateOf(0) }
  val isOnline = rememberIsOnline()
  val fileNotDownloadedMessage = stringResource(R.string.file_not_downloaded)
  var viewingSearchHint by remember { mutableStateOf("") }
  var isFileLoading by remember { mutableStateOf(false) }
  var showCreateFileDialog by remember { mutableStateOf(false) }

  // Repo Code Search State
  var showCodeSearch by remember { mutableStateOf(false) }
  var codeSearchQuery by remember { mutableStateOf("") }
  var codeSearchResults by remember { mutableStateOf<List<GitHubCodeSearchItem>>(emptyList()) }
  var isCodeSearching by remember { mutableStateOf(false) }
  var codeSearchError by remember { mutableStateOf<String?>(null) }
  var hasRunCodeSearch by remember { mutableStateOf(false) }

  // Commits State
  var commits by remember { mutableStateOf<List<GitHubCommitItem>>(emptyList()) }
  var isCommitsLoading by remember { mutableStateOf(false) }
  var commitsError by remember { mutableStateOf<String?>(null) }
  var selectedCommitSha by remember { mutableStateOf<String?>(null) }

  // Issues & PRs State
  var issueState by rememberSaveable { mutableStateOf("open") }
  var issueTypeFilter by rememberSaveable { mutableStateOf(IssueTypeFilter.ALL) }
  var issueQuery by rememberSaveable { mutableStateOf("") }
  var selectedLabelFilter by rememberSaveable { mutableStateOf<String?>(null) }
  var repoLabels by remember { mutableStateOf<List<GitHubLabel>>(emptyList()) }
  var issues by remember { mutableStateOf<List<GitHubIssue>>(emptyList()) }
  var isIssuesLoading by remember { mutableStateOf(false) }
  var isLoadingMoreIssues by remember { mutableStateOf(false) }
  var issuePage by remember { mutableStateOf(1) }
  var hasMoreIssues by remember { mutableStateOf(false) }
  var issuesError by remember { mutableStateOf<String?>(null) }
  var selectedIssue by remember { mutableStateOf<GitHubIssue?>(null) }
  var showCreateIssueDialog by remember { mutableStateOf(false) }
  var showCreatePrDialog by remember { mutableStateOf(false) }

  // GitHub Actions State
  var workflowRuns by remember { mutableStateOf<List<GitHubWorkflowRun>>(emptyList()) }
  var isActionsLoading by remember { mutableStateOf(false) }
  var actionsError by remember { mutableStateOf<String?>(null) }

  // Releases State
  var releases by remember { mutableStateOf<List<GitHubRelease>>(emptyList()) }
  var isReleasesLoading by remember { mutableStateOf(false) }
  var releasesError by remember { mutableStateOf<String?>(null) }
  var showCreateReleaseDialog by remember { mutableStateOf(false) }
  var editingRelease by remember { mutableStateOf<GitHubRelease?>(null) }
  var deletingRelease by remember { mutableStateOf<GitHubRelease?>(null) }
  var isDeletingRelease by remember { mutableStateOf(false) }
  var showInsightsSheet by remember { mutableStateOf(false) }
  var showRepoSettingsDialog by remember { mutableStateOf(false) }
  var showManageLabelsDialog by remember { mutableStateOf(false) }
  var showManageMilestonesDialog by remember { mutableStateOf(false) }
  var showCollaboratorsDialog by remember { mutableStateOf(false) }
  var showStargazersSheet by remember { mutableStateOf(false) }
  var showForksSheet by remember { mutableStateOf(false) }
  var isDownloadingZip by remember { mutableStateOf(false) }

  val context = LocalContext.current
  val readmeCache = remember(context) { ReadmeCache(context) }
  val offlineRepo = remember(context) { BookmarksOfflineRepository(context) }
  val snapshotCache = remember(context) { AppSnapshotCache.getInstance(context) }
  val scope = rememberCoroutineScope()

  fun applyRepoSnapshot(snapshot: CachedRepoSnapshot, fromCache: Boolean) {
    repo = snapshot.repo
    selectedBranch = snapshot.repo.defaultBranch ?: "main"
    if (!fromCache || snapshot.branches.isNotEmpty()) {
      branches = snapshot.branches
    }
    val readme = snapshot.readme ?: readmeCache.load(owner, repoName)
    if (!readme.isNullOrBlank()) {
      readmeText = readme
    }
  }

  /** Network half of the header: publishes the repo as soon as it arrives so the top of the
   *  screen paints before the README, the star state and the branch list finish. */
  suspend fun fetchRepoSnapshot(): CachedRepoSnapshot {
    val loaded = apiService.getRepository(owner, repoName)
    repo = loaded
    selectedBranch = loaded.defaultBranch ?: "main"
    isLoading = false
    settingsRepository.addRecentRepo(loaded.fullName)

    var resolvedReadme = readmeText
    try {
      val readme = apiService.getReadme(owner, repoName, ref = selectedBranch)
      val decoded = GitHubFormatters.decodeBase64Content(readme.content)
      readmeText = decoded.ifBlank { "El archivo README está vacío." }
      if (decoded.isNotBlank()) {
        resolvedReadme = decoded
        readmeCache.save(owner, repoName, decoded)
      }
    } catch (_: Exception) {
      val cached = readmeCache.load(owner, repoName)
      if (cached != null) {
        readmeText = cached
        resolvedReadme = cached
        isReadmeOfflineCopy = true
      } else if (readmeText.isNullOrBlank()) {
        readmeText = "Este repositorio no tiene README disponible."
      }
    }

    if (hasToken) {
      try {
        isStarred = apiService.isRepoStarred(owner, repoName).isSuccessful
      } catch (_: Exception) { }
      try {
        isWatching = apiService.getRepoSubscription(owner, repoName).subscribed
      } catch (_: Exception) {
        isWatching = false
      }
    }

    try {
      branches = apiService.getBranches(owner, repoName)
    } catch (_: Exception) { }

    return CachedRepoSnapshot(repo = loaded, branches = branches, readme = resolvedReadme)
  }

  fun loadRepository(forceRefresh: Boolean = false) {
    errorMessage = null
    isReadmeOfflineCopy = false

    scope.launch {
      val cachedSnapshot = if (!forceRefresh) snapshotCache.loadRepoSnapshot(owner, repoName) else null
      SnapshotLoader.load(
        cached = cachedSnapshot,
        fetch = { fetchRepoSnapshot() },
        save = { snapshotCache.saveRepoSnapshot(owner, repoName, it) }
      ).collect { event ->
        when (event) {
          SnapshotLoader.Event.Loading -> isLoading = true
          is SnapshotLoader.Event.Cached -> {
            applyRepoSnapshot(event.value, fromCache = true)
            isLoading = false
          }
          is SnapshotLoader.Event.Fresh -> {
            applyRepoSnapshot(event.value, fromCache = false)
            isLoading = false
          }
          is SnapshotLoader.Event.Failed -> {
            if (repo == null) {
              val cached = readmeCache.load(owner, repoName)
              if (cached != null) {
                readmeText = cached
                isReadmeOfflineCopy = true
              }
              errorMessage = event.message
            }
            isLoading = false
          }
        }
      }
    }
  }

  fun toggleGitHubStar() {
    val currentRepo = repo ?: return
    if (!hasToken) {
      Toast.makeText(context, "Conecta tu PAT en Ajustes para dar estrellas en GitHub", Toast.LENGTH_SHORT).show()
      return
    }
    if (isTogglingStar) return
    isTogglingStar = true
    scope.launch {
      try {
        val response = if (isStarred) {
          apiService.unstarRepo(owner, repoName)
        } else {
          apiService.starRepo(owner, repoName)
        }
        if (response.isSuccessful) {
          val next = !isStarred
          isStarred = next
          repo = currentRepo.copy(
            stargazersCount = (currentRepo.stargazersCount + if (next) 1 else -1).coerceAtLeast(0)
          )
          Toast.makeText(
            context,
            if (next) "Estrella añadida en GitHub" else "Estrella quitada en GitHub",
            Toast.LENGTH_SHORT
          ).show()
        } else {
          Toast.makeText(context, "No se pudo actualizar estrella (${response.code()})", Toast.LENGTH_SHORT).show()
        }
      } catch (e: Exception) {
        Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
      } finally {
        isTogglingStar = false
      }
    }
  }

  fun toggleWatch() {
    if (!hasToken) {
      Toast.makeText(context, "Conecta tu PAT en Ajustes para seguir repositorios", Toast.LENGTH_SHORT).show()
      return
    }
    if (isTogglingWatch) return
    isTogglingWatch = true
    scope.launch {
      try {
        if (isWatching) {
          val resp = apiService.deleteRepoSubscription(owner, repoName)
          if (resp.isSuccessful) {
            isWatching = false
            Toast.makeText(context, "Dejaste de seguir este repositorio", Toast.LENGTH_SHORT).show()
          } else {
            Toast.makeText(context, "Error (${resp.code()})", Toast.LENGTH_SHORT).show()
          }
        } else {
          val resp = apiService.updateRepoSubscription(owner, repoName, UpdateSubscriptionRequest(subscribed = true))
          isWatching = resp.subscribed
          Toast.makeText(context, "Ahora sigues este repositorio", Toast.LENGTH_SHORT).show()
        }
      } catch (e: Exception) {
        Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
      } finally {
        isTogglingWatch = false
      }
    }
  }

  fun performFork() {
    if (isForking) return
    isForking = true
    scope.launch {
      try {
        val forked = apiService.forkRepo(owner, repoName)
        showForkDialog = false
        Toast.makeText(context, "Fork creado: ${forked.fullName}", Toast.LENGTH_SHORT).show()
        onRepoClick(forked.owner.login, forked.name)
      } catch (e: Exception) {
        Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
      } finally {
        isForking = false
      }
    }
  }

  fun loadContents(path: String, branch: String = selectedBranch, forceRefresh: Boolean = false) {
    codeError = null
    scope.launch {
      val cachedDir = if (!forceRefresh) snapshotCache.loadDirContents(owner, repoName, branch, path) else null
      if (cachedDir != null) {
        contents = cachedDir.value
        currentPath = path
        isCodeLoading = false
        if (cachedDir.isFresh) return@launch
      } else {
        isCodeLoading = true
      }
      try {
        val raw = if (path.isBlank()) {
          apiService.getRootContents(owner, repoName, ref = branch)
        } else {
          apiService.getContents(owner, repoName, path, ref = branch)
        }
        contents = raw.sortedWith(compareBy({ it.type != "dir" }, { it.name.lowercase() }))
        currentPath = path
        snapshotCache.saveDirContents(owner, repoName, branch, path, contents)
        if (path.isBlank() && isBookmarked) {
          offlineRepo.saveRootContents(owner, repoName, contents)
        }
      } catch (e: Exception) {
        if (cachedDir == null) {
          val offlineContents = offlineRepo.loadContentsFallback(owner, repoName, branch, path)
          if (offlineContents != null) {
            contents = offlineContents
            currentPath = path
          } else {
            codeError = GitHubFormatters.errorMessageSpanish(e)
          }
        }
      } finally {
        isCodeLoading = false
      }
    }
  }

  fun openFilePath(path: String, highlightQuery: String = "", forceRefresh: Boolean = false) {
    viewingFileName = path
    viewingSearchHint = highlightQuery
    scope.launch {
      val cachedFile = if (!forceRefresh) {
        snapshotCache.loadFileContent(owner, repoName, selectedBranch, path)
      } else {
        null
      }
      SnapshotLoader.load(
        cached = cachedFile,
        fetch = {
          val response = apiService.getFileContent(owner, repoName, path, ref = selectedBranch)
          val decoded = GitHubFormatters.decodeBase64Content(response.content)
          CachedFileContent(
            sha = response.sha,
            content = decoded.ifBlank { BINARY_FILE_PLACEHOLDER }
          )
        },
        save = { file ->
          if (file.content != BINARY_FILE_PLACEHOLDER) {
            snapshotCache.saveFileContent(
              owner, repoName, selectedBranch, path, file.sha, file.content
            )
            cachedFilesRevision++
          }
        },
        errorMessage = { e ->
          if (!isOnline) fileNotDownloadedMessage else GitHubFormatters.errorMessageSpanish(e)
        }
      ).collect { event ->
        when (event) {
          SnapshotLoader.Event.Loading -> {
            viewingFileContent = null
            viewingFileSha = null
            isFileLoading = true
          }
          is SnapshotLoader.Event.Cached -> {
            viewingFileSha = event.value.sha
            viewingFileContent = event.value.content
            isFileLoading = false
          }
          is SnapshotLoader.Event.Fresh -> {
            viewingFileSha = event.value.sha
            viewingFileContent = event.value.content
            isFileLoading = false
          }
          is SnapshotLoader.Event.Failed -> {
            viewingFileContent = event.message
            isFileLoading = false
          }
        }
      }
    }
  }

  fun openFile(item: GitHubContentItem) = openFilePath(item.path)

  fun runCodeSearch() {
    val q = codeSearchQuery.trim()
    if (q.isEmpty()) return
    isCodeSearching = true
    codeSearchError = null
    hasRunCodeSearch = true
    scope.launch {
      try {
        codeSearchResults = apiService.searchCode("$q repo:$owner/$repoName").items
      } catch (e: Exception) {
        codeSearchError = if (!hasToken) {
          "GitHub exige un token personal (PAT) en Ajustes para buscar código dentro de un repositorio."
        } else {
          GitHubFormatters.errorMessageSpanish(e)
        }
      } finally {
        isCodeSearching = false
      }
    }
  }

  fun loadCommits(branch: String = selectedBranch, forceRefresh: Boolean = false) {
    commitsError = null
    scope.launch {
      val cached = if (!forceRefresh) snapshotCache.loadCommits(owner, repoName, branch) else null
      SnapshotLoader.load(
        cached = cached,
        fetch = { apiService.getCommits(owner, repoName, sha = branch) },
        save = { snapshotCache.saveCommits(owner, repoName, branch, it) }
      ).collect { event ->
        when (event) {
          SnapshotLoader.Event.Loading -> isCommitsLoading = true
          is SnapshotLoader.Event.Cached -> {
            commits = event.value
            isCommitsLoading = false
          }
          is SnapshotLoader.Event.Fresh -> {
            commits = event.value
            isCommitsLoading = false
          }
          is SnapshotLoader.Event.Failed -> {
            commitsError = event.message
            isCommitsLoading = false
          }
        }
      }
    }
  }

  fun loadIssues(state: String, forceRefresh: Boolean = false) {
    issuesError = null
    scope.launch {
      val cached = if (!forceRefresh) snapshotCache.loadIssues(owner, repoName, state) else null
      SnapshotLoader.load(
        cached = cached,
        fetch = { apiService.getIssues(owner, repoName, state = state, perPage = 50) },
        save = { snapshotCache.saveIssues(owner, repoName, state, it) }
      ).collect { event ->
        when (event) {
          SnapshotLoader.Event.Loading -> isIssuesLoading = true
          is SnapshotLoader.Event.Cached -> {
            issues = event.value
            issueState = state
            isIssuesLoading = false
          }
          is SnapshotLoader.Event.Fresh -> {
            issues = event.value
            issueState = state
            issuePage = 1
            hasMoreIssues = event.value.size >= 50
            isIssuesLoading = false
            if (repoLabels.isEmpty()) {
              try {
                repoLabels = apiService.getRepoLabels(owner, repoName)
              } catch (_: Exception) { }
            }
          }
          is SnapshotLoader.Event.Failed -> {
            issuesError = event.message
            isIssuesLoading = false
          }
        }
      }
    }
  }

  fun loadMoreIssues() {
    if (isLoadingMoreIssues || !hasMoreIssues) return
    isLoadingMoreIssues = true
    scope.launch {
      try {
        val nextPage = issuePage + 1
        val more = apiService.getIssues(owner, repoName, state = issueState, perPage = 50, page = nextPage)
        if (more.isEmpty()) {
          hasMoreIssues = false
        } else {
          val known = issues.mapTo(HashSet()) { it.id }
          issues = issues + more.filterNot { it.id in known }
          issuePage = nextPage
          hasMoreIssues = more.size >= 50
          snapshotCache.saveIssues(owner, repoName, issueState, issues)
        }
      } catch (e: Exception) {
        Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
      } finally {
        isLoadingMoreIssues = false
      }
    }
  }

  fun loadWorkflowRuns(forceRefresh: Boolean = false) {
    actionsError = null
    scope.launch {
      val cached = if (!forceRefresh) snapshotCache.loadWorkflowRuns(owner, repoName) else null
      SnapshotLoader.load(
        cached = cached,
        fetch = { apiService.getWorkflowRuns(owner, repoName).workflowRuns },
        save = { snapshotCache.saveWorkflowRuns(owner, repoName, it) }
      ).collect { event ->
        when (event) {
          SnapshotLoader.Event.Loading -> isActionsLoading = true
          is SnapshotLoader.Event.Cached -> {
            workflowRuns = event.value
            isActionsLoading = false
          }
          is SnapshotLoader.Event.Fresh -> {
            workflowRuns = event.value
            isActionsLoading = false
          }
          is SnapshotLoader.Event.Failed -> {
            actionsError = event.message
            isActionsLoading = false
          }
        }
      }
    }
  }

  fun loadReleases(forceRefresh: Boolean = false) {
    releasesError = null
    scope.launch {
      val cached = if (!forceRefresh) snapshotCache.loadReleases(owner, repoName) else null
      SnapshotLoader.load(
        cached = cached,
        fetch = { apiService.getReleases(owner, repoName) },
        save = { snapshotCache.saveReleases(owner, repoName, it) }
      ).collect { event ->
        when (event) {
          SnapshotLoader.Event.Loading -> isReleasesLoading = true
          is SnapshotLoader.Event.Cached -> {
            releases = event.value
            isReleasesLoading = false
          }
          is SnapshotLoader.Event.Fresh -> {
            releases = event.value
            isReleasesLoading = false
          }
          is SnapshotLoader.Event.Failed -> {
            releasesError = event.message
            isReleasesLoading = false
          }
        }
      }
    }
  }

  fun loadAiSummary() {
    val r = repo ?: return
    scope.launch {
      aiRepository.summarizeRepositoryStream(r.fullName, r.description, readmeText).collect {
        aiState = it
      }
    }
  }

  LaunchedEffect(owner, repoName, initialIssueNumber) {
    loadRepository()
    if (initialIssueNumber != null && initialIssueNumber > 0) {
      selectedTab = DetailTab.ISSUES
      try {
        selectedIssue = apiService.getSingleIssue(owner, repoName, initialIssueNumber)
      } catch (_: Exception) { }
    }
  }

  LaunchedEffect(selectedTab) {
    when (selectedTab) {
      DetailTab.CODE -> if (contents.isEmpty() && codeError == null) loadContents("")
      DetailTab.COMMITS -> if (commits.isEmpty() && commitsError == null) loadCommits()
      DetailTab.ISSUES -> if (issues.isEmpty() && issuesError == null) loadIssues(issueState)
      DetailTab.ACTIONS -> if (workflowRuns.isEmpty() && actionsError == null) loadWorkflowRuns()
      DetailTab.RELEASES -> if (releases.isEmpty() && releasesError == null) loadReleases()
      DetailTab.AI_SUMMARY -> if (aiState is AiUiState.Idle) loadAiSummary()
      DetailTab.DISCUSSIONS, DetailTab.README -> Unit
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = repoName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        },
        navigationIcon = {
          IconButton(onClick = onBackClick, modifier = Modifier.testTag("back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
          }
        },
        actions = {
          repo?.let { currentRepo ->
            IconButton(
              onClick = { toggleGitHubStar() },
              modifier = Modifier.testTag("github_star_btn")
            ) {
              Icon(
                imageVector = if (isStarred) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = if (isStarred) "Quitar estrella en GitHub" else "Dar estrella en GitHub",
                tint = if (isStarred) GithubStarYellow else MaterialTheme.colorScheme.onSurface
              )
            }
            IconButton(
              onClick = { onToggleBookmark(currentRepo) },
              modifier = Modifier.testTag("detail_bookmark_btn")
            ) {
              Icon(
                imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                contentDescription = stringResource(
                  if (isBookmarked) R.string.bookmark_remove else R.string.bookmark_add
                ),
                tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
              )
            }
            IconButton(
              onClick = {
                val share = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_SUBJECT, currentRepo.fullName)
                  putExtra(Intent.EXTRA_TEXT, "${currentRepo.fullName}\n${currentRepo.htmlUrl}")
                }
                context.startActivity(Intent.createChooser(share, currentRepo.fullName))
              }
            ) {
              Icon(Icons.Default.Share, contentDescription = stringResource(R.string.share))
            }
            IconButton(
              onClick = { showInsightsSheet = true },
              modifier = Modifier.testTag("repo_insights_btn")
            ) {
              Icon(Icons.Default.BarChart, contentDescription = stringResource(R.string.repo_insights))
            }
            if (hasToken) {
              IconButton(
                onClick = { showRepoSettingsDialog = true },
                modifier = Modifier.testTag("repo_settings_btn")
              ) {
                Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.repo_settings))
              }
            }
            IconButton(
              onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentRepo.htmlUrl)))
              }
            ) {
              Icon(Icons.Default.OpenInBrowser, contentDescription = stringResource(R.string.open_in_browser))
            }
          }
        }
      )
    },
    floatingActionButton = {
      if (repo != null && selectedTab == DetailTab.ISSUES && hasToken) {
        ExtendedFloatingActionButton(
          onClick = { showCreateIssueDialog = true },
          icon = { Icon(Icons.Default.Add, contentDescription = null) },
          text = { Text(stringResource(R.string.new_issue)) },
          modifier = Modifier.testTag("create_issue_fab")
        )
      }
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
          onRetry = { loadRepository(forceRefresh = true) },
          modifier = Modifier.align(Alignment.Center)
        )
        repo != null -> {
          val currentRepo = repo!!
          Column(modifier = Modifier.fillMaxSize()) {
            // Compact Hero Header
            Card(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                      .weight(1f)
                      .clip(MaterialTheme.shapes.small)
                      .clickable { onOwnerClick(currentRepo.owner.login) }
                      .padding(vertical = 2.dp)
                  ) {
                    if (!currentRepo.owner.avatarUrl.isNullOrEmpty()) {
                      AsyncImage(
                        model = currentRepo.owner.avatarUrl,
                        contentDescription = currentRepo.owner.login,
                        modifier = Modifier
                          .size(26.dp)
                          .clip(CircleShape)
                      )
                      Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                      text = "${currentRepo.owner.login} / ${currentRepo.name}",
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.primary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }

                  Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                      .clip(CircleShape)
                      .clickable(enabled = branches.isNotEmpty()) { showBranchPicker = true }
                      .testTag("branch_picker_chip")
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Icon(
                        Icons.Default.AccountTree,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                      )
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(
                        text = selectedBranch,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                      )
                    }
                  }
                }

                if (!currentRepo.description.isNullOrEmpty()) {
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text = currentRepo.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                  )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(14.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  StatPill(
                    icon = Icons.Filled.Star,
                    label = GitHubFormatters.formatCount(currentRepo.stargazersCount),
                    tint = GithubStarYellow,
                    testTag = "repo_stargazers_pill",
                    onClick = { showStargazersSheet = true }
                  )
                  StatPill(
                    icon = Icons.Outlined.ForkRight,
                    label = GitHubFormatters.formatCount(currentRepo.forksCount),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    testTag = "repo_forks_pill",
                    onClick = { showForksSheet = true }
                  )
                  currentRepo.openIssuesCount?.let {
                    StatPill(Icons.Default.ErrorOutline, GitHubFormatters.formatCount(it), GithubGreenLight)
                  }
                  currentRepo.watchersCount?.let {
                    StatPill(Icons.Outlined.Visibility, GitHubFormatters.formatCount(it), MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  currentRepo.license?.spdxId?.takeIf { it != "NOASSERTION" }?.let {
                    StatPill(Icons.Outlined.Gavel, it, MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }

                if (hasToken) {
                  Spacer(modifier = Modifier.height(8.dp))
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    OutlinedButton(
                      onClick = { toggleWatch() },
                      enabled = !isTogglingWatch,
                      modifier = Modifier
                        .weight(1f)
                        .testTag("repo_watch_btn")
                    ) {
                      Icon(
                        imageVector = if (isWatching) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                      )
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(
                        text = stringResource(if (isWatching) R.string.watching_repo else R.string.watch_repo),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                      )
                    }
                    OutlinedButton(
                      onClick = { showForkDialog = true },
                      enabled = !isForking,
                      modifier = Modifier
                        .weight(1f)
                        .testTag("repo_fork_btn")
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.ForkRight,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                      )
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(
                        text = stringResource(R.string.fork_repo),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                      )
                    }
                  }
                }
              }
            }

            // Scrollable 6 Tabs
            PrimaryScrollableTabRow(
              selectedTabIndex = selectedTab.ordinal,
              edgePadding = 12.dp
            ) {
              DetailTab.entries.forEach { tab ->
                Tab(
                  selected = selectedTab == tab,
                  onClick = { selectedTab = tab },
                  text = { Text(stringResource(tab.labelRes)) },
                  modifier = Modifier.testTag("detail_tab_${tab.name.lowercase()}")
                )
              }
            }

            // Tab Content
            when (selectedTab) {
              DetailTab.README -> {
                Column(
                  modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  if (isReadmeOfflineCopy) {
                    Surface(
                      shape = MaterialTheme.shapes.small,
                      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                      modifier = Modifier.fillMaxWidth()
                    ) {
                      Text(
                        text = "Mostrando copia guardada sin conexión.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                      )
                    }
                  }
                  Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                  ) {
                    MarkdownView(
                      content = readmeText ?: "Sin README.",
                      modifier = Modifier.padding(16.dp),
                      repoOwner = owner,
                      repoName = repoName,
                      branch = selectedBranch.ifBlank { "HEAD" }
                    )
                  }
                }
              }

              DetailTab.CODE -> {
                Column(modifier = Modifier.fillMaxSize()) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text(
                      text = if (showCodeSearch) "Búsqueda de código" else "/$currentPath",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f)
                    )
                    if (!showCodeSearch && currentPath.isNotEmpty()) {
                      TextButton(
                        onClick = {
                          val parent = currentPath.substringBeforeLast("/", "")
                          loadContents(parent)
                        }
                      ) { Text("Subir") }
                    }
                    if (!showCodeSearch && hasToken) {
                      IconButton(
                        onClick = { showCreateFileDialog = true },
                        modifier = Modifier.testTag("repo_create_file_btn")
                      ) {
                        Icon(
                          imageVector = Icons.Default.Add,
                          contentDescription = stringResource(R.string.new_file),
                          tint = MaterialTheme.colorScheme.primary
                        )
                      }
                    }
                    if (!showCodeSearch) {
                      IconButton(
                        enabled = !isDownloadingZip,
                        onClick = {
                          if (isDownloadingZip) return@IconButton
                          isDownloadingZip = true
                          scope.launch {
                            try {
                              val resp = apiService.downloadRepoZipball(owner, repoName, selectedBranch)
                              val body = resp.body()
                              if (resp.isSuccessful && body != null) {
                                val savedPath = DownloadsHelper.saveToDownloads(
                                  context = context,
                                  rawFileName = "${repoName}-${selectedBranch}.zip",
                                  mimeType = "application/zip",
                                  body = body
                                )
                                Toast.makeText(context, "ZIP guardado en $savedPath", Toast.LENGTH_LONG).show()
                              } else {
                                Toast.makeText(context, "Error al descargar ZIP (${resp.code()})", Toast.LENGTH_SHORT).show()
                              }
                            } catch (e: Exception) {
                              Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                            } finally {
                              isDownloadingZip = false
                            }
                          }
                        },
                        modifier = Modifier.testTag("repo_download_zip_btn")
                      ) {
                        if (isDownloadingZip) {
                          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                          Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = stringResource(R.string.download_zip),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                          )
                        }
                      }
                    }
                    IconButton(
                      onClick = {
                        showCodeSearch = !showCodeSearch
                        if (!showCodeSearch) {
                          codeSearchError = null
                          hasRunCodeSearch = false
                        }
                      },
                      modifier = Modifier.testTag("repo_code_search_toggle_btn")
                    ) {
                      Icon(
                        imageVector = if (showCodeSearch) Icons.Default.Close else Icons.Default.Search,
                        contentDescription = "Buscar código",
                        tint = if (showCodeSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    }
                  }

                  if (showCodeSearch) {
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                      OutlinedTextField(
                        value = codeSearchQuery,
                        onValueChange = { codeSearchQuery = it },
                        placeholder = { Text(stringResource(R.string.search_code_hint), style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        modifier = Modifier
                          .weight(1f)
                          .testTag("repo_code_search_input")
                      )
                      TextButton(
                        onClick = { runCodeSearch() },
                        enabled = codeSearchQuery.isNotBlank() && !isCodeSearching,
                        modifier = Modifier.testTag("repo_code_search_submit_btn")
                      ) {
                        Text("Buscar")
                      }
                    }
                  }
                  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                  if (showCodeSearch) {
                    when {
                      isCodeSearching -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                      }
                      codeSearchError != null -> ErrorStateView(message = codeSearchError.orEmpty(), onRetry = { runCodeSearch() })
                      !hasRunCodeSearch -> EmptyStateView(
                        icon = Icons.Default.Search,
                        title = "Busca en el código",
                        subtitle = if (hasToken) "Escribe una función, clase o texto para localizar archivos." else "Nota: GitHub requiere un PAT en Ajustes para buscar código."
                      )
                      codeSearchResults.isEmpty() -> EmptyStateView(
                        icon = Icons.Outlined.Code,
                        title = "Sin coincidencias",
                        subtitle = "No se encontraron archivos para \"$codeSearchQuery\"."
                      )
                      else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(codeSearchResults, key = { it.path }) { match ->
                          Row(
                            modifier = Modifier
                              .fillMaxWidth()
                              .clickable { openFilePath(match.path, highlightQuery = codeSearchQuery.trim()) }
                              .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                          ) {
                            Icon(
                              imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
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
                                color = MaterialTheme.colorScheme.onSurface
                              )
                              Text(
                                text = match.path,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                              )
                            }
                          }
                          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                      }
                    }
                  } else {
                    when {
                      isCodeLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                      }
                      codeError != null -> ErrorStateView(message = codeError.orEmpty(), onRetry = { loadContents(currentPath, forceRefresh = true) })
                      contents.isEmpty() -> EmptyStateView(
                        icon = Icons.Outlined.Code,
                        title = "Carpeta vacía",
                        subtitle = "No hay archivos en esta ruta."
                      )
                      else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(contents, key = { it.path }) { item ->
                          val isDir = item.type == "dir"
                          Row(
                            modifier = Modifier
                              .fillMaxWidth()
                              .clickable { if (isDir) loadContents(item.path) else openFile(item) }
                              .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                          ) {
                            Icon(
                              imageVector = if (isDir) Icons.Default.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                              contentDescription = null,
                              tint = if (isDir) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                              modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                              text = item.name,
                              style = MaterialTheme.typography.bodyMedium,
                              color = MaterialTheme.colorScheme.onSurface,
                              modifier = Modifier.weight(1f),
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis
                            )
                            if (!isDir && item.size > 0L) {
                              Text(
                                text = GitHubFormatters.formatBytes(item.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                              )
                            }
                            if (!isDir && !isOnline) {
                              val downloaded = remember(item.path, cachedFilesRevision) {
                                snapshotCache.hasFileContent(owner, repoName, selectedBranch, item.path)
                              }
                              if (!downloaded) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                  imageVector = Icons.Outlined.CloudOff,
                                  contentDescription = stringResource(R.string.file_not_downloaded_short),
                                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                  modifier = Modifier.size(16.dp)
                                )
                              }
                            }
                          }
                          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                      }
                    }
                  }
                }
              }

              DetailTab.COMMITS -> CommitsTabContent(
                branch = selectedBranch,
                commits = commits,
                isLoading = isCommitsLoading,
                error = commitsError,
                canCompareBranches = branches.size >= 2,
                onCompareBranches = { showCompareBranchesSheet = true },
                onCommitClick = { sha -> selectedCommitSha = sha },
                onRetry = { loadCommits(forceRefresh = true) }
              )

              DetailTab.ISSUES -> {
                val filteredIssues = remember(issues, issueTypeFilter, issueQuery, selectedLabelFilter) {
                  val q = issueQuery.trim().lowercase()
                  issues.filter { item ->
                    val matchesType = when (issueTypeFilter) {
                      IssueTypeFilter.ALL -> true
                      IssueTypeFilter.ISSUES -> !item.isPullRequest
                      IssueTypeFilter.PRS -> item.isPullRequest
                    }
                    val matchesLabel = selectedLabelFilter == null || item.labels.any { it.name == selectedLabelFilter }
                    val matchesQuery = q.isEmpty() ||
                      item.title.lowercase().contains(q) ||
                      item.number.toString().contains(q.removePrefix("#")) ||
                      (item.user?.login?.lowercase()?.contains(q) == true) ||
                      item.labels.any { it.name.lowercase().contains(q) }
                    matchesType && matchesLabel && matchesQuery
                  }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                  OutlinedTextField(
                    value = issueQuery,
                    onValueChange = { issueQuery = it },
                    placeholder = { Text(stringResource(R.string.filter_issues_hint), style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                      if (issueQuery.isNotEmpty()) {
                        IconButton(onClick = { issueQuery = "" }) {
                          Icon(Icons.Default.Close, contentDescription = "Limpiar filtro", modifier = Modifier.size(18.dp))
                        }
                      }
                    },
                    singleLine = true,
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 16.dp, vertical = 6.dp)
                      .testTag("issues_filter_input")
                  )

                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .horizontalScroll(rememberScrollState())
                      .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    FilterChip(
                      selected = issueState == "open",
                      onClick = { if (issueState != "open") loadIssues("open") },
                      label = { Text(stringResource(R.string.issues_open)) }
                    )
                    FilterChip(
                      selected = issueState == "closed",
                      onClick = { if (issueState != "closed") loadIssues("closed") },
                      label = { Text(stringResource(R.string.issues_closed)) }
                    )
                    FilterChip(
                      selected = issueTypeFilter == IssueTypeFilter.ALL,
                      onClick = { issueTypeFilter = IssueTypeFilter.ALL },
                      label = { Text(stringResource(R.string.filter_all)) }
                    )
                    FilterChip(
                      selected = issueTypeFilter == IssueTypeFilter.ISSUES,
                      onClick = { issueTypeFilter = IssueTypeFilter.ISSUES },
                      label = { Text(stringResource(R.string.filter_only_issues)) }
                    )
                    FilterChip(
                      selected = issueTypeFilter == IssueTypeFilter.PRS,
                      onClick = { issueTypeFilter = IssueTypeFilter.PRS },
                      label = { Text(stringResource(R.string.filter_only_prs)) }
                    )
                    repoLabels.take(12).forEach { label ->
                      val isSelected = selectedLabelFilter == label.name
                      FilterChip(
                        selected = isSelected,
                        onClick = { selectedLabelFilter = if (isSelected) null else label.name },
                        label = { Text(label.name) }
                      )
                    }
                  }

                  if (hasToken && branches.size >= 2) {
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                      horizontalArrangement = Arrangement.End
                    ) {
                      OutlinedButton(
                        onClick = { showCreatePrDialog = true },
                        modifier = Modifier.testTag("open_create_pr_btn")
                      ) {
                        Icon(Icons.Default.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.new_pr), style = MaterialTheme.typography.labelSmall)
                      }
                    }
                  }

                  when {
                    isIssuesLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                      CircularProgressIndicator()
                    }
                    issuesError != null -> ErrorStateView(message = issuesError.orEmpty(), onRetry = { loadIssues(issueState, forceRefresh = true) })
                    filteredIssues.isEmpty() -> EmptyStateView(
                      icon = Icons.Outlined.Description,
                      title = "Sin resultados",
                      subtitle = if (issues.isEmpty()) "No hay elementos ${if (issueState == "open") "abiertos" else "cerrados"}." else "Prueba limpiando el filtro de búsqueda o etiqueta."
                    )
                    else -> LazyColumn(
                      modifier = Modifier.fillMaxSize(),
                      verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                      items(filteredIssues, key = { it.id }) { issue ->
                        IssueRowCard(issue = issue, onClick = { selectedIssue = issue })
                      }
                      if (hasMoreIssues) {
                        item {
                          Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            OutlinedButton(
                              onClick = { loadMoreIssues() },
                              enabled = !isLoadingMoreIssues,
                              modifier = Modifier.testTag("load_more_issues_btn")
                            ) {
                              if (isLoadingMoreIssues) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                              } else {
                                Text("Cargar más")
                              }
                            }
                          }
                        }
                      }
                      item { Spacer(modifier = Modifier.height(72.dp)) }
                    }
                  }
                }
              }

              DetailTab.DISCUSSIONS -> RepoDiscussionsTabContent(
                owner = owner,
                repoName = repoName,
                hasToken = hasToken,
                apiService = apiService
              )

              DetailTab.ACTIONS -> ActionsTabContent(
                owner = owner,
                repoName = repoName,
                runs = workflowRuns,
                isLoading = isActionsLoading,
                error = actionsError,
                hasToken = hasToken,
                apiService = apiService,
                aiRepository = aiRepository,
                branches = branches,
                defaultBranch = selectedBranch,
                onRetry = { loadWorkflowRuns(forceRefresh = true) }
              )

              DetailTab.RELEASES -> ReleasesTabContent(
                releases = releases,
                isLoading = isReleasesLoading,
                error = releasesError,
                repoFullName = "$owner/$repoName",
                apiService = apiService,
                aiRepository = aiRepository,
                canCreateRelease = hasToken,
                onCreateReleaseClick = { showCreateReleaseDialog = true },
                onEditRelease = if (hasToken) { { editingRelease = it } } else null,
                onDeleteRelease = if (hasToken) { { deletingRelease = it } } else null,
                onRetry = { loadReleases(forceRefresh = true) }
              )

              DetailTab.AI_SUMMARY -> {
                Column(
                  modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                  when (val state = aiState) {
                    AiUiState.Idle, AiUiState.Loading -> {
                      Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                      ) {
                        Row(
                          modifier = Modifier.padding(24.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.Center
                        ) {
                          CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                          Spacer(modifier = Modifier.width(12.dp))
                          Text(
                            text = "Analizando repositorio con Gemini…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                          )
                        }
                      }
                    }
                    is AiUiState.Streaming -> Card(
                      modifier = Modifier.fillMaxWidth(),
                      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                      MarkdownView(content = state.text, modifier = Modifier.padding(16.dp))
                    }
                    is AiUiState.Success -> Card(
                      modifier = Modifier.fillMaxWidth(),
                      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                      MarkdownView(content = state.text, modifier = Modifier.padding(16.dp))
                    }
                    is AiUiState.Error -> ErrorStateView(message = state.message, onRetry = { loadAiSummary() })
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  // Sheets & Dialogs
  viewingFileName?.let { file ->
    val siblingFiles = remember(contents, showCodeSearch) {
      if (showCodeSearch) emptyList() else contents.filter { it.type != "dir" }
    }
    CodeViewerSheet(
      fileName = file,
      content = viewingFileContent,
      isLoading = isFileLoading,
      siblingFiles = siblingFiles,
      initialSearchQuery = viewingSearchHint,
      aiRepository = aiRepository,
      canEdit = hasToken,
      fileSha = viewingFileSha,
      owner = owner,
      repoName = repoName,
      branch = selectedBranch,
      apiService = apiService,
      codeFontSizeSp = codeFontScale.spSize,
      wordWrap = codeWordWrap,
      onFileCommitted = { newContent, newSha ->
        viewingFileContent = newContent
        viewingFileSha = newSha
        scope.launch {
          snapshotCache.saveFileContent(owner, repoName, selectedBranch, file, newSha, newContent)
          cachedFilesRevision++
        }
        if (file.substringAfterLast('/').equals("README.md", ignoreCase = true)) {
          readmeText = newContent
          isReadmeOfflineCopy = false
          readmeCache.save(owner, repoName, newContent)
        }
      },
      onFileDeleted = {
        viewingFileName = null
        viewingFileSha = null
        viewingSearchHint = ""
        loadContents(currentPath, forceRefresh = true)
      },
      onSelectSibling = { sibling -> openFile(sibling) },
      onDismiss = {
        viewingFileName = null
        viewingFileSha = null
        viewingSearchHint = ""
      }
    )
  }

  if (showBranchPicker && branches.isNotEmpty()) {
    BranchPickerSheet(
      branches = branches,
      selectedBranch = selectedBranch,
      canCreateBranch = hasToken,
      owner = owner,
      repoName = repoName,
      defaultBranch = repo?.defaultBranch ?: "main",
      apiService = apiService,
      onBranchDeleted = { deleted ->
        branches = branches.filterNot { it.name == deleted }
        if (selectedBranch == deleted) {
          val fallback = repo?.defaultBranch ?: branches.firstOrNull()?.name ?: "main"
          selectedBranch = fallback
          currentPath = ""
          loadContents("", branch = fallback, forceRefresh = true)
          loadCommits(branch = fallback, forceRefresh = true)
        }
      },
      onCreateBranchClick = { showCreateBranchDialog = true },
      onSelect = { branch ->
        if (branch != selectedBranch) {
          selectedBranch = branch
          currentPath = ""
          loadContents("", branch = branch)
          loadCommits(branch = branch)
        }
      },
      onDismiss = { showBranchPicker = false }
    )
  }

  selectedIssue?.let { issue ->
    val handleStateChanged: (String) -> Unit = { newState ->
      issues = issues.mapNotNull {
        if (it.id == issue.id) {
          if (newState != issueState) null else it.copy(state = newState)
        } else it
      }
    }
    val handleCommentPosted: () -> Unit = {
      issues = issues.map {
        if (it.id == issue.id) it.copy(comments = it.comments + 1) else it
      }
    }
    val handleLabelsUpdated: (List<GitHubLabel>) -> Unit = { updatedLabels ->
      issues = issues.map {
        if (it.id == issue.id) it.copy(labels = updatedLabels) else it
      }
      selectedIssue = issue.copy(labels = updatedLabels)
    }
    val handleMetaUpdated: (GitHubIssue) -> Unit = { updated ->
      issues = issues.map { if (it.id == updated.id) updated else it }
      selectedIssue = updated
    }
    if (issue.isPullRequest) {
      PullRequestDetailSheet(
        owner = owner,
        repoName = repoName,
        issue = issue,
        apiService = apiService,
        aiRepository = aiRepository,
        hasToken = hasToken,
        onCommentPosted = handleCommentPosted,
        onStateChanged = handleStateChanged,
        onLabelsUpdated = handleLabelsUpdated,
        onMetaUpdated = handleMetaUpdated,
        onDismiss = { selectedIssue = null }
      )
    } else {
      IssueDetailSheet(
        owner = owner,
        repoName = repoName,
        issue = issue,
        apiService = apiService,
        hasToken = hasToken,
        onCommentPosted = handleCommentPosted,
        onStateChanged = handleStateChanged,
        onLabelsUpdated = handleLabelsUpdated,
        onMetaUpdated = handleMetaUpdated,
        onDismiss = { selectedIssue = null }
      )
    }
  }

  if (showCreateIssueDialog) {
    CreateIssueDialog(
      owner = owner,
      repoName = repoName,
      apiService = apiService,
      aiRepository = aiRepository,
      onCreated = { created ->
        if (issueState == "open") {
          issues = listOf(created) + issues
          val updatedIssues = issues
          scope.launch {
            snapshotCache.saveList("issues:${owner.lowercase()}/${repoName.lowercase()}:$issueState", updatedIssues, GitHubIssue::class.java)
          }
        }
        Toast.makeText(context, "Issue #${created.number} creado", Toast.LENGTH_SHORT).show()
      },
      onDismiss = { showCreateIssueDialog = false }
    )
  }

  if (showCreatePrDialog) {
    CreatePullRequestDialog(
      owner = owner,
      repoName = repoName,
      branches = branches,
      defaultBase = selectedBranch,
      apiService = apiService,
      aiRepository = aiRepository,
      onCreated = { created ->
        Toast.makeText(context, "PR #${created.number} creado", Toast.LENGTH_SHORT).show()
        loadIssues("open", forceRefresh = true)
      },
      onDismiss = { showCreatePrDialog = false }
    )
  }

  if (showForkDialog) {
    AlertDialog(
      onDismissRequest = { if (!isForking) showForkDialog = false },
      title = { Text("Hacer fork") },
      text = { Text("¿Crear una copia (fork) de $owner/$repoName en tu cuenta de GitHub?") },
      confirmButton = {
        Button(
          onClick = { performFork() },
          enabled = !isForking,
          modifier = Modifier.testTag("confirm_fork_btn")
        ) {
          Text(if (isForking) "Creando…" else "Hacer fork")
        }
      },
      dismissButton = {
        TextButton(onClick = { showForkDialog = false }, enabled = !isForking) {
          Text("Cancelar")
        }
      }
    )
  }

  selectedCommitSha?.let { sha ->
    CommitDiffSheet(
      owner = owner,
      repoName = repoName,
      sha = sha,
      apiService = apiService,
      aiRepository = aiRepository,
      onDismiss = { selectedCommitSha = null }
    )
  }

  if (showCompareBranchesSheet && branches.size >= 2) {
    CompareBranchesSheet(
      owner = owner,
      repoName = repoName,
      branches = branches,
      defaultBase = selectedBranch,
      apiService = apiService,
      onOpenCommit = { sha ->
        showCompareBranchesSheet = false
        selectedCommitSha = sha
      },
      onDismiss = { showCompareBranchesSheet = false }
    )
  }

  if (showCreateBranchDialog) {
    CreateBranchDialog(
      owner = owner,
      repoName = repoName,
      branches = branches,
      defaultSource = selectedBranch,
      apiService = apiService,
      onCreated = { newBranch ->
        Toast.makeText(context, "Rama \"$newBranch\" creada", Toast.LENGTH_SHORT).show()
        selectedBranch = newBranch
        scope.launch {
          try {
            branches = apiService.getBranches(owner, repoName)
          } catch (_: Exception) { }
        }
        loadContents("", branch = newBranch, forceRefresh = true)
        loadCommits(branch = newBranch, forceRefresh = true)
      },
      onDismiss = { showCreateBranchDialog = false }
    )
  }

  if (showCreateFileDialog) {
    CreateFileDialog(
      owner = owner,
      repoName = repoName,
      branch = selectedBranch,
      initialFolder = currentPath,
      apiService = apiService,
      onCreated = { createdPath ->
        Toast.makeText(context, "Archivo \"$createdPath\" creado", Toast.LENGTH_SHORT).show()
        loadContents(currentPath, forceRefresh = true)
      },
      onDismiss = { showCreateFileDialog = false }
    )
  }

  if (showCreateReleaseDialog) {
    CreateReleaseDialog(
      owner = owner,
      repoName = repoName,
      apiService = apiService,
      aiRepository = aiRepository,
      onCreated = { created ->
        releases = listOf(created) + releases
        scope.launch {
          snapshotCache.saveList("releases:${owner.lowercase()}/${repoName.lowercase()}", releases, GitHubRelease::class.java)
        }
        Toast.makeText(context, "Release ${created.tagName} publicada", Toast.LENGTH_SHORT).show()
      },
      onDismiss = { showCreateReleaseDialog = false }
    )
  }

  editingRelease?.let { releaseToEdit ->
    EditReleaseDialog(
      owner = owner,
      repoName = repoName,
      release = releaseToEdit,
      apiService = apiService,
      onUpdated = { updated ->
        releases = releases.map { if (it.id == updated.id) updated else it }
        scope.launch {
          snapshotCache.saveList("releases:${owner.lowercase()}/${repoName.lowercase()}", releases, GitHubRelease::class.java)
        }
        Toast.makeText(context, "Release ${updated.tagName} actualizada", Toast.LENGTH_SHORT).show()
      },
      onDismiss = { editingRelease = null }
    )
  }

  deletingRelease?.let { releaseToDelete ->
    AlertDialog(
      onDismissRequest = { if (!isDeletingRelease) deletingRelease = null },
      title = { Text(stringResource(R.string.delete_release)) },
      text = { Text("¿Eliminar permanentemente la release \"${releaseToDelete.name?.ifBlank { null } ?: releaseToDelete.tagName}\"?") },
      confirmButton = {
        Button(
          enabled = !isDeletingRelease,
          onClick = {
            isDeletingRelease = true
            scope.launch {
              try {
                val resp = apiService.deleteRelease(owner, repoName, releaseToDelete.id)
                if (resp.isSuccessful) {
                  releases = releases.filterNot { it.id == releaseToDelete.id }
                  snapshotCache.saveList("releases:${owner.lowercase()}/${repoName.lowercase()}", releases, GitHubRelease::class.java)
                  Toast.makeText(context, "Release eliminada", Toast.LENGTH_SHORT).show()
                  deletingRelease = null
                } else {
                  Toast.makeText(context, "No se pudo eliminar (${resp.code()})", Toast.LENGTH_SHORT).show()
                }
              } catch (e: Exception) {
                Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
              } finally {
                isDeletingRelease = false
              }
            }
          },
          modifier = Modifier.testTag("confirm_delete_release_btn")
        ) {
          Text(if (isDeletingRelease) "Eliminando…" else "Eliminar")
        }
      },
      dismissButton = {
        TextButton(onClick = { deletingRelease = null }, enabled = !isDeletingRelease) {
          Text("Cancelar")
        }
      }
    )
  }

  if (showInsightsSheet) {
    RepoInsightsSheet(
      owner = owner,
      repoName = repoName,
      hasToken = hasToken,
      apiService = apiService,
      onUserClick = { login ->
        showInsightsSheet = false
        onOwnerClick(login)
      },
      onDismiss = { showInsightsSheet = false }
    )
  }

  val currentRepoForSettings = repo
  if (showRepoSettingsDialog && currentRepoForSettings != null) {
    RepoSettingsDialog(
      repo = currentRepoForSettings,
      apiService = apiService,
      onOpenLabels = { showManageLabelsDialog = true },
      onOpenMilestones = { showManageMilestonesDialog = true },
      onOpenCollaborators = { showCollaboratorsDialog = true },
      onUpdated = { updated ->
        repo = updated
        scope.launch {
          snapshotCache.saveRepoSnapshot(
            owner = owner,
            repo = repoName,
            snapshot = CachedRepoSnapshot(repo = updated, branches = branches, readme = readmeText)
          )
        }
        Toast.makeText(context, "Ajustes del repositorio guardados", Toast.LENGTH_SHORT).show()
      },
      onDismiss = { showRepoSettingsDialog = false }
    )
  }

  if (showManageLabelsDialog) {
    ManageLabelsDialog(
      owner = owner,
      repoName = repoName,
      apiService = apiService,
      onLabelsChanged = { updated -> repoLabels = updated },
      onDismiss = { showManageLabelsDialog = false }
    )
  }

  if (showManageMilestonesDialog) {
    ManageMilestonesDialog(
      owner = owner,
      repoName = repoName,
      apiService = apiService,
      onDismiss = { showManageMilestonesDialog = false }
    )
  }

  if (showCollaboratorsDialog) {
    CollaboratorsDialog(
      owner = owner,
      repoName = repoName,
      apiService = apiService,
      onUserClick = onOwnerClick,
      onDismiss = { showCollaboratorsDialog = false }
    )
  }

  if (showStargazersSheet) {
    StargazersSheet(
      owner = owner,
      repoName = repoName,
      apiService = apiService,
      onUserClick = onOwnerClick,
      onDismiss = { showStargazersSheet = false }
    )
  }

  if (showForksSheet) {
    ForksSheet(
      owner = owner,
      repoName = repoName,
      apiService = apiService,
      onRepoClick = onRepoClick,
      onDismiss = { showForksSheet = false }
    )
  }
}

@Composable
private fun StatPill(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  tint: Color,
  testTag: String? = null,
  onClick: (() -> Unit)? = null
) {
  val baseModifier = if (onClick != null) {
    Modifier
      .minimumInteractiveComponentSize()
      .clip(MaterialTheme.shapes.small)
      .clickable(onClick = onClick)
      .padding(horizontal = 4.dp, vertical = 2.dp)
  } else {
    Modifier
  }
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = if (testTag != null) baseModifier.testTag(testTag) else baseModifier
  ) {
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
      fontWeight = if (onClick != null) FontWeight.SemiBold else FontWeight.Normal
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IssueRowCard(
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
      .padding(horizontal = 16.dp)
      .clip(MaterialTheme.shapes.medium)
      .clickable(onClick = onClick),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(verticalAlignment = Alignment.Top) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = iconTint,
          modifier = Modifier
            .padding(top = 2.dp)
            .size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = issue.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
          )
          Spacer(modifier = Modifier.height(4.dp))
          val rel = GitHubFormatters.formatRelativeTime(issue.updatedAt ?: issue.createdAt)
          val author = issue.user?.login?.let { " por @$it" }.orEmpty()
          val typeLabel = if (issue.isPullRequest) "PR" else "Issue"
          Text(
            text = "$typeLabel #${issue.number}$author${if (rel.isNotEmpty()) " · $rel" else ""}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        if (issue.comments > 0) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 8.dp)
          ) {
            Icon(
              Icons.Outlined.ChatBubbleOutline,
              contentDescription = null,
              modifier = Modifier.size(14.dp),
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

      if (issue.labels.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          issue.labels.take(4).forEach { label ->
            val badgeColor = GitHubFormatters.parseHexColor(
              label.color,
              MaterialTheme.colorScheme.primary
            )
            Surface(
              shape = CircleShape,
              color = badgeColor.copy(alpha = 0.2f),
              border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f))
            ) {
              Text(
                text = label.name,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
              )
            }
          }
        }
      }
    }
  }
}

private const val BINARY_FILE_PLACEHOLDER = "Archivo binario o no legible como texto."
