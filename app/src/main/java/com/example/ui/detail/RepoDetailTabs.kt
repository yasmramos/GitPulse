package com.example.ui.detail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Commit
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ai.AiRepository
import com.example.data.ai.AiUiState
import com.example.data.model.GitHubCommitItem
import com.example.data.model.GitHubRelease
import com.example.data.remote.GitHubApiService
import com.example.data.util.DownloadsHelper
import com.example.data.util.GitHubFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.MarkdownView
import com.example.ui.theme.GithubAmber
import com.example.ui.theme.GithubGreenLight
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun CommitsTabContent(
  branch: String,
  commits: List<GitHubCommitItem>,
  isLoading: Boolean,
  error: String?,
  canCompareBranches: Boolean = false,
  onCompareBranches: () -> Unit = {},
  onCommitClick: (String) -> Unit = {},
  onRetry: () -> Unit
) {
  val context = LocalContext.current
  Column(modifier = Modifier.fillMaxSize()) {
    if (canCompareBranches) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = "Rama: $branch",
          style = MaterialTheme.typography.labelSmall,
          fontFamily = JetBrainsMonoFontFamily,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f)
        )
        OutlinedButton(
          onClick = onCompareBranches,
          modifier = Modifier.testTag("compare_branches_btn")
        ) {
          Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.compare_branches), style = MaterialTheme.typography.labelSmall)
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }

    when {
      isLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
      error != null -> ErrorStateView(message = error, onRetry = onRetry)
      commits.isEmpty() -> EmptyStateView(
        icon = Icons.Default.Commit,
        title = "Sin commits",
        subtitle = "No hay commits recientes en la rama $branch."
      )
      else -> LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        items(commits, key = { it.sha }) { item ->
          val headline = item.commit.message.lineSequence().firstOrNull().orEmpty()
          val shortSha = item.sha.take(7)
          val authorName = item.author?.login ?: item.commit.author?.name ?: "Autor"
          val rel = GitHubFormatters.formatRelativeTime(item.commit.author?.date)

          Card(
            modifier = Modifier
              .fillMaxWidth()
              .clip(MaterialTheme.shapes.medium)
              .clickable { onCommitClick(item.sha) },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              if (!item.author?.avatarUrl.isNullOrEmpty()) {
                AsyncImage(
                  model = item.author?.avatarUrl,
                  contentDescription = authorName,
                  modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                )
              } else {
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  modifier = Modifier.size(32.dp)
                ) {
                  Icon(
                    Icons.Default.Commit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(6.dp)
                  )
                }
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = headline,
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
                  Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer
                  ) {
                    Text(
                      text = shortSha,
                      fontFamily = JetBrainsMonoFontFamily,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                  }
                  Text(
                    text = "$authorName${if (rel.isNotEmpty()) " · $rel" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
              IconButton(
                onClick = {
                  val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                  clip.setPrimaryClip(ClipData.newPlainText("SHA", item.sha))
                  Toast.makeText(context, "SHA $shortSha copiado", Toast.LENGTH_SHORT).show()
                }
              ) {
                Icon(
                  Icons.Default.ContentCopy,
                  contentDescription = "Copiar SHA",
                  modifier = Modifier.size(18.dp),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun ReleasesTabContent(
  releases: List<GitHubRelease>,
  isLoading: Boolean,
  error: String?,
  repoFullName: String = "",
  apiService: GitHubApiService? = null,
  aiRepository: AiRepository? = null,
  canCreateRelease: Boolean = false,
  onCreateReleaseClick: () -> Unit = {},
  onEditRelease: ((GitHubRelease) -> Unit)? = null,
  onDeleteRelease: ((GitHubRelease) -> Unit)? = null,
  onRetry: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var aiSummaries by remember { mutableStateOf<Map<Long, AiUiState>>(emptyMap()) }
  var downloadingAssetId by remember { mutableStateOf<Long?>(null) }

  Column(modifier = Modifier.fillMaxSize()) {
    if (canCreateRelease) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = "Releases (${releases.size})",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(
          onClick = onCreateReleaseClick,
          modifier = Modifier.testTag("open_create_release_btn")
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.new_release), style = MaterialTheme.typography.labelSmall)
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }

    when {
      isLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
      error != null -> ErrorStateView(message = error, onRetry = onRetry)
      releases.isEmpty() -> EmptyStateView(
        icon = Icons.Default.LocalOffer,
        title = "Sin releases publicados",
        subtitle = "Este repositorio aún no tiene versiones etiquetadas."
      )
      else -> LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
      items(releases, key = { it.id }) { release ->
        val relDate = GitHubFormatters.formatRelativeTime(release.publishedAt)
        val summaryState = aiSummaries[release.id] ?: AiUiState.Idle

        Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
              ) {
                Icon(
                  Icons.Default.LocalOffer,
                  contentDescription = null,
                  tint = if (release.isPrerelease) GithubAmber else GithubGreenLight,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = release.name?.takeIf { it.isNotBlank() } ?: release.tagName,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                if (onEditRelease != null) {
                  IconButton(
                    onClick = { onEditRelease(release) },
                    modifier = Modifier.testTag("edit_release_btn_${release.id}")
                  ) {
                    Icon(
                      Icons.Default.Edit,
                      contentDescription = stringResource(R.string.edit_release),
                      modifier = Modifier.size(18.dp)
                    )
                  }
                }
                if (onDeleteRelease != null) {
                  IconButton(
                    onClick = { onDeleteRelease(release) },
                    modifier = Modifier.testTag("delete_release_btn_${release.id}")
                  ) {
                    Icon(
                      Icons.Default.Delete,
                      contentDescription = stringResource(R.string.delete_release),
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                }
                IconButton(
                  onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl)))
                  }
                ) {
                  Icon(
                    Icons.Default.OpenInBrowser,
                    contentDescription = "Abrir release",
                    modifier = Modifier.size(20.dp)
                  )
                }
              }
            }

            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
              ) {
                Text(
                  text = release.tagName,
                  fontFamily = JetBrainsMonoFontFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
              }
              if (release.isPrerelease) {
                Surface(
                  shape = CircleShape,
                  color = GithubAmber.copy(alpha = 0.2f)
                ) {
                  Text(
                    text = "Pre-release",
                    style = MaterialTheme.typography.labelSmall,
                    color = GithubAmber,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                  )
                }
              }
              if (relDate.isNotEmpty()) {
                Text(
                  text = relDate,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }

            if (!release.body.isNullOrBlank() && aiRepository != null) {
              Spacer(modifier = Modifier.height(6.dp))
              TextButton(
                onClick = {
                  if (summaryState is AiUiState.Loading || summaryState is AiUiState.Streaming) return@TextButton
                  scope.launch {
                    aiRepository.summarizeReleaseNotesStream(
                      repoName = repoFullName,
                      tagName = release.tagName,
                      releaseBody = release.body
                    ).collect { st ->
                      aiSummaries = aiSummaries + (release.id to st)
                    }
                  }
                },
                enabled = summaryState !is AiUiState.Loading && summaryState !is AiUiState.Streaming
              ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  if (summaryState is AiUiState.Loading || summaryState is AiUiState.Streaming) "Resumiendo con Gemini…"
                  else stringResource(R.string.summarize_release_ai)
                )
              }

              when (summaryState) {
                is AiUiState.Streaming -> Surface(
                  shape = MaterialTheme.shapes.small,
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  MarkdownView(content = summaryState.text, modifier = Modifier.padding(10.dp))
                }
                is AiUiState.Success -> Surface(
                  shape = MaterialTheme.shapes.small,
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  MarkdownView(content = summaryState.text, modifier = Modifier.padding(10.dp))
                }
                is AiUiState.Error -> Text(
                  summaryState.message,
                  color = MaterialTheme.colorScheme.error,
                  style = MaterialTheme.typography.bodySmall
                )
                else -> Unit
              }
            }

            if (!release.body.isNullOrBlank()) {
              Spacer(modifier = Modifier.height(10.dp))
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
              Spacer(modifier = Modifier.height(10.dp))
              MarkdownView(content = release.body.take(2000))
            }

            if (release.assets.isNotEmpty()) {
              Spacer(modifier = Modifier.height(10.dp))
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = "Archivos (${release.assets.size})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              Spacer(modifier = Modifier.height(4.dp))
              release.assets.take(8).forEach { asset ->
                val isDownloadingThis = downloadingAssetId == asset.id
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .clickable(enabled = downloadingAssetId == null) {
                      if (apiService == null) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(asset.browserDownloadUrl)))
                      } else {
                        downloadingAssetId = asset.id
                        scope.launch {
                          try {
                            val resp = apiService.downloadUrl(asset.browserDownloadUrl)
                            val body = resp.body()
                            if (resp.isSuccessful && body != null) {
                              val mime = if (asset.name.endsWith(".apk", ignoreCase = true)) {
                                "application/vnd.android.package-archive"
                              } else {
                                "application/octet-stream"
                              }
                              val saved = DownloadsHelper.saveToDownloads(context, asset.name, mime, body)
                              Toast.makeText(context, "Guardado en $saved", Toast.LENGTH_LONG).show()
                            } else {
                              Toast.makeText(context, "No se pudo descargar (${resp.code()})", Toast.LENGTH_SHORT).show()
                            }
                          } catch (e: Exception) {
                            Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                          } finally {
                            downloadingAssetId = null
                          }
                        }
                      }
                    }
                    .padding(vertical = 8.dp, horizontal = 4.dp)
                    .testTag("release_asset_${asset.id}"),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  if (isDownloadingThis) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                  } else {
                    Icon(Icons.Default.Download, contentDescription = "Descargar", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                  }
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = asset.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = if (isDownloadingThis) "Descargando…" else GitHubFormatters.formatBytes(asset.size),
                    style = MaterialTheme.typography.labelSmall,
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

