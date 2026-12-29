package com.example.ui.detail

import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CreateReactionRequest
import com.example.data.model.CreateRefRequest
import com.example.data.model.GitHubBranch
import com.example.data.model.GitHubIssue
import com.example.data.model.GitHubMilestone
import com.example.data.model.GitHubReaction
import com.example.data.model.GitHubUser
import com.example.data.model.RequestReviewersRequest
import com.example.data.model.UpdateFileRequest
import com.example.data.model.UpdateIssueMetaRequest
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun CreateBranchDialog(
  owner: String,
  repoName: String,
  branches: List<GitHubBranch>,
  defaultSource: String,
  apiService: GitHubApiService,
  onCreated: (String) -> Unit,
  onDismiss: () -> Unit
) {
  var branchName by remember { mutableStateOf("") }
  var sourceBranch by remember { mutableStateOf(defaultSource) }
  var isCreating by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  AlertDialog(
    onDismissRequest = { if (!isCreating) onDismiss() },
    title = { Text(stringResource(R.string.new_branch)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = branchName,
          onValueChange = { branchName = it.replace(" ", "-") },
          label = { Text("Nombre de la nueva rama") },
          placeholder = { Text("feature/mi-cambio") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("new_branch_name_input")
        )
        Text("Crear desde:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          branches.filter { !it.commit?.sha.isNullOrBlank() }.take(12).forEach { b ->
            FilterChip(
              selected = sourceBranch == b.name,
              onClick = { sourceBranch = b.name },
              label = { Text(b.name, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily) }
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
          val clean = branchName.trim().removePrefix("refs/heads/")
          val sha = branches.firstOrNull { it.name == sourceBranch }?.commit?.sha
          if (clean.isEmpty() || sha.isNullOrBlank() || isCreating) {
            if (sha.isNullOrBlank()) error = "No se encontró el SHA de la rama origen."
            return@Button
          }
          isCreating = true
          error = null
          scope.launch {
            try {
              val resp = apiService.createGitRef(
                owner = owner,
                repo = repoName,
                request = CreateRefRequest(ref = "refs/heads/$clean", sha = sha)
              )
              if (resp.isSuccessful) {
                onCreated(clean)
                onDismiss()
              } else {
                error = "No se pudo crear la rama (${resp.code()})"
              }
            } catch (e: Exception) {
              error = GitHubFormatters.errorMessageSpanish(e)
            } finally {
              isCreating = false
            }
          }
        },
        enabled = !isCreating && branchName.isNotBlank(),
        modifier = Modifier.testTag("confirm_create_branch_btn")
      ) {
        Text(if (isCreating) "Creando…" else "Crear rama")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isCreating) { Text("Cancelar") }
    }
  )
}

@Composable
fun CreateFileDialog(
  owner: String,
  repoName: String,
  branch: String,
  initialFolder: String,
  apiService: GitHubApiService,
  onCreated: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val prefix = if (initialFolder.isBlank()) "" else "${initialFolder.trimEnd('/')}/"
  var filePath by remember { mutableStateOf(prefix) }
  var content by remember { mutableStateOf("") }
  var commitMessage by remember { mutableStateOf("") }
  var isCreating by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  AlertDialog(
    onDismissRequest = { if (!isCreating) onDismiss() },
    title = { Text(stringResource(R.string.new_file)) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = filePath,
          onValueChange = { filePath = it },
          label = { Text("Ruta del archivo") },
          placeholder = { Text("docs/notas.md") },
          singleLine = true,
          textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("new_file_path_input")
        )
        OutlinedTextField(
          value = content,
          onValueChange = { content = it },
          label = { Text("Contenido") },
          textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
          minLines = 5,
          maxLines = 10,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("new_file_content_input")
        )
        OutlinedTextField(
          value = commitMessage,
          onValueChange = { commitMessage = it },
          label = { Text("Mensaje del commit") },
          singleLine = true,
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
          val cleanPath = filePath.trim().trimStart('/')
          if (cleanPath.isEmpty() || cleanPath.endsWith("/") || isCreating) {
            error = "Indica un nombre de archivo válido."
            return@Button
          }
          val msg = commitMessage.trim().ifEmpty { "Create $cleanPath" }
          isCreating = true
          error = null
          scope.launch {
            try {
              val encoded = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
              apiService.updateFileContent(
                owner = owner,
                repo = repoName,
                path = cleanPath,
                request = UpdateFileRequest(
                  message = msg,
                  content = encoded,
                  sha = null,
                  branch = branch.takeIf { it.isNotBlank() }
                )
              )
              onCreated(cleanPath)
              onDismiss()
            } catch (e: Exception) {
              error = GitHubFormatters.errorMessageSpanish(e)
            } finally {
              isCreating = false
            }
          }
        },
        enabled = !isCreating && filePath.isNotBlank(),
        modifier = Modifier.testTag("confirm_create_file_btn")
      ) {
        Text(if (isCreating) "Creando…" else "Crear")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isCreating) { Text("Cancelar") }
    }
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditIssueMetaDialog(
  owner: String,
  repoName: String,
  issueNumber: Int,
  currentAssignees: List<GitHubUser>,
  currentMilestone: GitHubMilestone?,
  apiService: GitHubApiService,
  onSaved: (GitHubIssue) -> Unit,
  onDismiss: () -> Unit
) {
  var assignees by remember { mutableStateOf<List<GitHubUser>>(emptyList()) }
  var milestones by remember { mutableStateOf<List<GitHubMilestone>>(emptyList()) }
  var selectedLogins by remember { mutableStateOf(currentAssignees.map { it.login }.toSet()) }
  var selectedMilestone by remember { mutableStateOf(currentMilestone?.number) }
  var isLoading by remember { mutableStateOf(true) }
  var isSaving by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  LaunchedEffect(owner, repoName) {
    isLoading = true
    try {
      assignees = try { apiService.getRepoAssignees(owner, repoName) } catch (_: Exception) { emptyList() }
      milestones = try { apiService.getRepoMilestones(owner, repoName) } catch (_: Exception) { emptyList() }
    } catch (e: Exception) {
      error = GitHubFormatters.errorMessageSpanish(e)
    } finally {
      isLoading = false
    }
  }

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = { Text("Asignados y milestone") },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 100.dp, max = 340.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        if (isLoading) {
          CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        } else {
          Text("Asignados", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          if (assignees.isEmpty()) {
            Text("No hay colaboradores disponibles.", style = MaterialTheme.typography.bodySmall)
          } else {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              assignees.take(24).forEach { user ->
                val selected = selectedLogins.contains(user.login)
                FilterChip(
                  selected = selected,
                  onClick = {
                    selectedLogins = if (selected) selectedLogins - user.login else selectedLogins + user.login
                  },
                  label = { Text("@${user.login}", style = MaterialTheme.typography.labelSmall) }
                )
              }
            }
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text("Milestone", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          if (milestones.isEmpty()) {
            Text("Sin milestones abiertos.", style = MaterialTheme.typography.bodySmall)
          } else {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              FilterChip(
                selected = selectedMilestone == null,
                onClick = { selectedMilestone = null },
                label = { Text("Ninguno", style = MaterialTheme.typography.labelSmall) }
              )
              milestones.forEach { ms ->
                FilterChip(
                  selected = selectedMilestone == ms.number,
                  onClick = { selectedMilestone = ms.number },
                  label = { Text(ms.title, style = MaterialTheme.typography.labelSmall) }
                )
              }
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
              val updated = apiService.updateIssueMeta(
                owner = owner,
                repo = repoName,
                issueNumber = issueNumber,
                request = UpdateIssueMetaRequest(
                  assignees = selectedLogins.toList(),
                  milestone = selectedMilestone
                )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RequestReviewersDialog(
  owner: String,
  repoName: String,
  prNumber: Int,
  apiService: GitHubApiService,
  onRequested: (List<String>) -> Unit,
  onDismiss: () -> Unit
) {
  var candidates by remember { mutableStateOf<List<GitHubUser>>(emptyList()) }
  var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
  var isLoading by remember { mutableStateOf(true) }
  var isSaving by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  LaunchedEffect(owner, repoName) {
    isLoading = true
    try {
      candidates = apiService.getRepoAssignees(owner, repoName)
    } catch (e: Exception) {
      error = GitHubFormatters.errorMessageSpanish(e)
    } finally {
      isLoading = false
    }
  }

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = { Text("Solicitar revisores · PR #$prNumber") },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 100.dp, max = 300.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        when {
          isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
          candidates.isEmpty() -> Text("No hay colaboradores para solicitar revisión.", style = MaterialTheme.typography.bodySmall)
          else -> FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            candidates.take(24).forEach { user ->
              val isSel = selected.contains(user.login)
              FilterChip(
                selected = isSel,
                onClick = { selected = if (isSel) selected - user.login else selected + user.login },
                label = { Text("@${user.login}", style = MaterialTheme.typography.labelSmall) }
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
          if (selected.isEmpty() || isSaving) return@Button
          isSaving = true
          error = null
          scope.launch {
            try {
              val resp = apiService.requestPullReviewers(
                owner = owner,
                repo = repoName,
                pullNumber = prNumber,
                request = RequestReviewersRequest(selected.toList())
              )
              if (resp.isSuccessful) {
                onRequested(selected.toList())
                onDismiss()
              } else {
                error = "No se pudo solicitar revisión (${resp.code()})"
              }
            } catch (e: Exception) {
              error = GitHubFormatters.errorMessageSpanish(e)
            } finally {
              isSaving = false
            }
          }
        },
        enabled = !isLoading && !isSaving && selected.isNotEmpty()
      ) {
        Text(if (isSaving) "Enviando…" else "Solicitar")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancelar") }
    }
  )
}

private val REACTION_OPTIONS = listOf(
  "+1" to "👍",
  "heart" to "❤️",
  "rocket" to "🚀",
  "hooray" to "🎉",
  "eyes" to "👀",
  "laugh" to "😄",
  "-1" to "👎",
  "confused" to "😕"
)

@Composable
fun ReactionBar(
  owner: String,
  repoName: String,
  issueNumber: Int,
  hasToken: Boolean,
  apiService: GitHubApiService,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  var reactions by remember(issueNumber) { mutableStateOf<List<GitHubReaction>>(emptyList()) }
  var isSending by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()

  LaunchedEffect(owner, repoName, issueNumber) {
    try {
      reactions = apiService.getIssueReactions(owner, repoName, issueNumber)
    } catch (_: Exception) { }
  }

  val counts = remember(reactions) {
    reactions.groupingBy { it.content }.eachCount()
  }

  Row(
    modifier = modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    REACTION_OPTIONS.forEach { (key, emoji) ->
      val count = counts[key] ?: 0
      if (hasToken || count > 0) {
        FilterChip(
          selected = count > 0,
          onClick = {
            if (!hasToken || isSending) return@FilterChip
            isSending = true
            scope.launch {
              try {
                val created = apiService.addIssueReaction(
                  owner = owner,
                  repo = repoName,
                  issueNumber = issueNumber,
                  request = CreateReactionRequest(key)
                )
                if (reactions.none { it.id == created.id }) {
                  reactions = reactions + created
                }
                Toast.makeText(context, "$emoji añadida", Toast.LENGTH_SHORT).show()
              } catch (e: Exception) {
                Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
              } finally {
                isSending = false
              }
            }
          },
          label = {
            Text(
              text = if (count > 0) "$emoji $count" else emoji,
              style = MaterialTheme.typography.labelSmall
            )
          }
        )
      }
    }
  }
}
