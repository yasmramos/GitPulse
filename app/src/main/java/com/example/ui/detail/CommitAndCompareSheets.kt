package com.example.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Commit
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.OpenInBrowser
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
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.AiRepository
import com.example.data.ai.AiUiState
import com.example.data.model.GitHubBranch
import com.example.data.model.GitHubCommitFull
import com.example.data.model.GitHubCompareResponse
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.components.MarkdownView
import com.example.ui.theme.GithubGreenLight
import com.example.ui.theme.GithubRed
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommitDiffSheet(
  owner: String,
  repoName: String,
  sha: String,
  apiService: GitHubApiService,
  aiRepository: AiRepository,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()

  var detail by remember(sha) { mutableStateOf<GitHubCommitFull?>(null) }
  var isLoading by remember(sha) { mutableStateOf(true) }
  var errorMsg by remember(sha) { mutableStateOf<String?>(null) }
  var aiState by remember(sha) { mutableStateOf<AiUiState>(AiUiState.Idle) }

  LaunchedEffect(sha) {
    isLoading = true
    errorMsg = null
    try {
      detail = apiService.getCommitDetail(owner, repoName, sha)
    } catch (e: Exception) {
      errorMsg = GitHubFormatters.errorMessageSpanish(e)
    } finally {
      isLoading = false
    }
  }

  fun explainCommit() {
    val loaded = detail ?: return
    val diffText = buildString {
      loaded.files.take(12).forEach { file ->
        append("Archivo: ${file.filename} (${file.status}, +${file.additions} -${file.deletions})\n")
        file.patch?.take(550)?.let { append(it).append("\n\n") }
      }
    }.ifBlank { "Sin fragmentos de diff." }
    scope.launch {
      aiRepository.explainCommitDiffStream(
        repoName = "$owner/$repoName",
        commitTitle = loaded.commit.message,
        diffSummary = diffText
      ).collect { aiState = it }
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
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(Icons.Default.Commit, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = sha.take(7),
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
              )
            }
          }
          detail?.stats?.let { st ->
            Text("+${st.additions}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = GithubGreenLight)
            Text("-${st.deletions}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = GithubRed)
          }
        }
        detail?.htmlUrl?.let { url ->
          IconButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }) {
            Icon(Icons.Default.OpenInBrowser, contentDescription = "Abrir commit en GitHub")
          }
        }
      }

      when {
        isLoading -> Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(220.dp),
          contentAlignment = Alignment.Center
        ) { CircularProgressIndicator() }

        errorMsg != null -> Text(
          text = errorMsg.orEmpty(),
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.padding(vertical = 24.dp)
        )

        detail != null -> {
          val loaded = detail!!
          Text(
            text = loaded.commit.message,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
          )
          Spacer(modifier = Modifier.height(4.dp))
          val authorName = loaded.author?.login ?: loaded.commit.author?.name ?: "Autor"
          val rel = GitHubFormatters.formatRelativeTime(loaded.commit.author?.date)
          Text(
            text = "$authorName${if (rel.isNotEmpty()) " · $rel" else ""} · ${loaded.files.size} archivos",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Spacer(modifier = Modifier.height(10.dp))

          FilledTonalButton(
            onClick = { explainCommit() },
            enabled = aiState !is AiUiState.Loading && aiState !is AiUiState.Streaming,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("commit_ai_explain_btn")
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              if (aiState is AiUiState.Loading || aiState is AiUiState.Streaming) "Analizando commit con Gemini…"
              else stringResource(R.string.explain_commit_ai)
            )
          }

          when (val st = aiState) {
            AiUiState.Loading -> Row(
              modifier = Modifier.padding(vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
              Text("Leyendo cambios…", style = MaterialTheme.typography.bodySmall)
            }
            is AiUiState.Streaming -> Card(
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
              MarkdownView(content = st.text, modifier = Modifier.padding(12.dp))
            }
            is AiUiState.Success -> Card(
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
              MarkdownView(content = st.text, modifier = Modifier.padding(12.dp))
            }
            is AiUiState.Error -> Text(st.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            AiUiState.Idle -> Unit
          }

          Spacer(modifier = Modifier.height(10.dp))
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          Spacer(modifier = Modifier.height(8.dp))

          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 380.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(loaded.files, key = { it.filename }) { file ->
              DiffFileCard(file = file)
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompareBranchesSheet(
  owner: String,
  repoName: String,
  branches: List<GitHubBranch>,
  defaultBase: String,
  apiService: GitHubApiService,
  onOpenCommit: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var baseBranch by remember { mutableStateOf(defaultBase) }
  var headBranch by remember {
    mutableStateOf(branches.firstOrNull { it.name != defaultBase }?.name ?: defaultBase)
  }
  var result by remember { mutableStateOf<GitHubCompareResponse?>(null) }
  var isLoading by remember { mutableStateOf(false) }
  var errorMsg by remember { mutableStateOf<String?>(null) }
  var selectedTab by remember { mutableIntStateOf(0) }

  LaunchedEffect(baseBranch, headBranch) {
    if (baseBranch == headBranch) {
      result = null
      errorMsg = null
      return@LaunchedEffect
    }
    isLoading = true
    errorMsg = null
    try {
      result = apiService.compareBranches(owner, repoName, "${Uri.encode(baseBranch)}...${Uri.encode(headBranch)}")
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
        .padding(bottom = 24.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.CompareArrows, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text(stringResource(R.string.compare_branches), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        result?.htmlUrl?.let { url ->
          IconButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }) {
            Icon(Icons.Default.OpenInBrowser, contentDescription = "Abrir comparación en GitHub")
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      Text("Base", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        branches.take(15).forEach { b ->
          FilterChip(
            selected = baseBranch == b.name,
            onClick = { baseBranch = b.name },
            label = { Text(b.name, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily) }
          )
        }
      }
      Text("Comparar con (head)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        branches.take(15).forEach { b ->
          FilterChip(
            selected = headBranch == b.name,
            onClick = { headBranch = b.name },
            label = { Text(b.name, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily) }
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
      when {
        baseBranch == headBranch -> Text(
          text = "Elige dos ramas diferentes para ver sus diferencias.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 18.dp)
        )

        isLoading -> Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
          contentAlignment = Alignment.Center
        ) { CircularProgressIndicator() }

        errorMsg != null -> Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)

        result != null -> {
          val cmp = result!!
          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
              Text(
                text = when (cmp.status) {
                  "identical" -> "Ramas idénticas"
                  "ahead" -> "${cmp.aheadBy} commits por delante"
                  "behind" -> "${cmp.behindBy} commits por detrás"
                  "diverged" -> "+${cmp.aheadBy} / -${cmp.behindBy} commits"
                  else -> "${cmp.totalCommits} commits"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
              )
              Spacer(modifier = Modifier.weight(1f))
              Text(
                text = "${cmp.files.size} archivos",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }

          Spacer(modifier = Modifier.height(6.dp))
          SecondaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
              selected = selectedTab == 0,
              onClick = { selectedTab = 0 },
              text = { Text("Archivos (${cmp.files.size})") }
            )
            Tab(
              selected = selectedTab == 1,
              onClick = { selectedTab = 1 },
              text = { Text("Commits (${cmp.commits.size})") }
            )
          }
          Spacer(modifier = Modifier.height(8.dp))

          if (selectedTab == 0) {
            if (cmp.files.isEmpty()) {
              Text("No hay diferencias en archivos.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
              LazyColumn(
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                items(cmp.files, key = { it.filename }) { file ->
                  DiffFileCard(file = file)
                }
              }
            }
          } else {
            LazyColumn(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              items(cmp.commits, key = { it.sha }) { item ->
                Card(
                  onClick = { onOpenCommit(item.sha) },
                  modifier = Modifier.fillMaxWidth(),
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                  Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                      text = item.commit.message.lineSequence().firstOrNull().orEmpty(),
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.Medium,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis
                    )
                    Text(
                      text = "${item.sha.take(7)} · ${item.author?.login ?: item.commit.author?.name ?: "Autor"}",
                      style = MaterialTheme.typography.labelSmall,
                      fontFamily = JetBrainsMonoFontFamily,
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
  }
}
