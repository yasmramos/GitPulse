package com.example.ui.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AiChatSession
import com.example.data.local.BookmarkEntity
import com.example.data.util.GitHubFormatters
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatHistorySheet(
  sessions: List<AiChatSession>,
  currentSessionId: String,
  onSelectSession: (String) -> Unit,
  onDeleteSession: (String) -> Unit,
  onClearAll: () -> Unit,
  onNewChat: () -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text(
            text = stringResource(R.string.ai_history),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          TextButton(
            onClick = {
              onNewChat()
              onDismiss()
            },
            modifier = Modifier.testTag("history_new_chat_btn")
          ) {
            Icon(Icons.Outlined.AddComment, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Nuevo")
          }
          if (sessions.isNotEmpty()) {
            TextButton(
              onClick = onClearAll,
              modifier = Modifier.testTag("history_clear_all_btn")
            ) {
              Text("Limpiar", color = MaterialTheme.colorScheme.error)
            }
          }
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      if (sessions.isEmpty()) {
        Text(
          text = "Tus conversaciones con Gemini se guardarán aquí automáticamente.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(20.dp)
        )
      } else {
        LazyColumn(
          modifier = Modifier
            .heightIn(max = 420.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          items(sessions, key = { it.id }) { session ->
            val isCurrent = session.id == currentSessionId
            val dateStr = remember(session.updatedAt) {
              DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(session.updatedAt))
            }
            Card(
              modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable {
                  onSelectSession(session.id)
                  onDismiss()
                }
                .testTag("ai_history_item_${session.id}"),
              colors = CardDefaults.cardColors(
                containerColor = if (isCurrent) {
                  MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                } else {
                  MaterialTheme.colorScheme.surface
                }
              ),
              border = BorderStroke(
                1.dp,
                if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
              )
            ) {
              Row(
                modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  Icons.Default.ChatBubbleOutline,
                  contentDescription = null,
                  tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = session.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  val subtitle = buildString {
                    append("${session.messages.size} mensajes · $dateStr")
                    session.repoContextName?.let { append(" · $it") }
                  }
                  Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                IconButton(
                  onClick = { onDeleteSession(session.id) },
                  modifier = Modifier.testTag("delete_ai_session_${session.id}")
                ) {
                  Icon(
                    Icons.Default.Delete,
                    contentDescription = "Eliminar conversación",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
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
fun AttachRepoContextSheet(
  bookmarks: List<BookmarkEntity>,
  recentRepos: List<String>,
  isLoading: Boolean,
  errorMessage: String?,
  onAttachRepo: (String, String) -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var manualInput by remember { mutableStateOf("") }

  fun submitManual() {
    val parts = manualInput.trim().removePrefix("https://github.com/").split("/").filter { it.isNotBlank() }
    if (parts.size >= 2) {
      onAttachRepo(parts[0], parts[1])
    }
  }

  ModalBottomSheet(onDismissRequest = { if (!isLoading) onDismiss() }, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(
          text = "Adjuntar contexto de repositorio",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
      }
      Text(
        text = "Gemini recibirá la descripción, lenguaje y extracto del README para responder con precisión.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = manualInput,
          onValueChange = { manualInput = it },
          placeholder = { Text("owner/repositorio (ej. JetBrains/kotlin)") },
          singleLine = true,
          enabled = !isLoading,
          modifier = Modifier
            .weight(1f)
            .testTag("attach_repo_manual_input")
        )
        Button(
          onClick = { submitManual() },
          enabled = !isLoading && manualInput.contains("/"),
          modifier = Modifier.testTag("attach_repo_manual_btn")
        ) {
          if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
          } else {
            Text("Cargar")
          }
        }
      }

      errorMessage?.let {
        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
      }

      val suggestions = remember(bookmarks, recentRepos) {
        val seen = linkedSetOf<String>()
        val items = mutableListOf<Triple<String, String?, Boolean>>()
        bookmarks.forEach { b ->
          if (seen.add(b.fullName.lowercase())) {
            items.add(Triple(b.fullName, b.language, true))
          }
        }
        recentRepos.forEach { full ->
          if (seen.add(full.lowercase())) {
            items.add(Triple(full, null, false))
          }
        }
        items
      }

      if (suggestions.isNotEmpty()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
          text = "Guardados y recientes",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold
        )
        LazyColumn(
          modifier = Modifier.heightIn(max = 260.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          items(suggestions, key = { it.first }) { (fullName, lang, isSaved) ->
            val parts = fullName.split("/")
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable(enabled = !isLoading && parts.size == 2) {
                  onAttachRepo(parts[0], parts[1])
                }
                .testTag("attach_repo_suggestion_$fullName"),
              shape = MaterialTheme.shapes.small,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.History,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = fullName,
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.Medium,
                  modifier = Modifier.weight(1f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                lang?.let {
                  Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = GitHubFormatters.languageColor(it)
                  )
                }
              }
            }
          }
        }
      } else {
        Spacer(modifier = Modifier.height(4.dp))
      }
    }
  }
}
