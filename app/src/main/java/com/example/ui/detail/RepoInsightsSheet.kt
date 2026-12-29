package com.example.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.GitHubCommitActivity
import com.example.data.model.GitHubContributor
import com.example.data.model.GitHubDependabotAlert
import com.example.data.model.GitHubRelease
import com.example.data.model.UpdateReleaseRequest
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.theme.GithubAmber
import com.example.ui.theme.GithubGreenLight
import com.example.ui.theme.GithubRed
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoInsightsSheet(
  owner: String,
  repoName: String,
  hasToken: Boolean,
  apiService: GitHubApiService,
  onUserClick: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var contributors by remember(owner, repoName) { mutableStateOf<List<GitHubContributor>>(emptyList()) }
  var activity by remember(owner, repoName) { mutableStateOf<List<GitHubCommitActivity>>(emptyList()) }
  var alerts by remember(owner, repoName) { mutableStateOf<List<GitHubDependabotAlert>>(emptyList()) }
  var alertsNotice by remember(owner, repoName) { mutableStateOf<String?>(null) }
  var isLoading by remember(owner, repoName) { mutableStateOf(true) }

  LaunchedEffect(owner, repoName) {
    isLoading = true
    try {
      contributors = apiService.getRepoContributors(owner, repoName)
    } catch (_: Exception) { }
    try {
      val resp = apiService.getCommitActivity(owner, repoName)
      if (resp.isSuccessful && resp.body() != null) {
        activity = resp.body().orEmpty()
      }
    } catch (_: Exception) { }
    if (hasToken) {
      try {
        alerts = apiService.getDependabotAlerts(owner, repoName)
      } catch (_: Exception) {
        alertsNotice = "Dependabot no está habilitado o faltan permisos de seguridad en tu PAT."
      }
    } else {
      alertsNotice = "Conecta un PAT con permisos de seguridad para ver alertas de Dependabot."
    }
    isLoading = false
  }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Default.BarChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(
          text = "${stringResource(R.string.repo_insights)} · $repoName",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      if (isLoading) {
        Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      } else {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 460.dp)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          // Commit activity chart (last 16 weeks)
          val recentWeeks = activity.takeLast(16)
          if (recentWeeks.isNotEmpty() && recentWeeks.any { it.total > 0 }) {
            val totalRecent = recentWeeks.sumOf { it.total }
            val maxVal = recentWeeks.maxOf { it.total }.coerceAtLeast(1)
            val barColor = MaterialTheme.colorScheme.primary
            val trackColor = MaterialTheme.colorScheme.surfaceVariant
            Card(
              modifier = Modifier.fillMaxWidth(),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text("Commits (últimas 16 semanas)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                  Text("$totalRecent commits", style = MaterialTheme.typography.labelSmall, color = barColor)
                }
                Canvas(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                ) {
                  val count = recentWeeks.size
                  val gap = 6.dp.toPx()
                  val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4f)
                  recentWeeks.forEachIndexed { index, week ->
                    val x = index * (barWidth + gap)
                    val ratio = week.total.toFloat() / maxVal.toFloat()
                    val h = (size.height * ratio).coerceAtLeast(if (week.total > 0) 6f else 2f)
                    drawRoundRect(
                      color = trackColor,
                      topLeft = Offset(x, 0f),
                      size = Size(barWidth, size.height),
                      cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawRoundRect(
                      color = barColor,
                      topLeft = Offset(x, size.height - h),
                      size = Size(barWidth, h),
                      cornerRadius = CornerRadius(4f, 4f)
                    )
                  }
                }
              }
            }
          }

          // Dependabot Alerts
          Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Security, contentDescription = null, tint = if (alerts.isNotEmpty()) GithubRed else GithubGreenLight, modifier = Modifier.size(18.dp))
                Text("Alertas de seguridad (${alerts.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
              }
              if (alerts.isEmpty()) {
                Text(
                  text = alertsNotice ?: "Sin alertas abiertas de Dependabot.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              } else {
                alerts.take(8).forEach { alert ->
                  val sevColor = when (alert.securityAdvisory?.severity?.lowercase()) {
                    "critical", "high" -> GithubRed
                    "moderate", "medium" -> GithubAmber
                    else -> MaterialTheme.colorScheme.primary
                  }
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(MaterialTheme.shapes.small)
                      .clickable(enabled = !alert.htmlUrl.isNullOrBlank()) {
                        alert.htmlUrl?.let { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }
                      }
                      .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Surface(shape = CircleShape, color = sevColor.copy(alpha = 0.2f)) {
                      Text(
                        text = alert.securityAdvisory?.severity ?: "alert",
                        style = MaterialTheme.typography.labelSmall,
                        color = sevColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                      )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = alert.securityAdvisory?.summary?.ifBlank { null }
                        ?: alert.dependency?.pkg?.name.orEmpty(),
                      style = MaterialTheme.typography.bodySmall,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f)
                    )
                    if (!alert.htmlUrl.isNullOrBlank()) {
                      Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                  }
                }
              }
            }
          }

          // Contributors
          Text("Contribuidores (${contributors.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          if (contributors.isEmpty()) {
            Text("No se encontraron contribuidores.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          } else {
            contributors.take(20).forEach { c ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(MaterialTheme.shapes.small)
                  .clickable {
                    onDismiss()
                    onUserClick(c.login)
                  }
                  .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                if (!c.avatarUrl.isNullOrEmpty()) {
                  AsyncImage(
                    model = c.avatarUrl,
                    contentDescription = c.login,
                    modifier = Modifier
                      .size(28.dp)
                      .clip(CircleShape)
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                }
                Text("@${c.login}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Text("${c.contributions} commits", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun EditReleaseDialog(
  owner: String,
  repoName: String,
  release: GitHubRelease,
  apiService: GitHubApiService,
  onUpdated: (GitHubRelease) -> Unit,
  onDismiss: () -> Unit
) {
  var title by remember { mutableStateOf(release.name.orEmpty()) }
  var body by remember { mutableStateOf(release.body.orEmpty()) }
  var isDraft by remember { mutableStateOf(release.isDraft) }
  var isPrerelease by remember { mutableStateOf(release.isPrerelease) }
  var isSaving by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = { Text("${stringResource(R.string.edit_release)} · ${release.tagName}") },
    text = {
      Column(
        modifier = Modifier
          .heightIn(max = 380.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Título") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = body,
          onValueChange = { body = it },
          label = { Text("Notas (Markdown)") },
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
        enabled = !isSaving,
        onClick = {
          isSaving = true
          error = null
          scope.launch {
            try {
              val updated = apiService.updateRelease(
                owner = owner,
                repo = repoName,
                releaseId = release.id,
                request = UpdateReleaseRequest(
                  name = title.trim(),
                  body = body,
                  draft = isDraft,
                  prerelease = isPrerelease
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
        modifier = Modifier.testTag("save_edit_release_btn")
      ) {
        Text(if (isSaving) "Guardando…" else "Guardar")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancelar") }
    }
  )
}
