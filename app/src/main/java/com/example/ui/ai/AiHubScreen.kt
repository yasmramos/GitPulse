package com.example.ui.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.ai.ChatMessage
import com.example.data.ai.ChatRole
import com.example.ui.components.MarkdownView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiHubScreen(
  viewModel: AiHubViewModel = viewModel()
) {
  val chatState by viewModel.chatState.collectAsStateWithLifecycle()
  var draftText by rememberSaveable { mutableStateOf("") }
  val listState = rememberLazyListState()
  val context = LocalContext.current
  val keyboardController = LocalSoftwareKeyboardController.current

  val starterPrompts = listOf(
    "Explica StateFlow vs SharedFlow en Kotlin",
    "¿Cómo resolver un conflicto de merge en Git?",
    "Dame un ejemplo de Retrofit con corrutinas",
    "¿Cómo estructurar un Pull Request profesional?"
  )

  val followUpPrompts = listOf(
    "Dame un ejemplo de código",
    "Resúmelo más breve",
    "¿Qué errores comunes debo evitar?"
  )

  fun submit(text: String = draftText) {
    val clean = text.trim()
    if (clean.isEmpty() || chatState.isGenerating) return
    draftText = ""
    keyboardController?.hide()
    viewModel.sendMessage(clean)
  }

  val totalItems = chatState.messages.size +
    (if (chatState.isWaitingFirstToken || chatState.streamingText.isNotEmpty()) 1 else 0)

  // Keep scrolling smoothly to newest message or streaming chunk
  LaunchedEffect(totalItems, chatState.streamingText.length) {
    if (totalItems > 0) {
      listState.animateScrollToItem(totalItems - 1)
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))
  ) {
    TopAppBar(
      title = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(34.dp)
          ) {
            Icon(
              Icons.Default.AutoAwesome,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(7.dp)
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = stringResource(R.string.ai_title),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
            Text(
              text = if (chatState.isGenerating) "Escribiendo…" else "Gemini · Chat interactivo",
              style = MaterialTheme.typography.bodySmall,
              color = if (chatState.isGenerating) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              }
            )
          }
        }
      },
      actions = {
        if (chatState.messages.isNotEmpty()) {
          IconButton(
            onClick = { viewModel.clearChat() },
            modifier = Modifier.testTag("new_chat_button")
          ) {
            Icon(
              imageVector = Icons.Outlined.AddComment,
              contentDescription = "Nuevo chat"
            )
          }
        }
      }
    )

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    // Conversation Area
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
    ) {
      if (chatState.messages.isEmpty() && !chatState.isGenerating) {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center
        ) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(68.dp)
          ) {
            Icon(
              imageVector = Icons.Default.AutoAwesome,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(18.dp)
            )
          }
          Spacer(modifier = Modifier.height(14.dp))
          Text(
            text = "¿En qué te ayudo hoy?",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Mantén una conversación con contexto sobre código, Git, GitHub o arquitectura Android.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
          )
          Spacer(modifier = Modifier.height(20.dp))
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            starterPrompts.forEach { suggestion ->
              Surface(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(MaterialTheme.shapes.medium)
                  .clickable { submit(suggestion) },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  Text(
                    text = suggestion,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                  )
                }
              }
            }
          }
        }
      } else {
        LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          items(chatState.messages, key = { it.id }) { msg ->
            ChatBubble(
              message = msg,
              onCopy = {
                val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clip.setPrimaryClip(ClipData.newPlainText("Gemini", msg.text))
                Toast.makeText(context, "Respuesta copiada", Toast.LENGTH_SHORT).show()
              },
              onRetry = { viewModel.retryLastTurn() }
            )
          }

          if (chatState.isWaitingFirstToken) {
            item(key = "typing_indicator") {
              TypingBubble()
            }
          } else if (chatState.streamingText.isNotEmpty()) {
            item(key = "streaming_bubble") {
              ChatBubble(
                message = ChatMessage(
                  id = "streaming",
                  role = ChatRole.MODEL,
                  text = chatState.streamingText
                ),
                isStreaming = true,
                onCopy = {},
                onRetry = {}
              )
            }
          }
        }
      }
    }

    // Contextual Follow-up Chips after a response
    if (chatState.messages.lastOrNull()?.let { it.role == ChatRole.MODEL && !it.isError } == true &&
      !chatState.isGenerating
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        followUpPrompts.forEach { chip ->
          AssistChip(
            onClick = { submit(chip) },
            label = { Text(chip, style = MaterialTheme.typography.labelMedium) }
          )
        }
      }
    }

    // Bottom Interactive Composer Bar
    Surface(
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.Bottom,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedTextField(
            value = draftText,
            onValueChange = { draftText = it },
            placeholder = { Text("Escribe un mensaje o pega código…") },
            shape = RoundedCornerShape(22.dp),
            maxLines = 4,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { submit() }),
            modifier = Modifier
              .weight(1f)
              .testTag("ai_input")
          )

          if (chatState.isGenerating) {
            FilledIconButton(
              onClick = { viewModel.stopGeneration() },
              colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
              ),
              modifier = Modifier
                .size(48.dp)
                .testTag("stop_ai_button")
            ) {
              Icon(Icons.Default.Stop, contentDescription = "Detener respuesta")
            }
          } else {
            FilledIconButton(
              onClick = { submit() },
              enabled = draftText.isNotBlank(),
              modifier = Modifier
                .size(48.dp)
                .testTag("ask_ai_button")
            ) {
              Icon(
                Icons.AutoMirrored.Filled.Send,
                contentDescription = "Enviar mensaje"
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ChatBubble(
  message: ChatMessage,
  isStreaming: Boolean = false,
  onCopy: () -> Unit,
  onRetry: () -> Unit
) {
  val isUser = message.role == ChatRole.USER

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
  ) {
    if (isUser) {
      Surface(
        shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.widthIn(max = 310.dp)
      ) {
        Text(
          text = message.text,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
      }
    } else if (message.isError) {
      Card(
        shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.1f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
        modifier = Modifier.widthIn(max = 330.dp)
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              Icons.Outlined.ErrorOutline,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "No se pudo responder",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.error
            )
          }
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = message.text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
          )
          Spacer(modifier = Modifier.height(10.dp))
          OutlinedButton(
            onClick = onRetry,
            modifier = Modifier.testTag("retry_chat_button")
          ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.retry))
          }
        }
      }
    } else {
      Card(
        shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(0.94f)
      ) {
        Column(
          modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 6.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = if (isStreaming) "Gemini · escribiendo…" else "Gemini",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
              )
            }

            if (!isStreaming) {
              IconButton(
                onClick = onCopy,
                modifier = Modifier.testTag("copy_reply_button")
              ) {
                Icon(
                  Icons.Default.ContentCopy,
                  contentDescription = stringResource(R.string.copy_code),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(17.dp)
                )
              }
            }
          }

          MarkdownView(
            content = message.text,
            modifier = Modifier.padding(end = 4.dp, bottom = 8.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun TypingBubble() {
  Card(
    shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = "Pensando…",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}
