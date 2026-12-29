package com.example.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CreatePullReviewRequest
import com.example.data.model.MergePullRequest
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import kotlinx.coroutines.launch

@Composable
fun SubmitPrReviewDialog(
  owner: String,
  repoName: String,
  prNumber: Int,
  apiService: GitHubApiService,
  onSubmitted: (String) -> Unit,
  onDismiss: () -> Unit
) {
  var event by remember { mutableStateOf("APPROVE") }
  var body by remember { mutableStateOf("") }
  var isSubmitting by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text("Enviar revisión · PR #$prNumber") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          FilterChip(
            selected = event == "APPROVE",
            onClick = { event = "APPROVE" },
            label = { Text("Aprobar") }
          )
          FilterChip(
            selected = event == "REQUEST_CHANGES",
            onClick = { event = "REQUEST_CHANGES" },
            label = { Text("Cambios") }
          )
          FilterChip(
            selected = event == "COMMENT",
            onClick = { event = "COMMENT" },
            label = { Text("Comentar") }
          )
        }
        OutlinedTextField(
          value = body,
          onValueChange = { body = it },
          label = {
            Text(if (event == "APPROVE") "Comentario (opcional)" else "Comentario de revisión")
          },
          minLines = 3,
          maxLines = 6,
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
          if (isSubmitting) return@Button
          if (event != "APPROVE" && body.isBlank()) {
            error = "Escribe un comentario para enviar esta revisión."
            return@Button
          }
          isSubmitting = true
          error = null
          scope.launch {
            try {
              val resp = apiService.createPullReview(
                owner = owner,
                repo = repoName,
                pullNumber = prNumber,
                request = CreatePullReviewRequest(body = body.trim(), event = event)
              )
              if (resp.isSuccessful) {
                onSubmitted(event)
                onDismiss()
              } else {
                error = "No se pudo enviar la revisión (${resp.code()})."
              }
            } catch (e: Exception) {
              error = GitHubFormatters.errorMessageSpanish(e)
            } finally {
              isSubmitting = false
            }
          }
        },
        enabled = !isSubmitting,
        modifier = Modifier.testTag("submit_pr_review_btn")
      ) {
        Text(if (isSubmitting) "Enviando…" else "Enviar")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancelar") }
    }
  )
}

@Composable
fun MergePullRequestDialog(
  owner: String,
  repoName: String,
  prNumber: Int,
  defaultTitle: String,
  apiService: GitHubApiService,
  onMerged: (String) -> Unit,
  onDismiss: () -> Unit
) {
  var method by remember { mutableStateOf("squash") }
  var commitTitle by remember { mutableStateOf("$defaultTitle (#$prNumber)") }
  var isMerging by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  AlertDialog(
    onDismissRequest = { if (!isMerging) onDismiss() },
    title = { Text("Mergear PR #$prNumber") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          FilterChip(selected = method == "merge", onClick = { method = "merge" }, label = { Text("Merge") })
          FilterChip(selected = method == "squash", onClick = { method = "squash" }, label = { Text("Squash") })
          FilterChip(selected = method == "rebase", onClick = { method = "rebase" }, label = { Text("Rebase") })
        }
        if (method != "rebase") {
          OutlinedTextField(
            value = commitTitle,
            onValueChange = { commitTitle = it },
            label = { Text("Título del commit") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }
        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (isMerging) return@Button
          isMerging = true
          error = null
          scope.launch {
            try {
              val result = apiService.mergePullRequest(
                owner = owner,
                repo = repoName,
                pullNumber = prNumber,
                request = MergePullRequest(
                  commitTitle = commitTitle.trim().takeIf { method != "rebase" && it.isNotEmpty() },
                  mergeMethod = method
                )
              )
              if (result.merged) {
                onMerged(result.message ?: "PR mergeado")
                onDismiss()
              } else {
                error = result.message ?: "No se pudo mergear este PR."
              }
            } catch (e: Exception) {
              error = GitHubFormatters.errorMessageSpanish(e)
            } finally {
              isMerging = false
            }
          }
        },
        enabled = !isMerging,
        modifier = Modifier.testTag("confirm_pr_merge_btn")
      ) {
        Text(if (isMerging) "Mergeando…" else "Confirmar merge")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isMerging) { Text("Cancelar") }
    }
  )
}
