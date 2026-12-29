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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ViewKanban
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import android.widget.Toast
import com.example.data.model.GitHubDiscussion
import com.example.data.model.GitHubOrg
import com.example.data.model.GitHubProjectV2
import com.example.data.model.GraphQLDiscussionCategoryNode
import com.example.data.model.GraphQLDiscussionComment
import com.example.data.model.GraphQLDiscussionDetail
import com.example.data.model.GraphQLRequest
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.MarkdownView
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
  var selectedDiscussion by remember { mutableStateOf<GitHubDiscussion?>(null) }
  var showCreateDialog by remember { mutableStateOf(false) }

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
        Text("Debates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = { showCreateDialog = true }) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Nuevo", style = MaterialTheme.typography.labelSmall)
        }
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
                  .clickable { selectedDiscussion = d },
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

  selectedDiscussion?.let { d ->
    DiscussionThreadDialog(
      discussion = d,
      apiService = apiService,
      onDismiss = { selectedDiscussion = null }
    )
  }

  if (showCreateDialog) {
    CreateDiscussionDialog(
      apiService = apiService,
      onCreated = {
        Toast.makeText(context, "Debate creado en GitHub", Toast.LENGTH_SHORT).show()
        load()
      },
      onDismiss = { showCreateDialog = false }
    )
  }
}

@Composable
private fun DiscussionThreadDialog(
  discussion: GitHubDiscussion,
  apiService: GitHubApiService,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val repoFull = discussion.repository?.nameWithOwner.orEmpty()
  val parts = repoFull.split("/", limit = 2)
  var detail by remember(discussion.id) { mutableStateOf<GraphQLDiscussionDetail?>(null) }
  var comments by remember(discussion.id) { mutableStateOf<List<GraphQLDiscussionComment>>(emptyList()) }
  var isLoading by remember(discussion.id) { mutableStateOf(true) }
  var errorMsg by remember(discussion.id) { mutableStateOf<String?>(null) }
  var replyText by remember { mutableStateOf("") }
  var isSending by remember { mutableStateOf(false) }

  LaunchedEffect(discussion.id, discussion.number) {
    if (parts.size != 2) {
      isLoading = false
      errorMsg = "Repositorio desconocido para este debate."
      return@LaunchedEffect
    }
    isLoading = true
    errorMsg = null
    try {
      val query = """
        query(${'$'}owner: String!, ${'$'}name: String!, ${'$'}number: Int!) {
          repository(owner: ${'$'}owner, name: ${'$'}name) {
            discussion(number: ${'$'}number) {
              id number title body url createdAt
              author { login avatarUrl }
              comments(first: 30) {
                nodes { id body createdAt author { login avatarUrl } }
              }
            }
          }
        }
      """.trimIndent()
      // Number is an Int literal from GitHub API response; pass owner/name as variables.
      val safeQuery = query
        .replace(", \$number: Int!", "")
        .replace("number: \$number", "number: ${discussion.number}")
      val resp = apiService.executeGraphQL(
        GraphQLRequest(
          query = safeQuery,
          variables = mapOf("owner" to parts[0], "name" to parts[1])
        )
      )
      val loaded = resp.data?.repository?.discussion
      if (loaded != null) {
        detail = loaded
        comments = loaded.comments?.nodes.orEmpty().filterNotNull()
      } else {
        errorMsg = resp.errors?.firstOrNull()?.message ?: "No se pudo cargar el hilo."
      }
    } catch (e: Exception) {
      errorMsg = GitHubFormatters.errorMessageSpanish(e)
    } finally {
      isLoading = false
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = detail?.title ?: discussion.title,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.titleMedium
      )
    },
    text = {
      Column(
        modifier = Modifier
          .heightIn(max = 420.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        if (!discussion.url.isNullOrBlank()) {
          TextButton(
            onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(discussion.url))) }
          ) {
            Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Abrir en GitHub", style = MaterialTheme.typography.labelSmall)
          }
        }
        when {
          isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
          errorMsg != null -> Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
          else -> {
            detail?.body?.takeIf { it.isNotBlank() }?.let { body ->
              MarkdownView(content = body.take(2500))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Respuestas (${comments.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            if (comments.isEmpty()) {
              Text("Sin respuestas todavía.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
              comments.forEach { c ->
                Surface(
                  shape = MaterialTheme.shapes.small,
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Column(modifier = Modifier.padding(8.dp)) {
                    Text(
                      text = "@${c.author?.login ?: "usuario"} · ${GitHubFormatters.formatRelativeTime(c.createdAt)}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    MarkdownView(content = c.body)
                  }
                }
              }
            }
            detail?.id?.let { dId ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                OutlinedTextField(
                  value = replyText,
                  onValueChange = { replyText = it },
                  placeholder = { Text("Responder…") },
                  maxLines = 3,
                  modifier = Modifier.weight(1f)
                )
                FilledIconButton(
                  enabled = !isSending && replyText.isNotBlank(),
                  onClick = {
                    val body = replyText.trim()
                    if (body.isEmpty() || isSending) return@FilledIconButton
                    isSending = true
                    scope.launch {
                      try {
                        val mutation = """
                          mutation(${'$'}discussionId: ID!, ${'$'}body: String!) {
                            addDiscussionComment(input: {discussionId: ${'$'}discussionId, body: ${'$'}body}) {
                              comment { id body createdAt author { login avatarUrl } }
                            }
                          }
                        """.trimIndent()
                        val resp = apiService.executeGraphQL(
                          GraphQLRequest(
                            query = mutation,
                            variables = mapOf("discussionId" to dId, "body" to body)
                          )
                        )
                        val created = resp.data?.addDiscussionComment?.comment
                        if (created != null) {
                          comments = comments + created
                          replyText = ""
                          Toast.makeText(context, "Respuesta publicada", Toast.LENGTH_SHORT).show()
                        } else {
                          errorMsg = resp.errors?.firstOrNull()?.message ?: "No se pudo publicar la respuesta."
                        }
                      } catch (e: Exception) {
                        errorMsg = GitHubFormatters.errorMessageSpanish(e)
                      } finally {
                        isSending = false
                      }
                    }
                  },
                  modifier = Modifier.size(48.dp)
                ) {
                  Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar respuesta")
                }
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
private fun CreateDiscussionDialog(
  apiService: GitHubApiService,
  onCreated: () -> Unit,
  onDismiss: () -> Unit
) {
  val scope = rememberCoroutineScope()
  var repoPath by remember { mutableStateOf("") }
  var repoId by remember { mutableStateOf<String?>(null) }
  var categories by remember { mutableStateOf<List<GraphQLDiscussionCategoryNode>>(emptyList()) }
  var selectedCategory by remember { mutableStateOf<GraphQLDiscussionCategoryNode?>(null) }
  var title by remember { mutableStateOf("") }
  var body by remember { mutableStateOf("") }
  var isLoadingCats by remember { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text("Nuevo debate") },
    text = {
      Column(
        modifier = Modifier
          .heightIn(max = 420.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          OutlinedTextField(
            value = repoPath,
            onValueChange = { repoPath = it },
            label = { Text("Repo (owner/nombre)") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          TextButton(
            enabled = repoPath.contains("/") && !isLoadingCats,
            onClick = {
              val parts = repoPath.trim().split("/", limit = 2)
              if (parts.size != 2) return@TextButton
              isLoadingCats = true
              errorMsg = null
              scope.launch {
                try {
                  val query = """
                    query(${'$'}owner: String!, ${'$'}name: String!) {
                      repository(owner: ${'$'}owner, name: ${'$'}name) {
                        id
                        discussionCategories(first: 20) {
                          nodes { id name }
                        }
                      }
                    }
                  """.trimIndent()
                  val resp = apiService.executeGraphQL(
                    GraphQLRequest(
                      query = query,
                      variables = mapOf("owner" to parts[0], "name" to parts[1])
                    )
                  )
                  val r = resp.data?.repository
                  repoId = r?.id
                  categories = r?.discussionCategories?.nodes.orEmpty().filterNotNull()
                  selectedCategory = categories.firstOrNull()
                  if (categories.isEmpty()) {
                    errorMsg = "Este repo no tiene Debates habilitados."
                  }
                } catch (e: Exception) {
                  errorMsg = GitHubFormatters.errorMessageSpanish(e)
                } finally {
                  isLoadingCats = false
                }
              }
            }
          ) {
            Text(if (isLoadingCats) "…" else "Cargar")
          }
        }
        if (categories.isNotEmpty()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            categories.forEach { cat ->
              FilterChip(
                selected = selectedCategory?.id == cat.id,
                onClick = { selectedCategory = cat },
                label = { Text(cat.name, style = MaterialTheme.typography.labelSmall) }
              )
            }
          }
        }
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
          label = { Text("Mensaje (Markdown)") },
          minLines = 3,
          maxLines = 6,
          modifier = Modifier.fillMaxWidth()
        )
        errorMsg?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        enabled = !isSubmitting && repoId != null && selectedCategory != null && title.isNotBlank() && body.isNotBlank(),
        onClick = {
          val rId = repoId ?: return@Button
          val cId = selectedCategory?.id ?: return@Button
          isSubmitting = true
          errorMsg = null
          scope.launch {
            try {
              val mutation = """
                mutation(${'$'}repoId: ID!, ${'$'}catId: ID!, ${'$'}title: String!, ${'$'}body: String!) {
                  createDiscussion(input: {repositoryId: ${'$'}repoId, categoryId: ${'$'}catId, title: ${'$'}title, body: ${'$'}body}) {
                    discussion { id number title url }
                  }
                }
              """.trimIndent()
              val resp = apiService.executeGraphQL(
                GraphQLRequest(
                  query = mutation,
                  variables = mapOf(
                    "repoId" to rId,
                    "catId" to cId,
                    "title" to title.trim(),
                    "body" to body.trim()
                  )
                )
              )
              if (resp.data?.createDiscussion?.discussion != null) {
                onCreated()
                onDismiss()
              } else {
                errorMsg = resp.errors?.firstOrNull()?.message ?: "No se pudo crear el debate."
              }
            } catch (e: Exception) {
              errorMsg = GitHubFormatters.errorMessageSpanish(e)
            } finally {
              isSubmitting = false
            }
          }
        }
      ) {
        Text(if (isSubmitting) "Creando…" else "Publicar")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancelar") }
    }
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyWorkProjectsSheet(
  apiService: GitHubApiService,
  onOpenRepo: (String, String) -> Unit = { _, _ -> },
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()

  var showClosed by remember { mutableStateOf(false) }
  var projects by remember { mutableStateOf<List<GitHubProjectV2>>(emptyList()) }
  var selectedProject by remember { mutableStateOf<GitHubProjectV2?>(null) }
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
                  .clickable {
                    if (!project.id.isNullOrBlank()) {
                      selectedProject = project
                    } else {
                      project.url?.let { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }
                    }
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

  selectedProject?.let { proj ->
    ProjectBoardSheet(
      project = proj,
      apiService = apiService,
      onOpenRepo = { owner, repo ->
        onDismiss()
        onOpenRepo(owner, repo)
      },
      onDismiss = { selectedProject = null }
    )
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
