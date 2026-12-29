package com.example.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AddCollaboratorRequest
import com.example.data.model.CreateCommentRequest
import com.example.data.model.CreateLabelRequest
import com.example.data.model.CreateMilestoneRequest
import com.example.data.model.GitHubIssue
import com.example.data.model.GitHubIssueComment
import com.example.data.model.GitHubLabel
import com.example.data.model.GitHubMilestone
import com.example.data.model.GitHubUser
import com.example.data.model.UpdateIssueContentRequest
import com.example.data.model.UpdateMilestoneRequest
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import kotlinx.coroutines.launch

@Composable
fun EditIssueContentDialog(
  owner: String,
  repoName: String,
  issueNumber: Int,
  initialTitle: String,
  initialBody: String,
  apiService: GitHubApiService,
  onSaved: (GitHubIssue) -> Unit,
  onDismiss: () -> Unit
) {
  var title by remember { mutableStateOf(initialTitle) }
  var body by remember { mutableStateOf(initialBody) }
  var isSaving by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = { Text(stringResource(R.string.edit_issue_pr)) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Título") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("edit_issue_title_input")
        )
        OutlinedTextField(
          value = body,
          onValueChange = { body = it },
          label = { Text("Descripción (Markdown)") },
          minLines = 4,
          maxLines = 8,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("edit_issue_body_input")
        )
        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (title.isBlank() || isSaving) return@Button
          isSaving = true
          error = null
          scope.launch {
            try {
              val updated = apiService.updateIssueContent(
                owner = owner,
                repo = repoName,
                issueNumber = issueNumber,
                request = UpdateIssueContentRequest(title = title.trim(), body = body)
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
        enabled = !isSaving && title.isNotBlank(),
        modifier = Modifier.testTag("save_issue_content_btn")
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
fun EditCommentDialog(
  owner: String,
  repoName: String,
  comment: GitHubIssueComment,
  apiService: GitHubApiService,
  onSaved: (GitHubIssueComment) -> Unit,
  onDismiss: () -> Unit
) {
  var body by remember { mutableStateOf(comment.body) }
  var isSaving by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = { Text(stringResource(R.string.edit_comment)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = body,
          onValueChange = { body = it },
          label = { Text("Comentario (Markdown)") },
          minLines = 3,
          maxLines = 8,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("edit_comment_body_input")
        )
        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (body.isBlank() || isSaving) return@Button
          isSaving = true
          error = null
          scope.launch {
            try {
              val updated = apiService.updateIssueComment(
                owner = owner,
                repo = repoName,
                commentId = comment.id,
                request = CreateCommentRequest(body.trim())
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
        enabled = !isSaving && body.isNotBlank(),
        modifier = Modifier.testTag("save_comment_edit_btn")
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
fun ManageLabelsDialog(
  owner: String,
  repoName: String,
  apiService: GitHubApiService,
  onLabelsChanged: (List<GitHubLabel>) -> Unit,
  onDismiss: () -> Unit
) {
  val presetColors = remember { listOf("d73a4a", "0075ca", "2da44e", "a2eeef", "7057ff", "e4e669") }
  var labels by remember { mutableStateOf<List<GitHubLabel>>(emptyList()) }
  var isLoading by remember { mutableStateOf(true) }
  var newName by remember { mutableStateOf("") }
  var newDesc by remember { mutableStateOf("") }
  var selectedColor by remember { mutableStateOf(presetColors.first()) }
  var isBusy by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  LaunchedEffect(owner, repoName) {
    isLoading = true
    try {
      labels = apiService.getRepoLabels(owner, repoName)
    } catch (e: Exception) {
      error = GitHubFormatters.errorMessageSpanish(e)
    } finally {
      isLoading = false
    }
  }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = { Text(stringResource(R.string.manage_labels)) },
    text = {
      Column(
        modifier = Modifier
          .heightIn(max = 420.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = newName,
          onValueChange = { newName = it },
          label = { Text("Nueva etiqueta") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = newDesc,
          onValueChange = { newDesc = it },
          label = { Text("Descripción (opcional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          presetColors.forEach { hex ->
            val color = GitHubFormatters.parseHexColor(hex, MaterialTheme.colorScheme.primary)
            val isSelected = selectedColor == hex
            Surface(
              onClick = { selectedColor = hex },
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant
              )
            ) {
              Box(
                modifier = Modifier
                  .padding(8.dp)
                  .size(18.dp)
                  .clip(CircleShape)
                  .background(color)
              )
            }
          }
        }
        Button(
          onClick = {
            val name = newName.trim()
            if (name.isEmpty() || isBusy) return@Button
            isBusy = true
            error = null
            scope.launch {
              try {
                val created = apiService.createLabel(
                  owner, repoName,
                  CreateLabelRequest(name, selectedColor, newDesc.trim().takeIf { it.isNotEmpty() })
                )
                labels = labels + created
                onLabelsChanged(labels)
                newName = ""
                newDesc = ""
              } catch (e: Exception) {
                error = GitHubFormatters.errorMessageSpanish(e)
              } finally {
                isBusy = false
              }
            }
          },
          enabled = !isBusy && newName.isNotBlank(),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("create_repo_label_btn")
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Crear etiqueta")
        }

        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (isLoading) {
          CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        } else {
          labels.forEach { label ->
            val color = GitHubFormatters.parseHexColor(label.color, MaterialTheme.colorScheme.primary)
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Surface(
                shape = CircleShape,
                color = color.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, color.copy(alpha = 0.6f))
              ) {
                Text(
                  text = label.name,
                  style = MaterialTheme.typography.labelSmall,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
              }
              Spacer(modifier = Modifier.weight(1f))
              IconButton(
                enabled = !isBusy,
                onClick = {
                  isBusy = true
                  error = null
                  scope.launch {
                    try {
                      val resp = apiService.deleteLabel(owner, repoName, label.name)
                      if (resp.isSuccessful) {
                        labels = labels.filterNot { it.name == label.name }
                        onLabelsChanged(labels)
                      } else {
                        error = "No se pudo borrar (${resp.code()})"
                      }
                    } catch (e: Exception) {
                      error = GitHubFormatters.errorMessageSpanish(e)
                    } finally {
                      isBusy = false
                    }
                  }
                }
              ) {
                Icon(
                  Icons.Default.Delete,
                  contentDescription = "Eliminar etiqueta ${label.name}",
                  modifier = Modifier.size(18.dp),
                  tint = MaterialTheme.colorScheme.error
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Cerrar") }
    }
  )
}

@Composable
fun ManageMilestonesDialog(
  owner: String,
  repoName: String,
  apiService: GitHubApiService,
  onDismiss: () -> Unit
) {
  var milestones by remember { mutableStateOf<List<GitHubMilestone>>(emptyList()) }
  var isLoading by remember { mutableStateOf(true) }
  var newTitle by remember { mutableStateOf("") }
  var newDesc by remember { mutableStateOf("") }
  var isBusy by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  LaunchedEffect(owner, repoName) {
    isLoading = true
    try {
      milestones = apiService.getRepoMilestones(owner, repoName, state = "all")
    } catch (e: Exception) {
      error = GitHubFormatters.errorMessageSpanish(e)
    } finally {
      isLoading = false
    }
  }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = { Text(stringResource(R.string.manage_milestones)) },
    text = {
      Column(
        modifier = Modifier
          .heightIn(max = 420.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = newTitle,
          onValueChange = { newTitle = it },
          label = { Text("Nuevo milestone") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = newDesc,
          onValueChange = { newDesc = it },
          label = { Text("Descripción (opcional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Button(
          onClick = {
            val t = newTitle.trim()
            if (t.isEmpty() || isBusy) return@Button
            isBusy = true
            error = null
            scope.launch {
              try {
                val created = apiService.createMilestone(
                  owner, repoName,
                  CreateMilestoneRequest(t, newDesc.trim().takeIf { it.isNotEmpty() })
                )
                milestones = listOf(created) + milestones
                newTitle = ""
                newDesc = ""
              } catch (e: Exception) {
                error = GitHubFormatters.errorMessageSpanish(e)
              } finally {
                isBusy = false
              }
            }
          },
          enabled = !isBusy && newTitle.isNotBlank(),
          modifier = Modifier.fillMaxWidth()
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Crear milestone")
        }

        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (isLoading) {
          CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        } else if (milestones.isEmpty()) {
          Text("No hay milestones aún.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
          milestones.forEach { m ->
            val isOpen = m.state != "closed"
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (isOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(m.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (isOpen) "Abierto" else "Cerrado", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              OutlinedButton(
                enabled = !isBusy,
                onClick = {
                  val targetState = if (isOpen) "closed" else "open"
                  isBusy = true
                  error = null
                  scope.launch {
                    try {
                      val updated = apiService.updateMilestone(
                        owner, repoName, m.number, UpdateMilestoneRequest(state = targetState)
                      )
                      milestones = milestones.map { if (it.number == updated.number) updated else it }
                    } catch (e: Exception) {
                      error = GitHubFormatters.errorMessageSpanish(e)
                    } finally {
                      isBusy = false
                    }
                  }
                }
              ) {
                Text(if (isOpen) "Cerrar" else "Reabrir", style = MaterialTheme.typography.labelSmall)
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Cerrar") }
    }
  )
}

@Composable
fun CollaboratorsDialog(
  owner: String,
  repoName: String,
  apiService: GitHubApiService,
  onUserClick: (String) -> Unit,
  onDismiss: () -> Unit
) {
  var collaborators by remember { mutableStateOf<List<GitHubUser>>(emptyList()) }
  var isLoading by remember { mutableStateOf(true) }
  var inviteUsername by remember { mutableStateOf("") }
  var permission by remember { mutableStateOf("push") }
  var isInviting by remember { mutableStateOf(false) }
  var statusMsg by remember { mutableStateOf<String?>(null) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  LaunchedEffect(owner, repoName) {
    isLoading = true
    try {
      collaborators = apiService.getRepoCollaborators(owner, repoName)
    } catch (e: Exception) {
      error = GitHubFormatters.errorMessageSpanish(e)
    } finally {
      isLoading = false
    }
  }

  AlertDialog(
    onDismissRequest = { if (!isInviting) onDismiss() },
    title = { Text(stringResource(R.string.collaborators)) },
    text = {
      Column(
        modifier = Modifier
          .heightIn(max = 420.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = inviteUsername,
          onValueChange = { inviteUsername = it.trim() },
          label = { Text("Invitar usuario (@login)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("pull" to "Lectura", "push" to "Escritura", "admin" to "Admin").forEach { (key, label) ->
            FilterChip(
              selected = permission == key,
              onClick = { permission = key },
              label = { Text(label, style = MaterialTheme.typography.labelSmall) }
            )
          }
        }
        Button(
          onClick = {
            val u = inviteUsername.removePrefix("@").trim()
            if (u.isEmpty() || isInviting) return@Button
            isInviting = true
            error = null
            statusMsg = null
            scope.launch {
              try {
                val resp = apiService.addRepoCollaborator(
                  owner, repoName, u, AddCollaboratorRequest(permission)
                )
                if (resp.isSuccessful) {
                  statusMsg = "Invitación enviada a @$u"
                  inviteUsername = ""
                } else {
                  error = "GitHub rechazó la invitación (${resp.code()})"
                }
              } catch (e: Exception) {
                error = GitHubFormatters.errorMessageSpanish(e)
              } finally {
                isInviting = false
              }
            }
          },
          enabled = !isInviting && inviteUsername.isNotBlank(),
          modifier = Modifier.fillMaxWidth()
        ) {
          Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (isInviting) "Enviando…" else "Invitar")
        }

        statusMsg?.let {
          Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        }
        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (isLoading) {
          CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        } else if (collaborators.isEmpty()) {
          Text("No hay colaboradores visibles o faltan permisos.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
          collaborators.forEach { user ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable {
                  onDismiss()
                  onUserClick(user.login)
                }
                .padding(vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              if (!user.avatarUrl.isNullOrEmpty()) {
                AsyncImage(
                  model = user.avatarUrl,
                  contentDescription = user.login,
                  modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
              }
              Text("@${user.login}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Cerrar") }
    }
  )
}
