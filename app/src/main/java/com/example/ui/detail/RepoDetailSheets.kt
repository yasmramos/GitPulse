package com.example.ui.detail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonPin
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ai.AiRepository
import com.example.data.ai.AiUiState
import com.example.data.model.CreateCommentRequest
import com.example.data.model.CreateGistFileRequest
import com.example.data.model.CreateGistRequest
import com.example.data.model.CreateIssueRequest
import com.example.data.model.CreateReactionRequest
import com.example.data.model.DeleteFileRequest
import com.example.data.model.GitHubBranch
import com.example.data.model.GitHubCommitItem
import com.example.data.model.GitHubContentItem
import com.example.data.model.GitHubIssue
import com.example.data.model.GitHubIssueComment
import com.example.data.model.GitHubLabel
import com.example.data.model.GitHubTag
import com.example.data.model.GraphQLBlameRange
import com.example.data.model.GraphQLRequest
import com.example.data.model.UpdateFileRequest
import com.example.data.model.UpdateIssueRequest
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.components.MarkdownView
import com.example.ui.theme.GithubGreenLight
import com.example.ui.theme.GithubRed
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeViewerSheet(
  fileName: String,
  content: String?,
  isLoading: Boolean,
  siblingFiles: List<GitHubContentItem> = emptyList(),
  initialSearchQuery: String = "",
  aiRepository: AiRepository,
  canEdit: Boolean = false,
  fileSha: String? = null,
  owner: String = "",
  repoName: String = "",
  branch: String = "",
  apiService: GitHubApiService? = null,
  codeFontSizeSp: Int = 13,
  wordWrap: Boolean = false,
  onFileCommitted: (newContent: String, newSha: String?) -> Unit = { _, _ -> },
  onFileDeleted: () -> Unit = {},
  onSelectSibling: (GitHubContentItem) -> Unit = {},
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val copiedToast = stringResource(R.string.copied_toast)
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var showAiExplanation by remember(fileName) { mutableStateOf(false) }
  var showHistory by remember(fileName) { mutableStateOf(false) }
  var fileCommits by remember(fileName) { mutableStateOf<List<GitHubCommitItem>>(emptyList()) }
  var isHistoryLoading by remember(fileName) { mutableStateOf(false) }
  var historyError by remember(fileName) { mutableStateOf<String?>(null) }
  var showBlame by remember(fileName) { mutableStateOf(false) }
  var blameRanges by remember(fileName) { mutableStateOf<List<GraphQLBlameRange>>(emptyList()) }
  var isBlameLoading by remember(fileName) { mutableStateOf(false) }
  var blameError by remember(fileName) { mutableStateOf<String?>(null) }
  var isEditing by remember(fileName) { mutableStateOf(false) }
  var showDeleteDialog by remember(fileName) { mutableStateOf(false) }
  var isDeleting by remember(fileName) { mutableStateOf(false) }
  var deleteMessage by remember(fileName) { mutableStateOf("") }
  var editedContent by remember(fileName, content) { mutableStateOf(content.orEmpty()) }
  var commitMessage by remember(fileName) { mutableStateOf("") }
  var isCommitting by remember(fileName) { mutableStateOf(false) }
  var isSavingGist by remember(fileName) { mutableStateOf(false) }
  var isSuggestingMsg by remember(fileName) { mutableStateOf(false) }
  var commitError by remember(fileName) { mutableStateOf<String?>(null) }
  var aiState by remember(fileName) { mutableStateOf<AiUiState>(AiUiState.Idle) }
  var showSearch by remember(fileName) { mutableStateOf(initialSearchQuery.isNotBlank()) }
  var searchQuery by remember(fileName) { mutableStateOf(initialSearchQuery) }
  var activeMatchIndex by remember(fileName, searchQuery) { mutableIntStateOf(0) }
  val listState = rememberLazyListState()
  val horizontalScroll = rememberScrollState()
  val scope = rememberCoroutineScope()

  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
  val syntaxColors = remember(isDark) { SyntaxHighlighter.defaultColors(isDark) }
  val language = remember(fileName) { SyntaxHighlighter.detectLanguage(fileName) }
  val langBadge = remember(fileName) { SyntaxHighlighter.languageBadge(fileName) }

  val lines = remember(content) { content.orEmpty().lines().take(800) }
  val matchingLineIndices = remember(lines, searchQuery) {
    val q = searchQuery.trim().lowercase()
    if (q.isEmpty()) emptyList()
    else lines.mapIndexedNotNull { idx, line -> if (line.lowercase().contains(q)) idx else null }
  }

  LaunchedEffect(matchingLineIndices, activeMatchIndex) {
    val targetLine = matchingLineIndices.getOrNull(activeMatchIndex)
    if (targetLine != null && !showAiExplanation) {
      listState.animateScrollToItem(targetLine)
    }
  }

  fun explainWithAi() {
    val text = content ?: return
    showAiExplanation = true
    scope.launch {
      aiRepository.explainCodeFileStream(fileName, text).collect {
        aiState = it
      }
    }
  }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp)
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = fileName.substringAfterLast('/'),
            style = MaterialTheme.typography.titleSmall,
            fontFamily = JetBrainsMonoFontFamily,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primaryContainer
            ) {
              Text(
                text = langBadge,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
              )
            }
            if (!isLoading && content != null) {
              Text(
                text = "${lines.size} líneas",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
        if (!content.isNullOrBlank() && !isLoading) {
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically
          ) {
          if (canEdit && !fileSha.isNullOrBlank() && apiService != null) {
            IconButton(
              onClick = {
                isEditing = !isEditing
                if (isEditing) {
                  showAiExplanation = false
                  showHistory = false
                  showBlame = false
                  showSearch = false
                  editedContent = content
                  commitError = null
                }
              },
              modifier = Modifier.testTag("code_edit_toggle_btn")
            ) {
              Icon(
                imageVector = if (isEditing) Icons.Default.Close else Icons.Default.Edit,
                contentDescription = stringResource(R.string.edit_file),
                tint = if (isEditing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
              )
            }
            if (!isEditing) {
              IconButton(
                onClick = { showDeleteDialog = true },
                modifier = Modifier.testTag("code_delete_btn")
              ) {
                Icon(
                  imageVector = Icons.Default.Delete,
                  contentDescription = stringResource(R.string.delete_file),
                  tint = GithubRed
                )
              }
            }
          }
          if (!isEditing) {
            IconButton(
              onClick = { showSearch = !showSearch },
              modifier = Modifier.testTag("code_search_toggle_btn")
            ) {
              Icon(
                imageVector = if (showSearch) Icons.Default.Close else Icons.Default.Search,
                contentDescription = "Buscar en archivo",
                tint = if (showSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
              )
            }
            IconButton(
              onClick = {
                if (showHistory) {
                  showHistory = false
                } else {
                  showHistory = true
                  showBlame = false
                  showAiExplanation = false
                  if (fileCommits.isEmpty() && apiService != null && owner.isNotBlank() && repoName.isNotBlank()) {
                    isHistoryLoading = true
                    historyError = null
                    scope.launch {
                      try {
                        fileCommits = apiService.getCommits(
                          owner = owner,
                          repo = repoName,
                          sha = branch.takeIf { it.isNotBlank() },
                          path = fileName,
                          perPage = 15
                        )
                      } catch (e: Exception) {
                        historyError = GitHubFormatters.errorMessageSpanish(e)
                      } finally {
                        isHistoryLoading = false
                      }
                    }
                  }
                }
              },
              modifier = Modifier.testTag("code_history_toggle_btn")
            ) {
              Icon(
                imageVector = Icons.Default.History,
                contentDescription = stringResource(R.string.file_history),
                tint = if (showHistory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
              )
            }
            IconButton(
              onClick = {
                if (showBlame) {
                  showBlame = false
                } else {
                  showBlame = true
                  showHistory = false
                  showAiExplanation = false
                  if (blameRanges.isEmpty()) {
                    if (!canEdit || apiService == null || owner.isBlank() || repoName.isBlank()) {
                      blameError = "Conecta tu token personal en Ajustes para consultar Git Blame."
                    } else {
                      isBlameLoading = true
                      blameError = null
                      scope.launch {
                        try {
                          val gql = """
                            query(${'$'}owner: String!, ${'$'}name: String!, ${'$'}branch: String!, ${'$'}path: String!) {
                              repository(owner: ${'$'}owner, name: ${'$'}name) {
                                ref(qualifiedName: ${'$'}branch) {
                                  target {
                                    ... on Commit {
                                      blame(path: ${'$'}path) {
                                        ranges {
                                          startingLine
                                          endingLine
                                          commit {
                                            abbreviatedOid
                                            messageHeadline
                                            committedDate
                                            author {
                                              name
                                              user { login }
                                            }
                                          }
                                        }
                                      }
                                    }
                                  }
                                }
                              }
                            }
                          """.trimIndent()
                          val resp = apiService.executeGraphQL(
                            GraphQLRequest(
                              query = gql,
                              variables = mapOf(
                                "owner" to owner,
                                "name" to repoName,
                                "branch" to branch.ifBlank { "HEAD" },
                                "path" to fileName
                              )
                            )
                          )
                          val ranges = resp.data?.repository?.ref?.target?.blame?.ranges.orEmpty()
                          if (ranges.isNotEmpty()) {
                            blameRanges = ranges
                          } else {
                            blameError = resp.errors?.firstOrNull()?.message
                              ?: "No hay datos de autoría (Blame) disponibles para esta ruta."
                          }
                        } catch (e: Exception) {
                          blameError = GitHubFormatters.errorMessageSpanish(e)
                        } finally {
                          isBlameLoading = false
                        }
                      }
                    }
                  }
                }
              },
              modifier = Modifier.testTag("code_blame_toggle_btn")
            ) {
              Icon(
                imageVector = Icons.Default.PersonPin,
                contentDescription = stringResource(R.string.file_blame),
                tint = if (showBlame) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
              )
            }
            IconButton(
              onClick = {
                if (showAiExplanation) {
                  showAiExplanation = false
                } else {
                  showHistory = false
                  showBlame = false
                  explainWithAi()
                }
              },
              modifier = Modifier.testTag("explain_file_ai_btn")
            ) {
              Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = stringResource(R.string.explain_with_ai),
                tint = if (showAiExplanation) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
              )
            }
            if (canEdit && apiService != null) {
              IconButton(
                enabled = !isSavingGist,
                onClick = {
                  val fileContent = content
                  if (fileContent.isBlank() || isSavingGist) return@IconButton
                  isSavingGist = true
                  scope.launch {
                    try {
                      val baseName = fileName.substringAfterLast('/')
                      val desc = if (owner.isNotBlank() && repoName.isNotBlank()) "$owner/$repoName · $fileName" else fileName
                      apiService.createGist(
                        CreateGistRequest(
                          description = desc,
                          isPublic = false,
                          files = mapOf(baseName to CreateGistFileRequest(fileContent))
                        )
                      )
                      Toast.makeText(context, "Guardado como Gist secreto", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                      Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                    } finally {
                      isSavingGist = false
                    }
                  }
                },
                modifier = Modifier.testTag("code_save_as_gist_btn")
              ) {
                Icon(
                  imageVector = Icons.Default.PostAdd,
                  contentDescription = stringResource(R.string.save_as_gist)
                )
              }
            }
          }
          if (!isEditing) {
            if (owner.isNotBlank() && repoName.isNotBlank()) {
              IconButton(
                onClick = {
                  val targetBranch = branch.ifBlank { "main" }
                  val permalink = "https://github.com/$owner/$repoName/blob/$targetBranch/$fileName"
                  val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                  clip.setPrimaryClip(ClipData.newPlainText(fileName, permalink))
                  Toast.makeText(context, "Enlace copiado", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.testTag("code_copy_permalink_btn")
              ) {
                Icon(Icons.Default.Link, contentDescription = stringResource(R.string.copy_permalink))
              }
            }
            IconButton(
              onClick = {
                val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clip.setPrimaryClip(ClipData.newPlainText(fileName, content.orEmpty()))
                Toast.makeText(context, copiedToast, Toast.LENGTH_SHORT).show()
              }
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.copy_code))
            }
          }
          }
        }
      }

      // Sibling file quick-jump strip
      if (siblingFiles.size > 1 && !showAiExplanation && !isEditing) {
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          contentPadding = PaddingValues(vertical = 2.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          items(siblingFiles, key = { it.path }) { sibling ->
            val isCurrent = sibling.path == fileName
            FilterChip(
              selected = isCurrent,
              onClick = { if (!isCurrent) onSelectSibling(sibling) },
              leadingIcon = {
                Icon(
                  Icons.AutoMirrored.Filled.InsertDriveFile,
                  contentDescription = null,
                  modifier = Modifier.size(14.dp)
                )
              },
              label = {
                Text(
                  text = sibling.name,
                  fontFamily = JetBrainsMonoFontFamily,
                  style = MaterialTheme.typography.labelSmall,
                  maxLines = 1
                )
              }
            )
          }
        }
      }

      // In-file search bar
      if (showSearch && !showAiExplanation && !isEditing && !isLoading) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(stringResource(R.string.search_in_file), style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
            modifier = Modifier
              .weight(1f)
              .testTag("code_in_file_search_input")
          )
          if (matchingLineIndices.isNotEmpty()) {
            Text(
              text = "${activeMatchIndex + 1}/${matchingLineIndices.size}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary
            )
            IconButton(
              onClick = {
                activeMatchIndex = if (activeMatchIndex - 1 < 0) matchingLineIndices.lastIndex else activeMatchIndex - 1
              }
            ) {
              Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Anterior")
            }
            IconButton(
              onClick = {
                activeMatchIndex = (activeMatchIndex + 1) % matchingLineIndices.size
              }
            ) {
              Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Siguiente")
            }
          } else if (searchQuery.isNotBlank()) {
            Text("0/0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Spacer(modifier = Modifier.height(8.dp))

      when {
        isLoading -> Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(220.dp),
          contentAlignment = Alignment.Center
        ) { CircularProgressIndicator() }

        showHistory -> {
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 160.dp, max = 430.dp),
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
          ) {
            when {
              isHistoryLoading -> Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(180.dp),
                contentAlignment = Alignment.Center
              ) { CircularProgressIndicator() }

              historyError != null -> Text(
                text = historyError.orEmpty(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(14.dp)
              )

              fileCommits.isEmpty() -> Text(
                text = "No se encontraron commits para este archivo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp)
              )

              else -> LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(fileCommits, key = { it.sha }) { commit ->
                  Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                      text = commit.commit.message.lines().firstOrNull().orEmpty(),
                      style = MaterialTheme.typography.bodySmall,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis
                    )
                    val author = commit.author?.login ?: commit.commit.author?.name ?: "Autor"
                    val rel = GitHubFormatters.formatRelativeTime(commit.commit.author?.date)
                    Text(
                      text = listOfNotNull(commit.sha.take(7), author, rel.takeIf { it.isNotEmpty() }).joinToString(" · "),
                      fontFamily = JetBrainsMonoFontFamily,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(top = 6.dp))
                }
              }
            }
          }
        }

        showBlame -> {
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 160.dp, max = 430.dp),
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
          ) {
            when {
              isBlameLoading -> Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(180.dp),
                contentAlignment = Alignment.Center
              ) { CircularProgressIndicator() }

              blameError != null -> Text(
                text = blameError.orEmpty(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(14.dp)
              )

              else -> LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                items(blameRanges, key = { "${it.startingLine}-${it.endingLine}-${it.commit?.abbreviatedOid}" }) { range ->
                  val startIdx = (range.startingLine - 1).coerceAtLeast(0)
                  val endIdx = range.endingLine.coerceAtMost(lines.size)
                  val snippet = if (startIdx < endIdx) {
                    lines.subList(startIdx, endIdx).take(12).joinToString("\n")
                  } else ""
                  val authorName = range.commit?.author?.user?.login?.let { "@$it" }
                    ?: range.commit?.author?.name
                    ?: "Autor"
                  val rel = GitHubFormatters.formatRelativeTime(range.commit?.committedDate)
                  Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                  ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        Text(
                          text = "L${range.startingLine}–${range.endingLine} · $authorName",
                          style = MaterialTheme.typography.labelMedium,
                          fontWeight = FontWeight.Bold,
                          color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                          text = listOfNotNull(range.commit?.abbreviatedOid, rel.takeIf { it.isNotEmpty() }).joinToString(" · "),
                          fontFamily = JetBrainsMonoFontFamily,
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                      }
                      range.commit?.messageHeadline?.takeIf { it.isNotBlank() }?.let { headline ->
                        Text(
                          text = headline,
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                      }
                      if (snippet.isNotBlank()) {
                        Text(
                          text = snippet,
                          fontFamily = JetBrainsMonoFontFamily,
                          style = MaterialTheme.typography.labelSmall.copy(fontSize = (codeFontSizeSp - 1).coerceAtLeast(10).sp),
                          color = MaterialTheme.colorScheme.onSurface,
                          maxLines = 8,
                          overflow = TextOverflow.Ellipsis
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }

        showAiExplanation -> {
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 160.dp, max = 430.dp),
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
          ) {
            Column(
              modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(14.dp)
            ) {
              when (val state = aiState) {
                AiUiState.Idle, AiUiState.Loading -> {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Analizando ${fileName.substringAfterLast('/')} con Gemini…")
                  }
                }
                is AiUiState.Streaming -> MarkdownView(content = state.text)
                is AiUiState.Success -> MarkdownView(content = state.text)
                is AiUiState.Error -> Text(
                  text = state.message,
                  color = MaterialTheme.colorScheme.error,
                  style = MaterialTheme.typography.bodySmall
                )
              }
            }
          }
        }

        isEditing -> {
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedTextField(
              value = editedContent,
              onValueChange = { editedContent = it },
              textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
              modifier = Modifier
                .fillMaxWidth()
                .height(290.dp)
                .testTag("code_editor_input")
            )
            OutlinedTextField(
              value = commitMessage,
              onValueChange = { commitMessage = it },
              label = { Text("Mensaje del commit") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("commit_message_input")
            )
            commitError?.let {
              Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              OutlinedButton(
                onClick = {
                  if (isSuggestingMsg || isCommitting) return@OutlinedButton
                  isSuggestingMsg = true
                  commitError = null
                  scope.launch {
                    aiRepository.generateCommitMessageStream(
                      fileName = fileName,
                      originalSnippet = content.orEmpty(),
                      updatedSnippet = editedContent
                    ).collect { state ->
                      when (state) {
                        is AiUiState.Streaming -> commitMessage = state.text.trim().lines().firstOrNull().orEmpty()
                        is AiUiState.Success -> {
                          commitMessage = state.text.trim().lines().firstOrNull().orEmpty()
                          isSuggestingMsg = false
                        }
                        is AiUiState.Error -> {
                          commitError = state.message
                          isSuggestingMsg = false
                        }
                        else -> Unit
                      }
                    }
                    isSuggestingMsg = false
                  }
                },
                enabled = !isSuggestingMsg && !isCommitting && editedContent != content.orEmpty(),
                modifier = Modifier
                  .weight(1f)
                  .testTag("ai_commit_msg_btn")
              ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = if (isSuggestingMsg) "Generando…" else stringResource(R.string.ai_commit_msg),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
              Button(
                onClick = {
                  val sha = fileSha ?: return@Button
                  val api = apiService ?: return@Button
                  val msg = commitMessage.trim().ifEmpty { "Update ${fileName.substringAfterLast('/')}" }
                  if (isCommitting) return@Button
                  isCommitting = true
                  commitError = null
                  scope.launch {
                    try {
                      val encoded = Base64.encodeToString(
                        editedContent.toByteArray(Charsets.UTF_8),
                        Base64.NO_WRAP
                      )
                      val resp = api.updateFileContent(
                        owner = owner,
                        repo = repoName,
                        path = fileName,
                        request = UpdateFileRequest(
                          message = msg,
                          content = encoded,
                          sha = sha,
                          branch = branch.takeIf { it.isNotBlank() }
                        )
                      )
                      onFileCommitted(editedContent, resp.content?.sha)
                      commitMessage = ""
                      isEditing = false
                      Toast.makeText(context, "Commit realizado", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                      commitError = GitHubFormatters.errorMessageSpanish(e)
                    } finally {
                      isCommitting = false
                    }
                  }
                },
                enabled = !isCommitting && !isSuggestingMsg && editedContent != content.orEmpty() && !fileSha.isNullOrBlank(),
                modifier = Modifier
                  .weight(1f)
                  .testTag("commit_changes_btn")
              ) {
                Text(if (isCommitting) "Guardando…" else stringResource(R.string.commit_changes))
              }
            }
          }
        }

        else -> {
          val activeMatchLine = matchingLineIndices.getOrNull(activeMatchIndex)
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .height(430.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.55f else 0.75f),
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
          ) {
            LazyColumn(
              state = listState,
              contentPadding = PaddingValues(12.dp),
              modifier = if (wordWrap) Modifier.fillMaxWidth() else Modifier.horizontalScroll(horizontalScroll)
            ) {
              itemsIndexed(lines, key = { idx, _ -> idx }) { idx, line ->
                val isActiveLine = idx == activeMatchLine
                val highlighted = remember(line, language, syntaxColors, searchQuery, isActiveLine) {
                  SyntaxHighlighter.highlightLine(
                    line = line,
                    language = language,
                    colors = syntaxColors,
                    searchQuery = searchQuery,
                    isActiveMatchLine = isActiveLine
                  )
                }
                Row(modifier = Modifier.padding(vertical = 1.dp)) {
                  Text(
                    text = "${idx + 1}".padStart(4, ' '),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = codeFontSizeSp.sp),
                    color = if (isActiveLine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  Text(
                    text = highlighted,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontSize = codeFontSizeSp.sp,
                      lineHeight = (codeFontSizeSp + 5).sp
                    ),
                    color = syntaxColors.default,
                    softWrap = wordWrap
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (showDeleteDialog && apiService != null && !fileSha.isNullOrBlank()) {
    AlertDialog(
      onDismissRequest = { if (!isDeleting) showDeleteDialog = false },
      title = { Text(stringResource(R.string.delete_file)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("¿Eliminar \"$fileName\" de la rama $branch?")
          OutlinedTextField(
            value = deleteMessage,
            onValueChange = { deleteMessage = it },
            label = { Text("Mensaje del commit") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (isDeleting) return@Button
            isDeleting = true
            scope.launch {
              try {
                val msg = deleteMessage.trim().ifEmpty { "Delete ${fileName.substringAfterLast('/')}" }
                val resp = apiService.deleteFileContent(
                  owner = owner,
                  repo = repoName,
                  path = fileName,
                  request = DeleteFileRequest(
                    message = msg,
                    sha = fileSha,
                    branch = branch.takeIf { it.isNotBlank() }
                  )
                )
                if (resp.isSuccessful) {
                  showDeleteDialog = false
                  Toast.makeText(context, "Archivo eliminado", Toast.LENGTH_SHORT).show()
                  onFileDeleted()
                } else {
                  Toast.makeText(context, "No se pudo eliminar (${resp.code()})", Toast.LENGTH_SHORT).show()
                }
              } catch (e: Exception) {
                Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
              } finally {
                isDeleting = false
              }
            }
          },
          enabled = !isDeleting,
          modifier = Modifier.testTag("confirm_delete_file_btn")
        ) {
          Text(if (isDeleting) "Eliminando…" else "Eliminar")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteDialog = false }, enabled = !isDeleting) { Text("Cancelar") }
      }
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BranchPickerSheet(
  branches: List<GitHubBranch>,
  selectedBranch: String,
  canCreateBranch: Boolean = false,
  owner: String = "",
  repoName: String = "",
  defaultBranch: String = "main",
  apiService: GitHubApiService? = null,
  onBranchDeleted: (String) -> Unit = {},
  onCreateBranchClick: () -> Unit = {},
  onSelect: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var branchToDelete by remember { mutableStateOf<String?>(null) }
  var isDeleting by remember { mutableStateOf(false) }
  var pickerTab by remember { mutableIntStateOf(0) }
  var tags by remember(owner, repoName) { mutableStateOf<List<GitHubTag>>(emptyList()) }
  var tagsLoaded by remember(owner, repoName) { mutableStateOf(false) }
  var isLoadingTags by remember(owner, repoName) { mutableStateOf(false) }

  LaunchedEffect(pickerTab, owner, repoName) {
    if (pickerTab == 1 && !tagsLoaded && apiService != null && owner.isNotBlank() && repoName.isNotBlank()) {
      isLoadingTags = true
      try {
        tags = apiService.getRepoTags(owner, repoName)
      } catch (_: Exception) {
      } finally {
        tagsLoaded = true
        isLoadingTags = false
      }
    }
  }

  ModalBottomSheet(onDismissRequest = onDismiss) {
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
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = "Cambiar rama o tag",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
        if (canCreateBranch && pickerTab == 0) {
          TextButton(
            onClick = {
              onDismiss()
              onCreateBranchClick()
            },
            modifier = Modifier.testTag("open_create_branch_btn")
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.new_branch))
          }
        }
      }

      if (apiService != null && owner.isNotBlank() && repoName.isNotBlank()) {
        SecondaryTabRow(selectedTabIndex = pickerTab) {
          Tab(
            selected = pickerTab == 0,
            onClick = { pickerTab = 0 },
            text = { Text("${stringResource(R.string.branches_tab)} (${branches.size})") }
          )
          Tab(
            selected = pickerTab == 1,
            onClick = { pickerTab = 1 },
            text = {
              Text(
                if (tagsLoaded) "${stringResource(R.string.tags_tab)} (${tags.size})"
                else stringResource(R.string.tags_tab)
              )
            },
            modifier = Modifier.testTag("picker_tags_tab")
          )
        }
      } else {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      }

      if (pickerTab == 0) {
        LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
          items(branches, key = { it.name }) { branch ->
            val isSelected = branch.name == selectedBranch
            val canDelete = canCreateBranch && apiService != null && !branch.isProtected && branch.name != defaultBranch
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  onSelect(branch.name)
                  onDismiss()
                }
                .padding(start = 20.dp, end = if (canDelete) 8.dp else 20.dp, top = 10.dp, bottom = 10.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(
                Icons.Default.AccountTree,
                contentDescription = null,
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
              )
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = branch.name,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
              )
              if (branch.isProtected) {
                Icon(
                  Icons.Default.Lock,
                  contentDescription = "Protegida",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
              }
              if (isSelected) {
                Icon(
                  Icons.Default.Check,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary
                )
              }
              if (canDelete) {
                IconButton(
                  onClick = { branchToDelete = branch.name },
                  modifier = Modifier.testTag("delete_branch_btn_${branch.name}")
                ) {
                  Icon(
                    Icons.Default.Delete,
                    contentDescription = "Eliminar rama ${branch.name}",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error
                  )
                }
              }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          }
        }
      } else {
        when {
          isLoadingTags -> Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(160.dp),
            contentAlignment = Alignment.Center
          ) { CircularProgressIndicator() }

          tags.isEmpty() -> Text(
            text = "Este repositorio no tiene tags.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp)
          )

          else -> LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
            items(tags, key = { it.name }) { tag ->
              val isSelected = tag.name == selectedBranch
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    onSelect(tag.name)
                    onDismiss()
                  }
                  .padding(horizontal = 20.dp, vertical = 12.dp)
                  .testTag("tag_row_${tag.name}"),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  Icons.Default.Label,
                  contentDescription = null,
                  tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = tag.name,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                  )
                  tag.commit?.sha?.take(7)?.let { shortSha ->
                    Text(
                      text = shortSha,
                      fontFamily = JetBrainsMonoFontFamily,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                }
                if (isSelected) {
                  Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                  )
                }
              }
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
          }
        }
      }
    }
  }

  branchToDelete?.let { target ->
    AlertDialog(
      onDismissRequest = { if (!isDeleting) branchToDelete = null },
      title = { Text("Eliminar rama") },
      text = { Text("¿Eliminar permanentemente la rama \"$target\"?") },
      confirmButton = {
        Button(
          enabled = !isDeleting,
          onClick = {
            val api = apiService ?: return@Button
            isDeleting = true
            scope.launch {
              try {
                val resp = api.deleteBranch(owner, repoName, target)
                if (resp.isSuccessful) {
                  branchToDelete = null
                  onBranchDeleted(target)
                  Toast.makeText(context, "Rama \"$target\" eliminada", Toast.LENGTH_SHORT).show()
                } else {
                  Toast.makeText(context, "No se pudo eliminar (${resp.code()})", Toast.LENGTH_SHORT).show()
                }
              } catch (e: Exception) {
                Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
              } finally {
                isDeleting = false
              }
            }
          }
        ) {
          Text(if (isDeleting) "Eliminando…" else "Eliminar")
        }
      },
      dismissButton = {
        TextButton(onClick = { branchToDelete = null }, enabled = !isDeleting) { Text("Cancelar") }
      }
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssueDetailSheet(
  owner: String,
  repoName: String,
  issue: GitHubIssue,
  apiService: GitHubApiService,
  hasToken: Boolean,
  onCommentPosted: () -> Unit,
  onStateChanged: (String) -> Unit = {},
  onLabelsUpdated: (List<GitHubLabel>) -> Unit = {},
  onMetaUpdated: (GitHubIssue) -> Unit = {},
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var comments by remember(issue.id) { mutableStateOf<List<GitHubIssueComment>>(emptyList()) }
  var isLoading by remember(issue.id) { mutableStateOf(true) }
  var currentState by remember(issue.id) { mutableStateOf(issue.state) }
  var currentLabels by remember(issue.id) { mutableStateOf(issue.labels) }
  var currentAssignees by remember(issue.id) { mutableStateOf(issue.assignees) }
  var currentMilestone by remember(issue.id) { mutableStateOf(issue.milestone) }
  var currentTitle by remember(issue.id) { mutableStateOf(issue.title) }
  var currentBody by remember(issue.id) { mutableStateOf(issue.body) }
  var showLabelsDialog by remember(issue.id) { mutableStateOf(false) }
  var showMetaDialog by remember(issue.id) { mutableStateOf(false) }
  var showEditIssueDialog by remember(issue.id) { mutableStateOf(false) }
  var editingComment by remember(issue.id) { mutableStateOf<GitHubIssueComment?>(null) }
  var deletingComment by remember(issue.id) { mutableStateOf<GitHubIssueComment?>(null) }
  var isTogglingState by remember(issue.id) { mutableStateOf(false) }
  var isLocked by remember(issue.id) { mutableStateOf(issue.isLocked) }
  var isTogglingLock by remember(issue.id) { mutableStateOf(false) }
  var newComment by remember { mutableStateOf("") }
  var isSending by remember { mutableStateOf(false) }
  var errorMsg by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  LaunchedEffect(issue.id) {
    isLoading = true
    try {
      comments = apiService.getIssueComments(owner, repoName, issue.number)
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
        .padding(horizontal = 16.dp)
        .padding(bottom = 20.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        val stateColor = if (currentState == "open") GithubGreenLight else GithubRed
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Surface(shape = CircleShape, color = stateColor.copy(alpha = 0.2f)) {
            Text(
              text = if (currentState == "open") "Abierto" else "Cerrado",
              style = MaterialTheme.typography.labelSmall,
              color = stateColor,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
          }
          Text(
            text = "Issue #${issue.number}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (hasToken) {
            OutlinedButton(
              onClick = {
                if (isTogglingState) return@OutlinedButton
                val next = if (currentState == "open") "closed" else "open"
                isTogglingState = true
                scope.launch {
                  try {
                    val updated = apiService.updateIssueState(owner, repoName, issue.number, UpdateIssueRequest(next))
                    currentState = updated.state
                    onStateChanged(updated.state)
                    Toast.makeText(
                      context,
                      if (updated.state == "closed") "Issue cerrado" else "Issue reabierto",
                      Toast.LENGTH_SHORT
                    ).show()
                  } catch (e: Exception) {
                    errorMsg = GitHubFormatters.errorMessageSpanish(e)
                  } finally {
                    isTogglingState = false
                  }
                }
              },
              enabled = !isTogglingState,
              modifier = Modifier.testTag("toggle_issue_state_btn")
            ) {
              Text(
                text = stringResource(if (currentState == "open") R.string.close_issue else R.string.reopen_issue),
                style = MaterialTheme.typography.labelSmall
              )
            }
          }
          if (hasToken) {
            IconButton(
              enabled = !isTogglingLock,
              onClick = {
                if (isTogglingLock) return@IconButton
                isTogglingLock = true
                scope.launch {
                  try {
                    val resp = if (isLocked) {
                      apiService.unlockIssue(owner, repoName, issue.number)
                    } else {
                      apiService.lockIssue(owner, repoName, issue.number)
                    }
                    if (resp.isSuccessful) {
                      isLocked = !isLocked
                      onMetaUpdated(
                        issue.copy(
                          state = currentState,
                          title = currentTitle,
                          body = currentBody,
                          labels = currentLabels,
                          assignees = currentAssignees,
                          milestone = currentMilestone,
                          isLocked = isLocked
                        )
                      )
                      Toast.makeText(
                        context,
                        if (isLocked) "Conversación bloqueada" else "Conversación desbloqueada",
                        Toast.LENGTH_SHORT
                      ).show()
                    } else {
                      Toast.makeText(context, "No se pudo actualizar (${resp.code()})", Toast.LENGTH_SHORT).show()
                    }
                  } catch (e: Exception) {
                    Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                  } finally {
                    isTogglingLock = false
                  }
                }
              },
              modifier = Modifier.testTag("toggle_issue_lock_btn")
            ) {
              Icon(
                imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                contentDescription = stringResource(if (isLocked) R.string.unlock_conversation else R.string.lock_conversation),
                tint = if (isLocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
              )
            }
          }
          IconButton(
            onClick = {
              context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(issue.htmlUrl)))
            }
          ) {
            Icon(Icons.Default.OpenInBrowser, contentDescription = "Abrir en GitHub")
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = currentTitle,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f)
        )
        if (hasToken) {
          IconButton(
            onClick = { showEditIssueDialog = true },
            modifier = Modifier.testTag("edit_issue_header_btn")
          ) {
            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit_issue_pr), modifier = Modifier.size(18.dp))
          }
        }
      }
      if (hasToken || currentLabels.isNotEmpty()) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          currentLabels.forEach { label ->
            val badgeColor = GitHubFormatters.parseHexColor(label.color, MaterialTheme.colorScheme.primary)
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
          if (hasToken) {
            OutlinedButton(
              onClick = { showLabelsDialog = true },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              modifier = Modifier.testTag("issue_edit_labels_btn")
            ) {
              Icon(Icons.Default.Label, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(stringResource(R.string.edit_labels), style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(
              onClick = { showMetaDialog = true },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              modifier = Modifier.testTag("issue_edit_meta_btn")
            ) {
              Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(stringResource(R.string.edit_assignees_milestone), style = MaterialTheme.typography.labelSmall)
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
      ReactionBar(
        owner = owner,
        repoName = repoName,
        issueNumber = issue.number,
        hasToken = hasToken,
        apiService = apiService
      )
      Spacer(modifier = Modifier.height(6.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 120.dp, max = 380.dp)
          .verticalScroll(rememberScrollState())
          .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        if (!currentBody.isNullOrBlank()) {
          MarkdownView(content = currentBody.orEmpty())
        } else {
          Text(
            text = "Sin descripción.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
          text = "Comentarios (${comments.size})",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold
        )

        if (isLoading) {
          CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else if (comments.isEmpty()) {
          Text(
            text = "Aún no hay comentarios.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        } else {
          comments.forEach { c ->
            Card(
              modifier = Modifier.fillMaxWidth(),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
              Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  if (!c.user?.avatarUrl.isNullOrEmpty()) {
                    AsyncImage(
                      model = c.user?.avatarUrl,
                      contentDescription = c.user?.login,
                      modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                  }
                  Text(
                    text = "@${c.user?.login ?: "usuario"} · ${GitHubFormatters.formatRelativeTime(c.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                Spacer(modifier = Modifier.height(6.dp))
                MarkdownView(content = c.body)
                if (hasToken) {
                  CommentActionsRow(
                    owner = owner,
                    repoName = repoName,
                    commentId = c.id,
                    apiService = apiService,
                    onEdit = { editingComment = c },
                    onDelete = { deletingComment = c },
                    onQuote = {
                      val quoted = c.body.lines().firstOrNull()?.take(180).orEmpty()
                      if (quoted.isNotBlank()) {
                        newComment = buildString {
                          if (newComment.isNotBlank()) {
                            append(newComment.trimEnd())
                            append("\n\n")
                          }
                          append("> $quoted\n")
                        }
                      }
                    }
                  )
                }
              }
            }
          }
        }

        errorMsg?.let {
          Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }

      if (hasToken) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.Bottom,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedTextField(
            value = newComment,
            onValueChange = { newComment = it },
            placeholder = { Text("Escribe un comentario…") },
            maxLines = 3,
            modifier = Modifier
              .weight(1f)
              .testTag("issue_comment_input")
          )
          FilledIconButton(
            onClick = {
              val body = newComment.trim()
              if (body.isEmpty() || isSending) return@FilledIconButton
              isSending = true
              errorMsg = null
              scope.launch {
                try {
                  val created = apiService.createIssueComment(
                    owner, repoName, issue.number, CreateCommentRequest(body)
                  )
                  comments = comments + created
                  newComment = ""
                  onCommentPosted()
                  Toast.makeText(context, "Comentario publicado", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                  errorMsg = GitHubFormatters.errorMessageSpanish(e)
                } finally {
                  isSending = false
                }
              }
            },
            enabled = !isSending && newComment.isNotBlank(),
            modifier = Modifier
              .size(48.dp)
              .testTag("send_comment_btn")
          ) {
            if (isSending) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
              Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Publicar comentario")
            }
          }
        }
      } else {
        Text(
          text = "Conecta tu PAT en Ajustes para comentar en issues y PRs.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
  }

  if (showLabelsDialog) {
    EditLabelsDialog(
      owner = owner,
      repoName = repoName,
      issueNumber = issue.number,
      currentLabels = currentLabels,
      apiService = apiService,
      onSaved = { updated ->
        currentLabels = updated
        onLabelsUpdated(updated)
        Toast.makeText(context, "Etiquetas actualizadas", Toast.LENGTH_SHORT).show()
      },
      onDismiss = { showLabelsDialog = false }
    )
  }

  if (showEditIssueDialog) {
    EditIssueContentDialog(
      owner = owner,
      repoName = repoName,
      issueNumber = issue.number,
      initialTitle = currentTitle,
      initialBody = currentBody.orEmpty(),
      apiService = apiService,
      onSaved = { updated ->
        currentTitle = updated.title
        currentBody = updated.body
        onMetaUpdated(updated)
        Toast.makeText(context, "Issue actualizado", Toast.LENGTH_SHORT).show()
      },
      onDismiss = { showEditIssueDialog = false }
    )
  }

  editingComment?.let { target ->
    EditCommentDialog(
      owner = owner,
      repoName = repoName,
      comment = target,
      apiService = apiService,
      onSaved = { updated ->
        comments = comments.map { if (it.id == updated.id) updated else it }
        Toast.makeText(context, "Comentario actualizado", Toast.LENGTH_SHORT).show()
      },
      onDismiss = { editingComment = null }
    )
  }

  deletingComment?.let { target ->
    AlertDialog(
      onDismissRequest = { deletingComment = null },
      title = { Text(stringResource(R.string.delete_comment)) },
      text = { Text("¿Eliminar este comentario de forma permanente?") },
      confirmButton = {
        Button(
          onClick = {
            deletingComment = null
            scope.launch {
              try {
                val resp = apiService.deleteIssueComment(owner, repoName, target.id)
                if (resp.isSuccessful) {
                  comments = comments.filterNot { it.id == target.id }
                  Toast.makeText(context, "Comentario eliminado", Toast.LENGTH_SHORT).show()
                } else {
                  Toast.makeText(context, "No se pudo eliminar (${resp.code()})", Toast.LENGTH_SHORT).show()
                }
              } catch (e: Exception) {
                Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
              }
            }
          }
        ) { Text("Eliminar") }
      },
      dismissButton = {
        TextButton(onClick = { deletingComment = null }) { Text("Cancelar") }
      }
    )
  }

  if (showMetaDialog) {
    EditIssueMetaDialog(
      owner = owner,
      repoName = repoName,
      issueNumber = issue.number,
      currentAssignees = currentAssignees,
      currentMilestone = currentMilestone,
      apiService = apiService,
      onSaved = { updated ->
        currentAssignees = updated.assignees
        currentMilestone = updated.milestone
        onMetaUpdated(updated)
        Toast.makeText(context, "Asignados y milestone actualizados", Toast.LENGTH_SHORT).show()
      },
      onDismiss = { showMetaDialog = false }
    )
  }
}

@Composable
fun CreateIssueDialog(
  owner: String,
  repoName: String,
  apiService: GitHubApiService,
  aiRepository: AiRepository? = null,
  onCreated: (GitHubIssue) -> Unit,
  onDismiss: () -> Unit
) {
  var title by remember { mutableStateOf("") }
  var body by remember { mutableStateOf("") }
  var isSubmitting by remember { mutableStateOf(false) }
  var isDrafting by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text(stringResource(R.string.new_issue)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Título") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("new_issue_title")
        )
        if (aiRepository != null) {
          TextButton(
            onClick = {
              if (title.isBlank() || isDrafting) return@TextButton
              isDrafting = true
              error = null
              scope.launch {
                aiRepository.draftIssueBodyStream("$owner/$repoName", title.trim(), body.trim())
                  .collect { state ->
                    when (state) {
                      is AiUiState.Streaming -> body = state.text
                      is AiUiState.Success -> {
                        body = state.text
                        isDrafting = false
                      }
                      is AiUiState.Error -> {
                        error = state.message
                        isDrafting = false
                      }
                      else -> Unit
                    }
                  }
                isDrafting = false
              }
            },
            enabled = title.isNotBlank() && !isDrafting && !isSubmitting,
            modifier = Modifier.testTag("draft_issue_ai_btn")
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isDrafting) "Redactando con Gemini…" else stringResource(R.string.draft_with_ai))
          }
        }
        OutlinedTextField(
          value = body,
          onValueChange = { body = it },
          label = { Text("Descripción (Markdown opcional)") },
          minLines = 3,
          maxLines = 6,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("new_issue_body")
        )
        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (title.isBlank() || isSubmitting) return@Button
          isSubmitting = true
          error = null
          scope.launch {
            try {
              val created = apiService.createIssue(
                owner,
                repoName,
                CreateIssueRequest(title.trim(), body.trim().takeIf { it.isNotEmpty() })
              )
              onCreated(created)
              onDismiss()
            } catch (e: Exception) {
              error = GitHubFormatters.errorMessageSpanish(e)
            } finally {
              isSubmitting = false
            }
          }
        },
        enabled = !isSubmitting && !isDrafting && title.isNotBlank(),
        modifier = Modifier.testTag("submit_new_issue_btn")
      ) {
        Text(if (isSubmitting) "Creando…" else "Crear")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSubmitting) {
        Text("Cancelar")
      }
    }
  )
}

@Composable
internal fun CommentActionsRow(
  owner: String,
  repoName: String,
  commentId: Long,
  apiService: GitHubApiService,
  onEdit: (() -> Unit)? = null,
  onDelete: (() -> Unit)? = null,
  onQuote: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val quickReactions = remember {
    listOf(
      "+1" to "👍",
      "heart" to "❤️",
      "rocket" to "🚀"
    )
  }
  var reactingKey by remember(commentId) { mutableStateOf<String?>(null) }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(2.dp)
  ) {
    quickReactions.forEach { (key, emoji) ->
      Surface(
        onClick = {
          if (reactingKey != null) return@Surface
          reactingKey = key
          scope.launch {
            try {
              apiService.addCommentReaction(owner, repoName, commentId, CreateReactionRequest(key))
              Toast.makeText(context, "Reacción $emoji enviada", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
              Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
            } finally {
              reactingKey = null
            }
          }
        },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
      ) {
        Text(
          text = emoji,
          style = MaterialTheme.typography.labelSmall,
          modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
        )
      }
    }
    Spacer(modifier = Modifier.weight(1f))
    if (onEdit != null) {
      IconButton(
        onClick = onEdit,
        modifier = Modifier.testTag("edit_comment_btn_$commentId")
      ) {
        Icon(
          Icons.Default.Edit,
          contentDescription = stringResource(R.string.edit_comment),
          modifier = Modifier.size(16.dp),
          tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
    if (onDelete != null) {
      IconButton(
        onClick = onDelete,
        modifier = Modifier.testTag("delete_comment_btn_$commentId")
      ) {
        Icon(
          Icons.Default.Delete,
          contentDescription = stringResource(R.string.delete_comment),
          modifier = Modifier.size(16.dp),
          tint = MaterialTheme.colorScheme.error
        )
      }
    }
    TextButton(
      onClick = onQuote,
      contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
      modifier = Modifier.testTag("quote_comment_btn_$commentId")
    ) {
      Icon(Icons.Default.FormatQuote, contentDescription = null, modifier = Modifier.size(15.dp))
      Spacer(modifier = Modifier.width(2.dp))
      Text("Citar", style = MaterialTheme.typography.labelSmall)
    }
  }
}

