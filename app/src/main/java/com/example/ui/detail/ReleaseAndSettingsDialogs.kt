package com.example.ui.detail

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.AiRepository
import com.example.data.ai.AiUiState
import com.example.data.model.CreateReleaseRequest
import com.example.data.model.DispatchWorkflowRequest
import com.example.data.model.GitHubBranch
import com.example.data.model.GitHubRelease
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubWorkflow
import com.example.data.model.ReplaceTopicsRequest
import com.example.data.model.UpdateRepoRequest
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun CreateReleaseDialog(
  owner: String,
  repoName: String,
  apiService: GitHubApiService,
  aiRepository: AiRepository,
  onCreated: (GitHubRelease) -> Unit,
  onDismiss: () -> Unit
) {
  var tagName by remember { mutableStateOf("") }
  var title by remember { mutableStateOf("") }
  var body by remember { mutableStateOf("") }
  var isDraft by remember { mutableStateOf(false) }
  var isPrerelease by remember { mutableStateOf(false) }
  var isDraftingAi by remember { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text(stringResource(R.string.new_release)) },
    text = {
      Column(
        modifier = Modifier
          .heightIn(max = 380.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = tagName,
          onValueChange = { tagName = it.replace(" ", "-") },
          label = { Text("Tag (ej. v1.0.0)") },
          singleLine = true,
          textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("release_tag_input")
        )
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Título (opcional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        TextButton(
          onClick = {
            if (tagName.isBlank() || isDraftingAi) return@TextButton
            isDraftingAi = true
            error = null
            scope.launch {
              aiRepository.draftReleaseNotesStream(
                repoName = "$owner/$repoName",
                tagName = tagName.trim(),
                releaseTitle = title.trim(),
                notes = body.trim()
              ).collect { state ->
                when (state) {
                  is AiUiState.Streaming -> body = state.text
                  is AiUiState.Success -> {
                    body = state.text
                    isDraftingAi = false
                  }
                  is AiUiState.Error -> {
                    error = state.message
                    isDraftingAi = false
                  }
                  else -> Unit
                }
              }
              isDraftingAi = false
            }
          },
          enabled = tagName.isNotBlank() && !isDraftingAi && !isSubmitting
        ) {
          Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (isDraftingAi) "Redactando con Gemini…" else stringResource(R.string.draft_with_ai))
        }
        OutlinedTextField(
          value = body,
          onValueChange = { body = it },
          label = { Text("Notas de la versión (Markdown)") },
          minLines = 3,
          maxLines = 7,
          modifier = Modifier.fillMaxWidth()
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Borrador (Draft)", style = MaterialTheme.typography.bodySmall)
          Switch(checked = isDraft, onCheckedChange = { isDraft = it })
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Pre-release", style = MaterialTheme.typography.bodySmall)
          Switch(checked = isPrerelease, onCheckedChange = { isPrerelease = it })
        }
        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (tagName.isBlank() || isSubmitting) return@Button
          isSubmitting = true
          error = null
          scope.launch {
            try {
              val created = apiService.createRelease(
                owner = owner,
                repo = repoName,
                request = CreateReleaseRequest(
                  tagName = tagName.trim(),
                  name = title.trim().takeIf { it.isNotEmpty() },
                  body = body.trim().takeIf { it.isNotEmpty() },
                  draft = isDraft,
                  prerelease = isPrerelease
                )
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
        enabled = !isSubmitting && !isDraftingAi && tagName.isNotBlank(),
        modifier = Modifier.testTag("submit_new_release_btn")
      ) {
        Text(if (isSubmitting) "Publicando…" else "Publicar")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancelar") }
    }
  )
}

@Composable
fun RepoSettingsDialog(
  repo: GitHubRepo,
  apiService: GitHubApiService,
  onOpenLabels: (() -> Unit)? = null,
  onOpenMilestones: (() -> Unit)? = null,
  onOpenCollaborators: (() -> Unit)? = null,
  onUpdated: (GitHubRepo) -> Unit,
  onDismiss: () -> Unit
) {
  var description by remember { mutableStateOf(repo.description.orEmpty()) }
  var homepage by remember { mutableStateOf(repo.homepage.orEmpty()) }
  var isPrivate by remember { mutableStateOf(repo.isPrivate == true) }
  var topicsText by remember { mutableStateOf(repo.topics.orEmpty().joinToString(", ")) }
  var isSaving by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = { Text(stringResource(R.string.repo_settings)) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text("Descripción") },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = homepage,
          onValueChange = { homepage = it },
          label = { Text("Sitio web (URL)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = topicsText,
          onValueChange = { topicsText = it },
          label = { Text("Topics (separados por coma)") },
          placeholder = { Text("kotlin, android, compose") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Repositorio privado", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
        }
        if (onOpenLabels != null || onOpenMilestones != null || onOpenCollaborators != null) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            onOpenLabels?.let { open ->
              FilterChip(
                selected = false,
                onClick = {
                  onDismiss()
                  open()
                },
                label = { Text(stringResource(R.string.edit_labels), style = MaterialTheme.typography.labelSmall) }
              )
            }
            onOpenMilestones?.let { open ->
              FilterChip(
                selected = false,
                onClick = {
                  onDismiss()
                  open()
                },
                label = { Text(stringResource(R.string.manage_milestones), style = MaterialTheme.typography.labelSmall) }
              )
            }
            onOpenCollaborators?.let { open ->
              FilterChip(
                selected = false,
                onClick = {
                  onDismiss()
                  open()
                },
                label = { Text(stringResource(R.string.collaborators), style = MaterialTheme.typography.labelSmall) }
              )
            }
          }
        }
        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (isSaving) return@Button
          isSaving = true
          error = null
          scope.launch {
            try {
              val updated = apiService.updateRepo(
                owner = repo.owner.login,
                repo = repo.name,
                request = UpdateRepoRequest(
                  description = description.trim(),
                  homepage = homepage.trim(),
                  isPrivate = isPrivate
                )
              )
              val cleanTopics = topicsText.split(",")
                .map { it.trim().lowercase().replace(" ", "-") }
                .filter { it.isNotEmpty() }
                .distinct()
              try {
                apiService.replaceRepoTopics(
                  owner = repo.owner.login,
                  repo = repo.name,
                  request = ReplaceTopicsRequest(cleanTopics)
                )
              } catch (_: Exception) { }
              onUpdated(updated.copy(topics = cleanTopics))
              onDismiss()
            } catch (e: Exception) {
              error = GitHubFormatters.errorMessageSpanish(e)
            } finally {
              isSaving = false
            }
          }
        },
        enabled = !isSaving,
        modifier = Modifier.testTag("save_repo_settings_btn")
      ) {
        Text(if (isSaving) "Guardando…" else "Guardar")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancelar") }
    }
  )
}

@Composable
fun DispatchWorkflowDialog(
  owner: String,
  repoName: String,
  branches: List<GitHubBranch>,
  defaultBranch: String,
  apiService: GitHubApiService,
  onDispatched: (String) -> Unit,
  onDismiss: () -> Unit
) {
  var workflows by remember { mutableStateOf<List<GitHubWorkflow>>(emptyList()) }
  var selectedWorkflow by remember { mutableStateOf<GitHubWorkflow?>(null) }
  var selectedBranch by remember { mutableStateOf(defaultBranch) }
  var isLoading by remember { mutableStateOf(true) }
  var isDispatching by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  LaunchedEffect(owner, repoName) {
    isLoading = true
    try {
      workflows = apiService.getRepoWorkflows(owner, repoName).workflows.filter { it.state == "active" }
      selectedWorkflow = workflows.firstOrNull()
    } catch (e: Exception) {
      error = GitHubFormatters.errorMessageSpanish(e)
    } finally {
      isLoading = false
    }
  }

  AlertDialog(
    onDismissRequest = { if (!isDispatching) onDismiss() },
    title = { Text(stringResource(R.string.dispatch_workflow)) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        when {
          isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
          workflows.isEmpty() -> Text("No se encontraron workflows activos.", style = MaterialTheme.typography.bodySmall)
          else -> {
            Text("Workflow", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              workflows.forEach { wf ->
                FilterChip(
                  selected = selectedWorkflow?.id == wf.id,
                  onClick = { selectedWorkflow = wf },
                  label = { Text(wf.name, style = MaterialTheme.typography.labelSmall) }
                )
              }
            }
            Text("Rama", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              branches.take(12).forEach { b ->
                FilterChip(
                  selected = selectedBranch == b.name,
                  onClick = { selectedBranch = b.name },
                  label = { Text(b.name, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily) }
                )
              }
            }
            Text(
              text = "Nota: el workflow debe tener configurado el trigger workflow_dispatch.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val wf = selectedWorkflow ?: return@Button
          if (isDispatching) return@Button
          isDispatching = true
          error = null
          scope.launch {
            try {
              val resp = apiService.dispatchWorkflow(
                owner = owner,
                repo = repoName,
                workflowId = wf.id,
                request = DispatchWorkflowRequest(ref = selectedBranch)
              )
              if (resp.isSuccessful) {
                onDispatched(wf.name)
                onDismiss()
              } else {
                error = "GitHub rechazó la ejecución (${resp.code()}). Verifica workflow_dispatch."
              }
            } catch (e: Exception) {
              error = GitHubFormatters.errorMessageSpanish(e)
            } finally {
              isDispatching = false
            }
          }
        },
        enabled = !isLoading && !isDispatching && selectedWorkflow != null,
        modifier = Modifier.testTag("confirm_dispatch_workflow_btn")
      ) {
        Text(if (isDispatching) "Ejecutando…" else "Ejecutar")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isDispatching) { Text("Cancelar") }
    }
  )
}
