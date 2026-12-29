package com.example.ui.home

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ViewKanban
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.GitHubDiscussion
import com.example.data.model.GitHubOrg
import com.example.data.model.GitHubProjectV2
import com.example.data.model.GraphQLRequest
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.theme.GithubGreenLight
import com.example.ui.theme.GithubPurple
import com.example.ui.theme.GithubRed
import kotlinx.coroutines.launch

private enum class DiscussionScope(val label: String) {
  CREATED("Creados"),
  INVOLVES("Participación")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyWorkDiscussionsSheet(
  apiService: GitHubApiService,
  onOpenRepo: (String, String) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()

  var discussionScope by remember { mutableStateOf(DiscussionScope.CREATED) }
  var discussions by remember { mutableStateOf<List<GitHubDiscussion>>(emptyList()) }
  var isLoading by remember { mutableStateOf(true) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  fun load() {
    isLoading = true
    errorMsg = null
    scope.launch {
      try {
        val query = if (discussionScope == DiscussionScope.CREATED) {
          """
            query {
              viewer {
                repositoryDiscussions(first: 25, orderBy: {field: UPDATED_AT, direction: DESC}) {
                  totalCount
                  nodes {
                    id number title url createdAt updatedAt isAnswered
                    comments { totalCount }
                    category { name }
                    repository { nameWithOwner }
                    author { login avatarUrl }
                  }
                }
              }
            }
          """.trimIndent()
        } else {
          """
            query {
              search(query: "involves:@me", type: DISCUSSION, first: 25) {
                discussionCount
                nodes {
                  ... on Discussion {
                    id number title url createdAt updatedAt isAnswered
                    comments { totalCount }
                    category { name }
                    repository { nameWithOwner }
                    author { login avatarUrl }
                  }
                }
              }
            }
          """.trimIndent()
        }
        val response = apiService.executeGraphQL(GraphQLRequest(query))
        val err = response.errors?.firstOrNull()?.message
        if (!err.isNullOrBlank() && response.data == null) {
          errorMsg = err
        } else {
          discussions = if (discussionScope == DiscussionScope.CREATED) {
            response.data?.viewer?.repositoryDiscussions?.nodes.orEmpty().filterNotNull()
          } else {
            response.data?.search?.nodes.orEmpty().filterNotNull().filter { it.title.isNotBlank() }
          }
        }
      } catch (e: Exception) {
        errorMsg = GitHubFormatters.errorMessageSpanish(e)
      } finally {
        isLoading = false
      }
    }
  }

  LaunchedEffect(discussionScope) { load() }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 20.dp)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(Icons.Default.Forum, contentDescription = null, tint = GithubPurple)
        Text("Debates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        DiscussionScope.entries.forEach { sc ->
          FilterChip(
            selected = discussionScope == sc,
            onClick = { discussionScope = sc },
            label = { Text(sc.label) }
          )
        }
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
          discussions.isEmpty() -> EmptyStateView(
            icon = Icons.Default.Forum,
            title = "Sin debates",
            subtitle = "No encontramos debates en GitHub para esta vista.",
            modifier = Modifier.align(Alignment.Center)
          )
          else -> LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(discussions, key = { it.id ?: "${it.repository?.nameWithOwner}-${it.number}" }) { d ->
              Card(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(MaterialTheme.shapes.medium)
                  .clickable(enabled = !d.url.isNullOrBlank()) {
                    d.url?.let { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }
                  },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
              ) {
                Column(modifier = Modifier.padding(12.dp)) {
                  Row(verticalAlignment = Alignment.Top) {
                    Icon(
                      imageVector = if (d.isAnswered) Icons.Default.CheckCircle else Icons.Default.Forum,
                      contentDescription = null,
                      tint = if (d.isAnswered) GithubGreenLight else GithubPurple,
                      modifier = Modifier.padding(top = 2.dp).size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      d.repository?.nameWithOwner?.let { full ->
                        Text(
                          text = "$full #${d.number}",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                      }
                      Spacer(modifier = Modifier.height(2.dp))
                      Text(
                        text = d.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                      )
                      Spacer(modifier = Modifier.height(6.dp))
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                      ) {
                        d.category?.name?.takeIf { it.isNotBlank() }?.let { cat ->
                          Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                            Text(
                              text = cat,
                              style = MaterialTheme.typography.labelSmall,
                              color = MaterialTheme.colorScheme.onPrimaryContainer,
                              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                          }
                        }
                        if (d.isAnswered) {
                          Surface(shape = CircleShape, color = GithubGreenLight.copy(alpha = 0.2f)) {
                            Text(
                              text = "Respondido",
                              style = MaterialTheme.typography.labelSmall,
                              color = GithubGreenLight,
                              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                          }
                        }
                        val rel = GitHubFormatters.formatRelativeTime(d.updatedAt ?: d.createdAt)
                        if (rel.isNotEmpty()) {
                          Text(rel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val count = d.comments?.totalCount ?: 0
                        if (count > 0) {
                          Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(count.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                          }
                        }
                      }
                    }
                  }
                  d.repository?.nameWithOwner?.let { fullName ->
                    val parts = fullName.split("/", limit = 2)
                    if (parts.size == 2) {
                      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                          onClick = {
                            onDismiss()
                            onOpenRepo(parts[0], parts[1])
                          }
                        ) { Text("Ir al repo", style = MaterialTheme.typography.labelSmall) }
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
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyWorkProjectsSheet(
  apiService: GitHubApiService,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()

  var showClosed by remember { mutableStateOf(false) }
  var projects by remember { mutableStateOf<List<GitHubProjectV2>>(emptyList()) }
  var isLoading by remember { mutableStateOf(true) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  fun load() {
    isLoading = true
    errorMsg = null
    scope.launch {
      try {
        val query = """
          query {
            viewer {
              projectsV2(first: 25, orderBy: {field: UPDATED_AT, direction: DESC}) {
                totalCount
                nodes {
                  id number title url shortDescription closed public updatedAt
                  items { totalCount }
                }
              }
            }
          }
        """.trimIndent()
        val response = apiService.executeGraphQL(GraphQLRequest(query))
        val err = response.errors?.firstOrNull()?.message
        if (!err.isNullOrBlank() && response.data?.viewer?.projectsV2 == null) {
          errorMsg = if (err.contains("read:project", ignoreCase = true) || err.contains("scope", ignoreCase = true)) {
            "Tu token de GitHub necesita el permiso 'read:project' para listar Proyectos v2."
          } else err
        } else {
          projects = response.data?.viewer?.projectsV2?.nodes.orEmpty().filterNotNull()
        }
      } catch (e: Exception) {
        errorMsg = GitHubFormatters.errorMessageSpanish(e)
      } finally {
        isLoading = false
      }
    }
  }

  LaunchedEffect(Unit) { load() }

  val filtered = remember(projects, showClosed) {
    if (showClosed) projects else projects.filter { !it.closed }
  }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 20.dp)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(Icons.Default.ViewKanban, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text("Proyectos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        FilterChip(
          selected = !showClosed,
          onClick = { showClosed = false },
          label = { Text("Abiertos") }
        )
        FilterChip(
          selected = showClosed,
          onClick = { showClosed = true },
          label = { Text("Todos") }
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
          filtered.isEmpty() -> EmptyStateView(
            icon = Icons.Default.ViewKanban,
            title = "Sin proyectos",
            subtitle = "No hay proyectos ${if (showClosed) "" else "abiertos "}asociados a tu usuario.",
            modifier = Modifier.align(Alignment.Center)
          )
          else -> LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(filtered, key = { it.id ?: it.number.toString() }) { project ->
              Card(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(MaterialTheme.shapes.medium)
                  .clickable(enabled = !project.url.isNullOrBlank()) {
                    project.url?.let { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }
                  },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(
                    Icons.Default.ViewKanban,
                    contentDescription = null,
                    tint = if (project.closed) GithubRed else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                  )
                  Spacer(modifier = Modifier.width(12.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      Text(
                        text = project.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                      )
                      Icon(
                        imageVector = if (project.isPublic) Icons.Default.Public else Icons.Default.Lock,
                        contentDescription = if (project.isPublic) "Público" else "Privado",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                      )
                    }
                    if (!project.shortDescription.isNullOrBlank()) {
                      Spacer(modifier = Modifier.height(2.dp))
                      Text(
                        text = project.shortDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                      )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val rel = GitHubFormatters.formatRelativeTime(project.updatedAt)
                    val itemCount = project.items?.totalCount ?: 0
                    Text(
                      text = "#${project.number} · $itemCount elementos${if (rel.isNotEmpty()) " · $rel" else ""}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                  if (!project.url.isNullOrBlank()) {
                    Icon(Icons.Default.OpenInBrowser, contentDescription = "Abrir proyecto", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyWorkOrgsSheet(
  orgs: List<GitHubOrg>,
  apiService: GitHubApiService,
  onOrgClick: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var list by remember { mutableStateOf(orgs) }
  var isLoading by remember { mutableStateOf(orgs.isEmpty()) }
  var errorMsg by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  fun load() {
    isLoading = true
    errorMsg = null
    scope.launch {
      try {
        list = apiService.getMyOrgs(perPage = 40)
      } catch (e: Exception) {
        errorMsg = GitHubFormatters.errorMessageSpanish(e)
      } finally {
        isLoading = false
      }
    }
  }

  LaunchedEffect(Unit) { if (orgs.isEmpty()) load() }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 20.dp)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(Icons.Default.Business, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text("Organizaciones", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
          Text(list.size.toString(), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 200.dp, max = 420.dp)
      ) {
        when {
          isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
          errorMsg != null -> ErrorStateView(
            message = errorMsg.orEmpty(),
            onRetry = { load() },
            modifier = Modifier.align(Alignment.Center)
          )
          list.isEmpty() -> EmptyStateView(
            icon = Icons.Default.Business,
            title = "Sin organizaciones",
            subtitle = "No perteneces a organizaciones visibles para tu token (verifica el permiso 'read:org').",
            modifier = Modifier.align(Alignment.Center)
          )
          else -> LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(list, key = { it.id }) { org ->
              Card(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(MaterialTheme.shapes.medium)
                  .clickable {
                    onDismiss()
                    onOrgClick(org.login)
                  },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  if (!org.avatarUrl.isNullOrEmpty()) {
                    AsyncImage(
                      model = org.avatarUrl,
                      contentDescription = org.login,
                      modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                    )
                  } else {
                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = MaterialTheme.colorScheme.primaryContainer,
                      modifier = Modifier.size(40.dp)
                    ) {
                      Icon(Icons.Default.Business, contentDescription = null, modifier = Modifier.padding(9.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                  }
                  Spacer(modifier = Modifier.width(12.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(org.login, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (!org.description.isNullOrBlank()) {
                      Text(
                        text = org.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
  }
}
