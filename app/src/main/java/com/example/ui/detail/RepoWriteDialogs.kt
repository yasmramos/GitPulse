package com.example.ui.detail

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.example.data.model.CreatePullRequestBody
import com.example.data.model.CreateRepoRequest
import com.example.data.model.GitHubBranch
import com.example.data.model.GitHubLabel
import com.example.data.model.GitHubPullRequestDetail
import com.example.data.model.GitHubRepo
import com.example.data.model.SetLabelsRequest
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import kotlinx.coroutines.launch

@Composable
fun CreatePullRequestDialog(
  owner: String,
  repoName: String,
  branches: List<GitHubBranch>,
  defaultBase: String,
  apiService: GitHubApiService,
  aiRepository: AiRepository,
  onCreated: (GitHubPullRequestDetail) -> Unit,
  onDismiss: () -> Unit
) {
  var baseBranch by remember { mutableStateOf(defaultBase) }
  var headBranch by remember {
    mutableStateOf(branches.firstOrNull { it.name != defaultBase }?.name ?: defaultBase)
  }
  var title by remember { mutableStateOf("") }
  var body by remember { mutableStateOf("") }
  var isDraft by remember { mutableStateOf(false) }
  var isDraftingAi by remember { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text(stringResource(R.string.new_pr)) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text("Rama base (destino)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          branches.take(12).forEach { b ->
            FilterChip(
              selected = baseBranch == b.name,
              onClick = { baseBranch = b.name },
              label = { Text(b.name, style = MaterialTheme.typography.labelSmall) }
            )
          }
        }
        Text("Rama head (cambios)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          branches.take(12).forEach { b ->
            FilterChip(
              selected = headBranch == b.name,
              onClick = { headBranch = b.name },
              label = { Text(b.name, style = MaterialTheme.typography.labelSmall) }
            )
          }
        }
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Título del PR") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("new_pr_title")
        )
        TextButton(
          onClick = {
            if (title.isBlank() || isDraftingAi) return@TextButton
            isDraftingAi = true
            error = null
            scope.launch {
              aiRepository.draftPullRequestBodyStream(
                repoName = "$owner/$repoName",
                prTitle = title.trim(),
                baseBranch = baseBranch,
                headBranch = headBranch,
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
          enabled = title.isNotBlank() && !isDraftingAi && !isSubmitting
        ) {
          Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (isDraftingAi) "Redactando con Gemini…" else stringResource(R.string.draft_with_ai))
        }
        OutlinedTextField(
          value = body,
          onValueChange = { body = it },
          label = { Text("Descripción (Markdown)") },
          minLines = 3,
          maxLines = 6,
          modifier = Modifier.fillMaxWidth()
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Abrir como borrador (Draft)", style = MaterialTheme.typography.bodySmall)
          Switch(checked = isDraft, onCheckedChange = { isDraft = it })
        }
        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (title.isBlank() || headBranch == baseBranch || isSubmitting) {
            if (headBranch == baseBranch) error = "Selecciona dos ramas diferentes."
            return@Button
          }
          isSubmitting = true
          error = null
          scope.launch {
            try {
              val created = apiService.createPullRequest(
                owner = owner,
                repo = repoName,
                request = CreatePullRequestBody(
                  title = title.trim(),
                  body = body.trim().takeIf { it.isNotEmpty() },
                  head = headBranch,
                  base = baseBranch,
                  draft = isDraft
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
        enabled = !isSubmitting && !isDraftingAi && title.isNotBlank() && headBranch != baseBranch,
        modifier = Modifier.testTag("submit_new_pr_btn")
      ) {
        Text(if (isSubmitting) "Creando…" else "Crear PR")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancelar") }
    }
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditLabelsDialog(
  owner: String,
  repoName: String,
  issueNumber: Int,
  currentLabels: List<GitHubLabel>,
  apiService: GitHubApiService,
  onSaved: (List<GitHubLabel>) -> Unit,
  onDismiss: () -> Unit
) {
  var allLabels by remember { mutableStateOf<List<GitHubLabel>>(emptyList()) }
  var selectedNames by remember { mutableStateOf(currentLabels.map { it.name }.toSet()) }
  var isLoading by remember { mutableStateOf(true) }
  var isSaving by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  LaunchedEffect(owner, repoName) {
    isLoading = true
    try {
      allLabels = apiService.getRepoLabels(owner, repoName, perPage = 40)
    } catch (e: Exception) {
      error = GitHubFormatters.errorMessageSpanish(e)
    } finally {
      isLoading = false
    }
  }

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = { Text("Etiquetas · #$issueNumber") },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 100.dp, max = 320.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        when {
          isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
          allLabels.isEmpty() -> Text("Este repositorio no tiene etiquetas.", style = MaterialTheme.typography.bodySmall)
          else -> FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            allLabels.forEach { label ->
              val isSelected = selectedNames.contains(label.name)
              FilterChip(
                selected = isSelected,
                onClick = {
                  selectedNames = if (isSelected) selectedNames - label.name else selectedNames + label.name
                },
                label = { Text(label.name, style = MaterialTheme.typography.labelSmall) }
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
              val updated = apiService.setIssueLabels(
                owner = owner,
                repo = repoName,
                issueNumber = issueNumber,
                request = SetLabelsRequest(selectedNames.toList())
              )
              onSaved(updated)
              onDismiss()
            } catch (e: Exception) {
              error = GitHubFormatters.errorMessageSpanish(e)
            } finally {
              isSaving = false
            }
          }
        },
        enabled = !isLoading && !isSaving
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
fun CreateRepoDialog(
  apiService: GitHubApiService,
  onCreated: (GitHubRepo) -> Unit,
  onDismiss: () -> Unit
) {
  var name by remember { mutableStateOf("") }
  var description by remember { mutableStateOf("") }
  var isPrivate by remember { mutableStateOf(false) }
  var autoInit by remember { mutableStateOf(true) }
  var isCreating by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  AlertDialog(
    onDismissRequest = { if (!isCreating) onDismiss() },
    title = { Text(stringResource(R.string.create_repo)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it.replace(" ", "-") },
          label = { Text("Nombre del repositorio") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("create_repo_name_input")
        )
        OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text("Descripción (opcional)") },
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
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Inicializar con README", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = autoInit, onCheckedChange = { autoInit = it })
        }
        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (name.isBlank() || isCreating) return@Button
          isCreating = true
          error = null
          scope.launch {
            try {
              val created = apiService.createRepo(
                CreateRepoRequest(
                  name = name.trim(),
                  description = description.trim().takeIf { it.isNotEmpty() },
                  isPrivate = isPrivate,
                  autoInit = autoInit
                )
              )
              onCreated(created)
              onDismiss()
            } catch (e: Exception) {
              error = GitHubFormatters.errorMessageSpanish(e)
            } finally {
              isCreating = false
            }
          }
        },
        enabled = !isCreating && name.isNotBlank(),
        modifier = Modifier.testTag("confirm_create_repo_btn")
      ) {
        Text(if (isCreating) "Creando…" else "Crear")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isCreating) { Text("Cancelar") }
    }
  )
}
