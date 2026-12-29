package com.example.ui.detail

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.AiRepository
import com.example.data.ai.AiUiState
import com.example.data.model.GitHubActionArtifact
import com.example.data.model.GitHubBranch
import com.example.data.model.GitHubWorkflowJob
import com.example.data.model.GitHubWorkflowRun
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import java.io.File
import java.io.FileOutputStream
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.MarkdownView
import com.example.ui.theme.GithubAmber
import com.example.ui.theme.GithubGreenLight
import com.example.ui.theme.GithubRed
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ActionsFilter(val label: String) {
  ALL("Todos"),
  SUCCESS("Éxito"),
  FAILURE("Fallos"),
  RUNNING("En curso")
}

@Composable
fun ActionsTabContent(
  owner: String,
  repoName: String,
  runs: List<GitHubWorkflowRun>,
  branches: List<GitHubBranch> = emptyList(),
  defaultBranch: String = "main",
  isLoading: Boolean,
  error: String?,
  hasToken: Boolean,
  apiService: GitHubApiService,
  aiRepository: AiRepository,
  onRetry: () -> Unit
) {
  val context = LocalContext.current
  var selectedFilter by remember { mutableStateOf(ActionsFilter.ALL) }
  var selectedRun by remember { mutableStateOf<GitHubWorkflowRun?>(null) }
  var showDispatchDialog by remember { mutableStateOf(false) }

  val filtered = remember(runs, selectedFilter) {
    when (selectedFilter) {
      ActionsFilter.ALL -> runs
      ActionsFilter.SUCCESS -> runs.filter { it.conclusion == "success" }
      ActionsFilter.FAILURE -> runs.filter { it.conclusion == "failure" || it.conclusion == "timed_out" || it.conclusion == "cancelled" }
      ActionsFilter.RUNNING -> runs.filter { it.status != "completed" }
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      ActionsFilter.entries.forEach { filter ->
        FilterChip(
          selected = selectedFilter == filter,
          onClick = { selectedFilter = filter },
          label = { Text(filter.label) },
          modifier = Modifier.testTag("actions_filter_${filter.name.lowercase()}")
        )
      }
      if (hasToken && branches.isNotEmpty()) {
        OutlinedButton(
          onClick = { showDispatchDialog = true },
          modifier = Modifier.testTag("open_dispatch_workflow_btn")
        ) {
          Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(stringResource(R.string.dispatch_workflow), style = MaterialTheme.typography.labelSmall)
        }
      }
    }

    when {
      isLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
      error != null -> ErrorStateView(message = error, onRetry = onRetry)
      filtered.isEmpty() -> EmptyStateView(
        icon = Icons.Default.PlayCircleOutline,
        title = "Sin ejecuciones",
        subtitle = if (runs.isEmpty()) "Este repositorio no tiene ejecuciones recientes de GitHub Actions." else "Ninguna ejecución coincide con el filtro."
      )
      else -> LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        items(filtered, key = { it.id }) { run ->
          val (icon, tint, statusLabel) = workflowStatusVisual(run.status, run.conclusion)
          val rel = GitHubFormatters.formatRelativeTime(run.updatedAt ?: run.createdAt)
          Card(
            modifier = Modifier
              .fillMaxWidth()
              .clip(MaterialTheme.shapes.medium)
              .clickable { selectedRun = run },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(icon, contentDescription = statusLabel, tint = tint, modifier = Modifier.size(22.dp))
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = run.displayTitle?.takeIf { it.isNotBlank() } ?: run.name ?: "Workflow #${run.runNumber}",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Text(
                    text = "${run.name ?: "Action"} #${run.runNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  run.headBranch?.let { branch ->
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                      Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.size(10.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(branch, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1)
                      }
                    }
                  }
                }
                if (rel.isNotEmpty() || !run.headSha.isNullOrBlank()) {
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = listOfNotNull(
                      run.headSha?.take(7),
                      run.event,
                      rel.takeIf { it.isNotEmpty() }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  selectedRun?.let { run ->
    WorkflowRunDetailSheet(
      owner = owner,
      repoName = repoName,
      run = run,
      apiService = apiService,
      aiRepository = aiRepository,
      hasToken = hasToken,
      onRerunTriggered = { onRetry() },
      onDismiss = { selectedRun = null }
    )
  }

  if (showDispatchDialog) {
    DispatchWorkflowDialog(
      owner = owner,
      repoName = repoName,
      branches = branches,
      defaultBranch = defaultBranch,
      apiService = apiService,
      onDispatched = { name ->
        Toast.makeText(context, "Workflow \"$name\" lanzado", Toast.LENGTH_SHORT).show()
        onRetry()
      },
      onDismiss = { showDispatchDialog = false }
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkflowRunDetailSheet(
  owner: String,
  repoName: String,
  run: GitHubWorkflowRun,
  apiService: GitHubApiService,
  aiRepository: AiRepository,
  hasToken: Boolean,
  onRerunTriggered: () -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()

  var jobs by remember(run.id) { mutableStateOf<List<GitHubWorkflowJob>>(emptyList()) }
  var artifacts by remember(run.id) { mutableStateOf<List<GitHubActionArtifact>>(emptyList()) }
  var downloadingArtifactId by remember(run.id) { mutableStateOf<Long?>(null) }
  var isLoading by remember(run.id) { mutableStateOf(true) }
  var errorMsg by remember(run.id) { mutableStateOf<String?>(null) }
  var isRerunning by remember(run.id) { mutableStateOf(false) }
  var isCancelling by remember(run.id) { mutableStateOf(false) }
  var aiState by remember(run.id) { mutableStateOf<AiUiState>(AiUiState.Idle) }
  var logJob by remember(run.id) { mutableStateOf<GitHubWorkflowJob?>(null) }

  val isFailed = run.conclusion == "failure" || run.conclusion == "timed_out"
  val isRunning = run.status != "completed"

  LaunchedEffect(run.id) {
    isLoading = true
    errorMsg = null
    try {
      jobs = apiService.getWorkflowRunJobs(owner, repoName, run.id).jobs
      artifacts = try {
        apiService.getWorkflowRunArtifacts(owner, repoName, run.id).artifacts
      } catch (_: Exception) {
        emptyList()
      }
    } catch (e: Exception) {
      errorMsg = GitHubFormatters.errorMessageSpanish(e)
    } finally {
      isLoading = false
    }
  }

  fun diagnoseWithAi() {
    val summary = buildString {
      jobs.forEach { job ->
        append("Job: ${job.name} (status=${job.status}, conclusion=${job.conclusion})\n")
        job.steps.filter { it.conclusion == "failure" || it.conclusion == "timed_out" || job.conclusion == "failure" }
          .take(15)
          .forEach { step ->
            append("  - Paso ${step.number}: ${step.name} [${step.conclusion ?: step.status}]\n")
          }
      }
    }.ifBlank { "Workflow #${run.runNumber} terminó con ${run.conclusion ?: run.status}." }

    scope.launch {
      aiRepository.diagnoseWorkflowFailureStream(
        repoName = "$owner/$repoName",
        workflowName = run.name ?: run.displayTitle ?: "Workflow",
        branch = run.headBranch,
        failedJobsSummary = summary
      ).collect { aiState = it }
    }
  }

  fun rerunFailed() {
    if (isRerunning) return
    isRerunning = true
    scope.launch {
      try {
        val resp = apiService.rerunFailedJobs(owner, repoName, run.id)
        if (resp.isSuccessful) {
          Toast.makeText(context, "Re-ejecución solicitada en GitHub", Toast.LENGTH_SHORT).show()
          onRerunTriggered()
        } else {
          Toast.makeText(context, "No se pudo re-ejecutar (${resp.code()})", Toast.LENGTH_SHORT).show()
        }
      } catch (e: Exception) {
        Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
      } finally {
        isRerunning = false
      }
    }
  }

  fun cancelRun() {
    if (isCancelling) return
    isCancelling = true
    scope.launch {
      try {
        val resp = apiService.cancelWorkflowRun(owner, repoName, run.id)
        if (resp.isSuccessful) {
          Toast.makeText(context, "Cancelación solicitada en GitHub", Toast.LENGTH_SHORT).show()
          onRerunTriggered()
        } else {
          Toast.makeText(context, "No se pudo cancelar (${resp.code()})", Toast.LENGTH_SHORT).show()
        }
      } catch (e: Exception) {
        Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
      } finally {
        isCancelling = false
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
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        val (icon, tint, label) = workflowStatusVisual(run.status, run.conclusion)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text(
              text = run.name ?: "Workflow #${run.runNumber}",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = "$label · #${run.runNumber} · ${run.headBranch ?: ""}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
        IconButton(
          onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(run.htmlUrl))) }
        ) {
          Icon(Icons.Default.OpenInBrowser, contentDescription = "Abrir logs en GitHub")
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        if (isFailed) {
          FilledTonalButton(
            onClick = { diagnoseWithAi() },
            enabled = aiState !is AiUiState.Loading && aiState !is AiUiState.Streaming,
            modifier = Modifier
              .weight(1f)
              .testTag("actions_ai_diagnose_btn")
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.ai_diagnose_run), maxLines = 1)
          }
        }
        if (hasToken && isFailed) {
          OutlinedButton(
            onClick = { rerunFailed() },
            enabled = !isRerunning,
            modifier = Modifier.testTag("actions_rerun_btn")
          ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.rerun_failed), maxLines = 1)
          }
        }
        if (hasToken && isRunning) {
          OutlinedButton(
            onClick = { cancelRun() },
            enabled = !isCancelling,
            modifier = Modifier
              .weight(1f)
              .testTag("actions_cancel_run_btn")
          ) {
            Icon(Icons.Default.StopCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = GithubRed)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.cancel_run), color = GithubRed, maxLines = 1)
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 160.dp, max = 420.dp)
          .verticalScroll(rememberScrollState())
          .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        when (val st = aiState) {
          AiUiState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Diagnosticando fallo con Gemini…", style = MaterialTheme.typography.bodySmall)
          }
          is AiUiState.Streaming -> Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
          ) {
            MarkdownView(content = st.text, modifier = Modifier.padding(12.dp))
          }
          is AiUiState.Success -> Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
          ) {
            MarkdownView(content = st.text, modifier = Modifier.padding(12.dp))
          }
          is AiUiState.Error -> Text(st.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
          AiUiState.Idle -> Unit
        }

        if (artifacts.isNotEmpty()) {
          Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.FolderZip, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "${stringResource(R.string.workflow_artifacts)} (${artifacts.size})",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold
                )
              }
              artifacts.forEach { artifact ->
                val isBusy = downloadingArtifactId == artifact.id
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = artifact.name,
                      style = MaterialTheme.typography.bodySmall,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    Text(
                      text = buildString {
                        append(GitHubFormatters.formatBytes(artifact.sizeInBytes))
                        if (artifact.expired) append(" · Expirado")
                      },
                      style = MaterialTheme.typography.labelSmall,
                      color = if (artifact.expired) GithubRed else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                  if (hasToken && !artifact.expired) {
                    OutlinedButton(
                      enabled = downloadingArtifactId == null,
                      onClick = {
                        downloadingArtifactId = artifact.id
                        scope.launch {
                          try {
                            val savedLabel = downloadArtifactZipToDownloads(
                              context = context,
                              apiService = apiService,
                              owner = owner,
                              repoName = repoName,
                              artifact = artifact
                            )
                            Toast.makeText(context, "Guardado: $savedLabel", Toast.LENGTH_LONG).show()
                          } catch (e: Exception) {
                            Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                          } finally {
                            downloadingArtifactId = null
                          }
                        }
                      },
                      modifier = Modifier.testTag("download_artifact_btn_${artifact.id}")
                    ) {
                      if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                      } else {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                      }
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(if (isBusy) "Bajando…" else stringResource(R.string.download_artifact), style = MaterialTheme.typography.labelSmall)
                    }
                  }
                }
              }
              if (!hasToken) {
                Text(
                  text = "Conecta un PAT en Ajustes para descargar los ZIPs de pruebas.",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }

        when {
          isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
          errorMsg != null -> Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
          jobs.isEmpty() -> Text("No hay jobs disponibles para esta ejecución.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
          else -> jobs.forEach { job ->
            val (jIcon, jTint, jLabel) = workflowStatusVisual(job.status, job.conclusion)
            Card(
              modifier = Modifier.fillMaxWidth(),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(jIcon, contentDescription = jLabel, tint = jTint, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(job.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                  if (hasToken) {
                    IconButton(
                      onClick = { logJob = job },
                      modifier = Modifier.testTag("view_job_log_btn_${job.id}")
                    ) {
                      Icon(
                        Icons.Default.Terminal,
                        contentDescription = stringResource(R.string.view_job_log),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                      )
                    }
                  }
                  if (!job.htmlUrl.isNullOrBlank()) {
                    IconButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(job.htmlUrl))) }) {
                      Icon(Icons.Default.OpenInBrowser, contentDescription = "Ver job", modifier = Modifier.size(18.dp))
                    }
                  }
                }
                job.steps.forEach { step ->
                  val (sIcon, sTint, _) = workflowStatusVisual(step.status, step.conclusion)
                  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp)) {
                    Icon(sIcon, contentDescription = null, tint = sTint, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = step.name,
                      style = MaterialTheme.typography.bodySmall,
                      color = if (step.conclusion == "failure") GithubRed else MaterialTheme.colorScheme.onSurface,
                      maxLines = 2,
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
  }

  logJob?.let { targetJob ->
    JobLogSheet(
      owner = owner,
      repoName = repoName,
      job = targetJob,
      apiService = apiService,
      aiRepository = aiRepository,
      onDismiss = { logJob = null }
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JobLogSheet(
  owner: String,
  repoName: String,
  job: GitHubWorkflowJob,
  apiService: GitHubApiService,
  aiRepository: AiRepository,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  var logText by remember(job.id) { mutableStateOf<String?>(null) }
  var isLoading by remember(job.id) { mutableStateOf(true) }
  var errorMsg by remember(job.id) { mutableStateOf<String?>(null) }
  var aiState by remember(job.id) { mutableStateOf<AiUiState>(AiUiState.Idle) }

  LaunchedEffect(job.id) {
    isLoading = true
    errorMsg = null
    try {
      val resp = apiService.getWorkflowJobLogs(owner, repoName, job.id)
      if (resp.isSuccessful) {
        val tail = withContext(Dispatchers.IO) {
          val raw = resp.body()?.string().orEmpty()
          val lines = raw.lines()
          if (lines.size > 220) lines.takeLast(220).joinToString("\n") else raw
        }
        logText = tail.ifBlank { "El log está vacío." }
      } else {
        errorMsg = "No se pudo descargar el log (${resp.code()})."
      }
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
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Text(
        text = "Log: ${job.name}",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      if (!logText.isNullOrBlank()) {
        FilledTonalButton(
          onClick = {
            scope.launch {
              aiRepository.diagnoseActionLogStream(
                repoName = "$owner/$repoName",
                jobName = job.name,
                logTail = logText.orEmpty()
              ).collect { aiState = it }
            }
          },
          enabled = aiState !is AiUiState.Loading && aiState !is AiUiState.Streaming,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("diagnose_job_log_ai_btn")
        ) {
          Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            if (aiState is AiUiState.Loading || aiState is AiUiState.Streaming) "Analizando log con Gemini…"
            else "Diagnosticar log con IA"
          )
        }
      }

      when (val st = aiState) {
        is AiUiState.Streaming -> Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
        ) {
          MarkdownView(content = st.text, modifier = Modifier.padding(10.dp).heightIn(max = 180.dp).verticalScroll(rememberScrollState()))
        }
        is AiUiState.Success -> Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
        ) {
          MarkdownView(content = st.text, modifier = Modifier.padding(10.dp).heightIn(max = 180.dp).verticalScroll(rememberScrollState()))
        }
        is AiUiState.Error -> Text(st.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        else -> Unit
      }

      when {
        isLoading -> Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
        errorMsg != null -> Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        else -> Box(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 160.dp, max = 380.dp)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
            .verticalScroll(rememberScrollState())
            .horizontalScroll(rememberScrollState())
            .padding(10.dp)
        ) {
          Text(
            text = logText.orEmpty(),
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
          )
        }
      }
    }
  }
}

private fun workflowStatusVisual(status: String, conclusion: String?): Triple<androidx.compose.ui.graphics.vector.ImageVector, Color, String> =
  when {
    status != "completed" -> Triple(Icons.Default.Schedule, GithubAmber, "En curso")
    conclusion == "success" -> Triple(Icons.Default.CheckCircle, GithubGreenLight, "Éxito")
    conclusion == "failure" || conclusion == "timed_out" -> Triple(Icons.Default.Cancel, GithubRed, "Fallo")
    conclusion == "cancelled" -> Triple(Icons.Default.Cancel, GithubAmber, "Cancelado")
    else -> Triple(Icons.Default.Schedule, GithubAmber, conclusion ?: status)
  }

private suspend fun downloadArtifactZipToDownloads(
  context: Context,
  apiService: GitHubApiService,
  owner: String,
  repoName: String,
  artifact: GitHubActionArtifact
): String = withContext(Dispatchers.IO) {
  val resp = apiService.downloadWorkflowArtifactZip(owner, repoName, artifact.id)
  if (!resp.isSuccessful || resp.body() == null) {
    throw IllegalStateException("Error HTTP ${resp.code()} al descargar artifact")
  }
  val safeName = artifact.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
  val fileName = "$safeName.zip"
  val body = resp.body()!!

  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
    val values = ContentValues().apply {
      put(MediaStore.Downloads.DISPLAY_NAME, fileName)
      put(MediaStore.Downloads.MIME_TYPE, "application/zip")
      put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/GitPulse")
      put(MediaStore.Downloads.IS_PENDING, 1)
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
      ?: throw IllegalStateException("No se pudo crear archivo en Descargas")
    resolver.openOutputStream(uri)?.use { out ->
      body.byteStream().use { input -> input.copyTo(out) }
    }
    values.clear()
    values.put(MediaStore.Downloads.IS_PENDING, 0)
    resolver.update(uri, values, null, null)
    "Descargas/GitPulse/$fileName"
  } else {
    val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
    if (!dir.exists()) dir.mkdirs()
    val dest = File(dir, fileName)
    FileOutputStream(dest).use { out ->
      body.byteStream().use { input -> input.copyTo(out) }
    }
    dest.name
  }
}

