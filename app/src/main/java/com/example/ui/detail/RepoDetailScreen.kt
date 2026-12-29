package com.example.ui.detail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ForkRight
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ai.AiRepository
import com.example.data.ai.AiUiState
import com.example.data.model.GitHubContentItem
import com.example.data.model.GitHubIssue
import com.example.data.model.GitHubRepo
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.MarkdownView
import com.example.ui.theme.GithubGreenLight
import com.example.ui.theme.GithubPurple
import com.example.ui.theme.GithubRed
import com.example.ui.theme.GithubStarYellow
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

enum class DetailTab(val labelRes: Int) {
  README(R.string.tab_readme),
  CODE(R.string.tab_code),
  ISSUES(R.string.tab_issues),
  AI_SUMMARY(R.string.tab_ai_summary)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RepoDetailScreen(
  owner: String,
  repoName: String,
  apiService: GitHubApiService,
  aiRepository: AiRepository,
  isBookmarked: Boolean,
  onToggleBookmark: (GitHubRepo) -> Unit,
  onOwnerClick: (String) -> Unit,
  onBackClick: () -> Unit
) {
  var repo by remember { mutableStateOf<GitHubRepo?>(null) }
  var readmeText by remember { mutableStateOf<String?>(null) }
  var aiState by remember { mutableStateOf<AiUiState>(AiUiState.Idle) }
  var selectedTab by remember { mutableStateOf(DetailTab.README) }
  var isLoading by remember { mutableStateOf(true) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  // Code Explorer State
  var currentPath by remember { mutableStateOf("") }
  var contents by remember { mutableStateOf<List<GitHubContentItem>>(emptyList()) }
  var isCodeLoading by remember { mutableStateOf(false) }
  var codeError by remember { mutableStateOf<String?>(null) }
  var viewingFileName by remember { mutableStateOf<String?>(null) }
  var viewingFileContent by remember { mutableStateOf<String?>(null) }
  var isFileLoading by remember { mutableStateOf(false) }

  // Issues State
  var issueState by remember { mutableStateOf("open") }
  var issues by remember { mutableStateOf<List<GitHubIssue>>(emptyList()) }
  var isIssuesLoading by remember { mutableStateOf(false) }
  var issuesError by remember { mutableStateOf<String?>(null) }

  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  fun loadRepository() {
    isLoading = true
    errorMessage = null
    scope.launch {
      try {
        repo = apiService.getRepository(owner, repoName)
        try {
          val readme = apiService.getReadme(owner, repoName)
          val decoded = GitHubFormatters.decodeBase64Content(readme.content)
          readmeText = decoded.ifBlank { "El archivo README está vacío." }
        } catch (_: Exception) {
          readmeText = "Este repositorio no tiene README disponible."
        }
      } catch (e: Exception) {
        errorMessage = GitHubFormatters.errorMessageSpanish(e)
      } finally {
        isLoading = false
      }
    }
  }

  fun loadContents(path: String) {
    isCodeLoading = true
    codeError = null
    scope.launch {
      try {
        val raw = if (path.isBlank()) {
          apiService.getRootContents(owner, repoName)
        } else {
          apiService.getContents(owner, repoName, path)
        }
        contents = raw.sortedWith(compareBy({ it.type != "dir" }, { it.name.lowercase() }))
        currentPath = path
      } catch (e: Exception) {
        codeError = GitHubFormatters.errorMessageSpanish(e)
      } finally {
        isCodeLoading = false
      }
    }
  }

  fun openFile(item: GitHubContentItem) {
    viewingFileName = item.path
    viewingFileContent = null
    isFileLoading = true
    scope.launch {
      try {
        val response = apiService.getFileContent(owner, repoName, item.path)
        val decoded = GitHubFormatters.decodeBase64Content(response.content)
        viewingFileContent = decoded.ifBlank { "Archivo binario o no legible como texto." }
      } catch (e: Exception) {
        viewingFileContent = GitHubFormatters.errorMessageSpanish(e)
      } finally {
        isFileLoading = false
      }
    }
  }

  fun loadIssues(state: String) {
    isIssuesLoading = true
    issuesError = null
    scope.launch {
      try {
        issues = apiService.getIssues(owner, repoName, state = state)
        issueState = state
      } catch (e: Exception) {
        issuesError = GitHubFormatters.errorMessageSpanish(e)
      } finally {
        isIssuesLoading = false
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

  LaunchedEffect(owner, repoName) {
    loadRepository()
  }

  LaunchedEffect(selectedTab) {
    when (selectedTab) {
      DetailTab.CODE -> if (contents.isEmpty() && codeError == null) loadContents("")
      DetailTab.ISSUES -> if (issues.isEmpty() && issuesError == null) loadIssues(issueState)
      DetailTab.AI_SUMMARY -> if (aiState is AiUiState.Idle) loadAiSummary()
      DetailTab.README -> Unit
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
              onClick = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(currentRepo.htmlUrl))
                context.startActivity(intent)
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
          onRetry = { loadRepository() },
          modifier = Modifier.align(Alignment.Center)
        )
        repo != null -> {
          val currentRepo = repo!!
          Column(modifier = Modifier.fillMaxSize()) {
            // Hero Header Card
            Card(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onOwnerClick(currentRepo.owner.login) }
                    .padding(vertical = 2.dp, horizontal = 2.dp)
                ) {
                  if (!currentRepo.owner.avatarUrl.isNullOrEmpty()) {
                    AsyncImage(
                      model = currentRepo.owner.avatarUrl,
                      contentDescription = currentRepo.owner.login,
                      modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                  }
                  Text(
                    text = currentRepo.owner.login,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                  )
                  Text(
                    text = " / ${currentRepo.name}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }

                if (!currentRepo.description.isNullOrEmpty()) {
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text = currentRepo.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                  )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(14.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  StatPill(Icons.Filled.Star, GitHubFormatters.formatCount(currentRepo.stargazersCount), GithubStarYellow)
                  StatPill(Icons.Outlined.ForkRight, GitHubFormatters.formatCount(currentRepo.forksCount), MaterialTheme.colorScheme.onSurfaceVariant)
                  currentRepo.openIssuesCount?.let {
                    StatPill(Icons.Default.ErrorOutline, GitHubFormatters.formatCount(it), GithubGreenLight)
                  }
                  currentRepo.watchersCount?.let {
                    StatPill(Icons.Outlined.Visibility, GitHubFormatters.formatCount(it), MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  currentRepo.defaultBranch?.let {
                    StatPill(Icons.Default.AccountTree, it, MaterialTheme.colorScheme.primary)
                  }
                  currentRepo.license?.spdxId?.takeIf { it != "NOASSERTION" }?.let {
                    StatPill(Icons.Outlined.Gavel, it, MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }

                val topics = currentRepo.topics.orEmpty().take(5)
                if (topics.isNotEmpty()) {
                  Spacer(modifier = Modifier.height(8.dp))
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    topics.forEach { topic ->
                      Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                      ) {
                        Text(
                          text = topic,
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onPrimaryContainer,
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                      }
                    }
                  }
                }
              }
            }

            // Tabs
            PrimaryTabRow(selectedTabIndex = selectedTab.ordinal) {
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
                    .padding(16.dp)
                ) {
                  Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                  ) {
                    MarkdownView(
                      content = readmeText ?: "Sin README.",
                      modifier = Modifier.padding(16.dp)
                    )
                  }
                }
              }

              DetailTab.CODE -> {
                Column(modifier = Modifier.fillMaxSize()) {
                  // Breadcrumb row
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text(
                      text = "/${currentPath}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f)
                    )
                    if (currentPath.isNotEmpty()) {
                      TextButton(
                        onClick = {
                          val parent = currentPath.substringBeforeLast("/", "")
                          loadContents(parent)
                        }
                      ) {
                        Text("Subir")
                      }
                    }
                  }
                  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                  when {
                    isCodeLoading -> Box(
                      modifier = Modifier.fillMaxSize(),
                      contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator() }
                    codeError != null -> ErrorStateView(
                      message = codeError.orEmpty(),
                      onRetry = { loadContents(currentPath) }
                    )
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
                            .clickable {
                              if (isDir) loadContents(item.path) else openFile(item)
                            }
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
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                      }
                    }
                  }
                }
              }

              DetailTab.ISSUES -> {
                Column(modifier = Modifier.fillMaxSize()) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                  }

                  when {
                    isIssuesLoading -> Box(
                      modifier = Modifier.fillMaxSize(),
                      contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator() }
                    issuesError != null -> ErrorStateView(
                      message = issuesError.orEmpty(),
                      onRetry = { loadIssues(issueState) }
                    )
                    issues.isEmpty() -> EmptyStateView(
                      icon = Icons.Outlined.Description,
                      title = "Sin issues",
                      subtitle = "No hay elementos ${if (issueState == "open") "abiertos" else "cerrados"}."
                    )
                    else -> LazyColumn(
                      modifier = Modifier.fillMaxSize(),
                      verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                      items(issues, key = { it.id }) { issue ->
                        IssueRowCard(
                          issue = issue,
                          onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(issue.htmlUrl)))
                          }
                        )
                      }
                      item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                  }
                }
              }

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
                    is AiUiState.Streaming -> {
                      Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                      ) {
                        MarkdownView(content = state.text, modifier = Modifier.padding(16.dp))
                      }
                    }
                    is AiUiState.Success -> {
                      Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                      ) {
                        MarkdownView(content = state.text, modifier = Modifier.padding(16.dp))
                      }
                    }
                    is AiUiState.Error -> {
                      ErrorStateView(
                        message = state.message,
                        onRetry = { loadAiSummary() }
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
  }

  // Modal Code Viewer Sheet
  if (viewingFileName != null) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { viewingFileName = null },
      sheetState = sheetState
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .padding(bottom = 24.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = viewingFileName.orEmpty(),
            style = MaterialTheme.typography.titleSmall,
            fontFamily = JetBrainsMonoFontFamily,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
          )
          IconButton(
            onClick = {
              val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
              clip.setPrimaryClip(
                ClipData.newPlainText(viewingFileName, viewingFileContent.orEmpty())
              )
              Toast.makeText(context, context.getString(R.string.copied_toast), Toast.LENGTH_SHORT).show()
            }
          ) {
            Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.copy_code))
          }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(10.dp))
        if (isFileLoading) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(180.dp),
            contentAlignment = Alignment.Center
          ) { CircularProgressIndicator() }
        } else {
          val lines = viewingFileContent.orEmpty().lines().take(350)
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .height(420.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
          ) {
            Column(
              modifier = Modifier
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
                .padding(12.dp)
            ) {
              lines.forEachIndexed { idx, line ->
                Row {
                  Text(
                    text = "${idx + 1}".padStart(4, ' '),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  Text(
                    text = line,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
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

@Composable
private fun StatPill(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  tint: Color
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurface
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
