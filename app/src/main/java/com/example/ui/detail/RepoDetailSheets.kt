package com.example.ui.detail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.model.CreateCommentRequest
import com.example.data.model.CreateIssueRequest
import com.example.data.model.GitHubBranch
import com.example.data.model.GitHubIssue
import com.example.data.model.GitHubIssueComment
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.components.MarkdownView
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeViewerSheet(
  fileName: String,
  content: String?,
  isLoading: Boolean,
  aiRepository: AiRepository,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var showAiExplanation by remember(fileName) { mutableStateOf(false) }
  var aiState by remember(fileName) { mutableStateOf<AiUiState>(AiUiState.Idle) }
  val scope = rememberCoroutineScope()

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
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = fileName,
          style = MaterialTheme.typography.titleSmall,
          fontFamily = JetBrainsMonoFontFamily,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f)
        )
        if (!content.isNullOrBlank() && !isLoading) {
          TextButton(
            onClick = { if (showAiExplanation) showAiExplanation = false else explainWithAi() },
            modifier = Modifier.testTag("explain_file_ai_btn")
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(if (showAiExplanation) "Ver código" else stringResource(R.string.explain_with_ai))
          }
        }
        IconButton(
          onClick = {
            val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clip.setPrimaryClip(ClipData.newPlainText(fileName, content.orEmpty()))
            Toast.makeText(context, context.getString(R.string.copied_toast), Toast.LENGTH_SHORT).show()
          }
        ) {
          Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.copy_code))
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Spacer(modifier = Modifier.height(10.dp))

      when {
        isLoading -> Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
          contentAlignment = Alignment.Center
        ) { CircularProgressIndicator() }

        showAiExplanation -> {
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 160.dp, max = 420.dp),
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
                    Text("Analizando $fileName con Gemini…")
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

        else -> {
          val lines = content.orEmpty().lines().take(350)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BranchPickerSheet(
  branches: List<GitHubBranch>,
  selectedBranch: String,
  onSelect: (String) -> Unit,
  onDismiss: () -> Unit
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 24.dp)
    ) {
      Text(
        text = "Seleccionar rama",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
      )
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
        items(branches, key = { it.name }) { branch ->
          val isSelected = branch.name == selectedBranch
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                onSelect(branch.name)
                onDismiss()
              }
              .padding(horizontal = 20.dp, vertical = 14.dp),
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
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
      }
    }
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
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var comments by remember(issue.id) { mutableStateOf<List<GitHubIssueComment>>(emptyList()) }
  var isLoading by remember(issue.id) { mutableStateOf(true) }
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
        Text(
          text = "${if (issue.isPullRequest) "PR" else "Issue"} #${issue.number}",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Bold
        )
        IconButton(
          onClick = {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(issue.htmlUrl)))
          }
        ) {
          Icon(Icons.Default.OpenInBrowser, contentDescription = "Abrir en GitHub")
        }
      }

      Text(
        text = issue.title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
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
        if (!issue.body.isNullOrBlank()) {
          MarkdownView(content = issue.body)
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
}

@Composable
fun CreateIssueDialog(
  owner: String,
  repoName: String,
  apiService: GitHubApiService,
  onCreated: (GitHubIssue) -> Unit,
  onDismiss: () -> Unit
) {
  var title by remember { mutableStateOf("") }
  var body by remember { mutableStateOf("") }
  var isSubmitting by remember { mutableStateOf(false) }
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
        enabled = !isSubmitting && title.isNotBlank(),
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
