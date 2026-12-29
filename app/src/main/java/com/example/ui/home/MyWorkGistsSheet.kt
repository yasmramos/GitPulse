package com.example.ui.home

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.R
import com.example.data.ai.AiRepository
import com.example.data.model.CreateGistFileRequest
import com.example.data.model.CreateGistRequest
import com.example.data.model.GitHubGist
import com.example.data.model.UpdateGistRequest
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.detail.CodeViewerSheet
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyWorkGistsSheet(
  apiService: GitHubApiService,
  aiRepository: AiRepository,
  hasToken: Boolean,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()

  var showPublic by remember { mutableStateOf(!hasToken) }
  var gists by remember { mutableStateOf<List<GitHubGist>>(emptyList()) }
  var isLoading by remember { mutableStateOf(true) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  var viewingFileName by remember { mutableStateOf<String?>(null) }
  var viewingFileContent by remember { mutableStateOf<String?>(null) }
  var isFileLoading by remember { mutableStateOf(false) }
  var showCreateDialog by remember { mutableStateOf(false) }
  var editingGist by remember { mutableStateOf<GitHubGist?>(null) }
  var deletingGist by remember { mutableStateOf<GitHubGist?>(null) }
  var isDeleting by remember { mutableStateOf(false) }

  fun load() {
    isLoading = true
    errorMsg = null
    scope.launch {
      try {
        gists = if (showPublic || !hasToken) {
          apiService.getPublicGists()
        } else {
          apiService.getMyGists()
        }
      } catch (e: Exception) {
        errorMsg = GitHubFormatters.errorMessageSpanish(e)
      } finally {
        isLoading = false
      }
    }
  }

  fun openGist(gist: GitHubGist) {
    val firstFile = gist.files.values.firstOrNull()
    viewingFileName = firstFile?.filename ?: "gist.txt"
    viewingFileContent = null
    isFileLoading = true
    scope.launch {
      try {
        val fullGist = apiService.getGist(gist.id)
        val fullFile = fullGist.files.values.firstOrNull()
        viewingFileName = fullFile?.filename ?: viewingFileName
        viewingFileContent = fullFile?.content?.ifBlank { "Gist vacío." } ?: "No se pudo leer el contenido."
      } catch (e: Exception) {
        viewingFileContent = GitHubFormatters.errorMessageSpanish(e)
      } finally {
        isFileLoading = false
      }
    }
  }

  LaunchedEffect(showPublic, hasToken) { load() }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 20.dp)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text(stringResource(R.string.my_work_gists), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (hasToken) {
          TextButton(
            onClick = { showCreateDialog = true },
            modifier = Modifier.testTag("create_gist_btn")
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.gist_new))
          }
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        if (hasToken) {
          FilterChip(
            selected = !showPublic,
            onClick = { showPublic = false },
            label = { Text("Mis Gists") }
          )
        }
        FilterChip(
          selected = showPublic || !hasToken,
          onClick = { showPublic = true },
          label = { Text("Públicos") }
        )
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 240.dp, max = 460.dp)
      ) {
        when {
          isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
          errorMsg != null -> ErrorStateView(
            message = errorMsg.orEmpty(),
            onRetry = { load() },
            modifier = Modifier.align(Alignment.Center)
          )
          gists.isEmpty() -> EmptyStateView(
            icon = Icons.Default.Code,
            title = "Sin Gists",
            subtitle = "Crea tu primer snippet o explora los Gists públicos.",
            modifier = Modifier.align(Alignment.Center)
          )
          else -> LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(gists, key = { it.id }) { gist ->
              val primaryFile = gist.files.keys.firstOrNull() ?: "sin nombre"
              val fileInfo = gist.files.values.firstOrNull()
              val rel = GitHubFormatters.formatRelativeTime(gist.updatedAt ?: gist.createdAt)

              Card(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(MaterialTheme.shapes.medium)
                  .clickable { openGist(gist) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      Text(
                        text = primaryFile,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                      )
                      Icon(
                        imageVector = if (gist.isPublic) Icons.Default.Public else Icons.Default.Lock,
                        contentDescription = if (gist.isPublic) "Público" else "Secreto",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                      )
                    }
                    if (!gist.description.isNullOrBlank()) {
                      Spacer(modifier = Modifier.height(2.dp))
                      Text(
                        text = gist.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                      )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                      fileInfo?.language?.takeIf { it.isNotBlank() }?.let { lang ->
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                          Text(
                            text = lang,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                          )
                        }
                      }
                      Text(
                        text = listOfNotNull(
                          gist.owner?.login?.let { "@$it" },
                          "${gist.files.size} arch.",
                          rel.takeIf { it.isNotEmpty() }
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                    }
                  }
                  if (!showPublic && hasToken) {
                    IconButton(
                      onClick = {
                        scope.launch {
                          try {
                            editingGist = apiService.getGist(gist.id)
                          } catch (e: Exception) {
                            Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                          }
                        }
                      }
                    ) {
                      Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit_gist), modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { deletingGist = gist }) {
                      Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete_gist), modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                    }
                  }
                  IconButton(
                    onClick = {
                      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(gist.htmlUrl)))
                    }
                  ) {
                    Icon(Icons.Default.OpenInBrowser, contentDescription = "Abrir Gist", modifier = Modifier.size(18.dp))
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  viewingFileName?.let { fname ->
    CodeViewerSheet(
      fileName = fname,
      content = viewingFileContent,
      isLoading = isFileLoading,
      aiRepository = aiRepository,
      onDismiss = { viewingFileName = null }
    )
  }

  if (showCreateDialog) {
    CreateGistDialog(
      apiService = apiService,
      onCreated = { created ->
        if (!showPublic) gists = listOf(created) + gists
        Toast.makeText(context, "Gist creado", Toast.LENGTH_SHORT).show()
      },
      onDismiss = { showCreateDialog = false }
    )
  }

  editingGist?.let { gist ->
    EditGistDialog(
      gist = gist,
      apiService = apiService,
      onUpdated = { updated ->
        gists = gists.map { if (it.id == updated.id) updated else it }
        Toast.makeText(context, "Gist actualizado", Toast.LENGTH_SHORT).show()
      },
      onDismiss = { editingGist = null }
    )
  }

  deletingGist?.let { gist ->
    AlertDialog(
      onDismissRequest = { if (!isDeleting) deletingGist = null },
      title = { Text(stringResource(R.string.delete_gist)) },
      text = { Text("¿Eliminar definitivamente este Gist (${gist.files.keys.firstOrNull() ?: gist.id})?") },
      confirmButton = {
        Button(
          onClick = {
            if (isDeleting) return@Button
            isDeleting = true
            scope.launch {
              try {
                val resp = apiService.deleteGist(gist.id)
                if (resp.isSuccessful) {
                  gists = gists.filterNot { it.id == gist.id }
                  deletingGist = null
                  Toast.makeText(context, "Gist eliminado", Toast.LENGTH_SHORT).show()
                } else {
                  Toast.makeText(context, "Error (${resp.code()})", Toast.LENGTH_SHORT).show()
                }
              } catch (e: Exception) {
                Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
              } finally {
                isDeleting = false
              }
            }
          },
          enabled = !isDeleting
        ) { Text(if (isDeleting) "Eliminando…" else "Eliminar") }
      },
      dismissButton = {
        TextButton(onClick = { deletingGist = null }, enabled = !isDeleting) { Text("Cancelar") }
      }
    )
  }
}

@Composable
private fun EditGistDialog(
  gist: GitHubGist,
  apiService: GitHubApiService,
  onUpdated: (GitHubGist) -> Unit,
  onDismiss: () -> Unit
) {
  val firstEntry = gist.files.entries.firstOrNull()
  val filename = firstEntry?.key ?: "snippet.txt"
  var description by remember(gist.id) { mutableStateOf(gist.description.orEmpty()) }
  var content by remember(gist.id) { mutableStateOf(firstEntry?.value?.content.orEmpty()) }
  var isSaving by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = { Text("${stringResource(R.string.edit_gist)} · $filename") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text("Descripción") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = content,
          onValueChange = { content = it },
          label = { Text("Contenido") },
          minLines = 5,
          maxLines = 10,
          textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
          modifier = Modifier.fillMaxWidth()
        )
        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (content.isBlank() || isSaving) return@Button
          isSaving = true
          error = null
          scope.launch {
            try {
              val updated = apiService.updateGist(
                gistId = gist.id,
                request = UpdateGistRequest(
                  description = description.trim(),
                  files = mapOf(filename to CreateGistFileRequest(content))
                )
              )
              onUpdated(updated)
              onDismiss()
            } catch (e: Exception) {
              error = GitHubFormatters.errorMessageSpanish(e)
            } finally {
              isSaving = false
            }
          }
        },
        enabled = !isSaving && content.isNotBlank()
      ) { Text(if (isSaving) "Guardando…" else "Guardar") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancelar") }
    }
  )
}

@Composable
private fun CreateGistDialog(
  apiService: GitHubApiService,
  onCreated: (GitHubGist) -> Unit,
  onDismiss: () -> Unit
) {
  var filename by remember { mutableStateOf("snippet.kt") }
  var description by remember { mutableStateOf("") }
  var content by remember { mutableStateOf("") }
  var isPublic by remember { mutableStateOf(false) }
  var isSaving by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = { Text(stringResource(R.string.gist_new)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = filename,
          onValueChange = { filename = it },
          label = { Text("Nombre del archivo") },
          singleLine = true,
          textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text("Descripción") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = content,
          onValueChange = { content = it },
          label = { Text("Código o contenido") },
          minLines = 4,
          maxLines = 8,
          textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
          modifier = Modifier.fillMaxWidth()
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Gist público", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = isPublic, onCheckedChange = { isPublic = it })
        }
        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (filename.isBlank() || content.isBlank() || isSaving) return@Button
          isSaving = true
          error = null
          scope.launch {
            try {
              val created = apiService.createGist(
                CreateGistRequest(
                  description = description.trim(),
                  isPublic = isPublic,
                  files = mapOf(filename.trim() to CreateGistFileRequest(content))
                )
              )
              onCreated(created)
              onDismiss()
            } catch (e: Exception) {
              error = GitHubFormatters.errorMessageSpanish(e)
            } finally {
              isSaving = false
            }
          }
        },
        enabled = !isSaving && filename.isNotBlank() && content.isNotBlank()
      ) {
        Text(if (isSaving) "Creando…" else "Crear")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancelar") }
    }
  )
}
