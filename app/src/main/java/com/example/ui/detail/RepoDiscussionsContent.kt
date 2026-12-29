package com.example.ui.detail

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppSnapshotCache
import com.example.data.model.GitHubDiscussion
import com.example.data.model.GraphQLDiscussionCategoryNode
import com.example.data.model.GraphQLDiscussionComment
import com.example.data.model.GraphQLDiscussionDetail
import com.example.data.model.GraphQLRepoNode
import com.example.data.model.GraphQLRequest
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.MarkdownView
import com.example.ui.theme.GithubGreenLight
import kotlinx.coroutines.launch

@Composable
fun RepoDiscussionsTabContent(
  owner: String,
  repoName: String,
  hasToken: Boolean,
  apiService: GitHubApiService
) {
  val context = LocalContext.current
  val snapshotCache = remember(context) { AppSnapshotCache.getInstance(context) }
  val scope = rememberCoroutineScope()

  var repoId by remember(owner, repoName) { mutableStateOf<String?>(null) }
  var hasDiscussionsEnabled by remember(owner, repoName) { mutableStateOf(true) }
  var categories by remember(owner, repoName) { mutableStateOf<List<GraphQLDiscussionCategoryNode>>(emptyList()) }
  var discussions by remember(owner, repoName) { mutableStateOf<List<GitHubDiscussion>>(emptyList()) }
  var isLoading by remember(owner, repoName) { mutableStateOf(false) }
  var errorMsg by remember(owner, repoName) { mutableStateOf<String?>(null) }

  var selectedCategory by remember(owner, repoName) { mutableStateOf<String?>(null) }
  var searchQuery by remember(owner, repoName) { mutableStateOf("") }
  var onlyAnswered by remember(owner, repoName) { mutableStateOf(false) }
  var selectedDiscussion by remember { mutableStateOf<GitHubDiscussion?>(null) }
  var showCreateDialog by remember { mutableStateOf(false) }

  fun loadDiscussions(forceRefresh: Boolean = false) {
    if (!hasToken) {
      errorMsg = "Conecta un token de GitHub en Ajustes para consultar y publicar en Debates (API GraphQL)."
      isLoading = false
      return
    }
    errorMsg = null
    val cacheKey = "discussions:${owner.lowercase()}/${repoName.lowercase()}"
    scope.launch {
      val cached = if (!forceRefresh) snapshotCache.load(cacheKey, GraphQLRepoNode::class.java) else null
      if (cached != null) {
        repoId = cached.value.id
        hasDiscussionsEnabled = cached.value.hasDiscussionsEnabled
        categories = cached.value.discussionCategories?.nodes.orEmpty().filterNotNull()
        discussions = cached.value.discussions?.nodes.orEmpty().filterNotNull()
        isLoading = false
        if (cached.isFresh) return@launch
      } else {
        isLoading = true
      }
      try {
        val query = """
          query(${'$'}owner: String!, ${'$'}name: String!) {
            repository(owner: ${'$'}owner, name: ${'$'}name) {
              id
              hasDiscussionsEnabled
              discussionCategories(first: 20) {
                nodes { id name }
              }
              discussions(first: 30, orderBy: { field: UPDATED_AT, direction: DESC }) {
                totalCount
                nodes {
                  id
                  number
                  title
                  url
                  createdAt
                  updatedAt
                  isAnswered
                  comments { totalCount }
                  category { name }
                  author { login avatarUrl }
                }
              }
            }
          }
        """.trimIndent()
        val resp = apiService.executeGraphQL(
          GraphQLRequest(query = query, variables = mapOf("owner" to owner, "name" to repoName))
        )
        val repoNode = resp.data?.repository
        if (repoNode != null) {
          repoId = repoNode.id
          hasDiscussionsEnabled = repoNode.hasDiscussionsEnabled
          categories = repoNode.discussionCategories?.nodes.orEmpty().filterNotNull()
          discussions = repoNode.discussions?.nodes.orEmpty().filterNotNull()
          snapshotCache.save(cacheKey, repoNode, GraphQLRepoNode::class.java)
        } else if (cached == null) {
          errorMsg = resp.errors?.firstOrNull()?.message ?: "No se pudieron cargar los debates."
        }
      } catch (e: Exception) {
        if (cached == null) errorMsg = GitHubFormatters.errorMessageSpanish(e)
      } finally {
        isLoading = false
      }
    }
  }

  LaunchedEffect(owner, repoName, hasToken) {
    loadDiscussions()
  }

  val filtered = remember(discussions, selectedCategory, searchQuery, onlyAnswered) {
    val q = searchQuery.trim().lowercase()
    discussions.filter { d ->
      val catOk = selectedCategory == null || d.category?.name == selectedCategory
      val ansOk = !onlyAnswered || d.isAnswered
      val qOk = q.isEmpty() ||
        d.title.lowercase().contains(q) ||
        "#${d.number}".contains(q) ||
        d.author?.login.orEmpty().lowercase().contains(q)
      catOk && ansOk && qOk
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Filtrar debates…", style = MaterialTheme.typography.bodySmall) },
        singleLine = true,
        modifier = Modifier
          .weight(1f)
          .testTag("repo_discussions_filter_input")
      )
      if (hasToken && hasDiscussionsEnabled && repoId != null && categories.isNotEmpty()) {
        FilledTonalButton(
          onClick = { showCreateDialog = true },
          modifier = Modifier.testTag("repo_new_discussion_btn")
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(stringResource(R.string.new_discussion), style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
      }
    }

    if (categories.isNotEmpty() || discussions.isNotEmpty()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        FilterChip(
          selected = selectedCategory == null && !onlyAnswered,
          onClick = {
            selectedCategory = null
            onlyAnswered = false
          },
          label = { Text("Todos (${discussions.size})", style = MaterialTheme.typography.labelSmall) }
        )
        FilterChip(
          selected = onlyAnswered,
          onClick = { onlyAnswered = !onlyAnswered },
          leadingIcon = if (onlyAnswered) {
            { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp), tint = GithubGreenLight) }
          } else null,
          label = { Text("Respondidos", style = MaterialTheme.typography.labelSmall) }
        )
        categories.forEach { cat ->
          FilterChip(
            selected = selectedCategory == cat.name,
            onClick = { selectedCategory = if (selectedCategory == cat.name) null else cat.name },
            label = { Text(cat.name, style = MaterialTheme.typography.labelSmall) }
          )
        }
      }
    }

    Box(modifier = Modifier.fillMaxSize()) {
      when {
        isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        errorMsg != null -> ErrorStateView(
          message = errorMsg.orEmpty(),
          onRetry = { loadDiscussions(forceRefresh = true) },
          modifier = Modifier.align(Alignment.Center)
        )
        !hasDiscussionsEnabled -> EmptyStateView(
          icon = Icons.Default.Forum,
          title = "Debates deshabilitados",
          subtitle = "Este repositorio no tiene GitHub Discussions activo.",
          modifier = Modifier.align(Alignment.Center)
        )
        filtered.isEmpty() -> EmptyStateView(
          icon = Icons.Default.Forum,
          title = "Sin debates",
          subtitle = "No hay debates que coincidan con el filtro actual.",
          modifier = Modifier.align(Alignment.Center)
        )
        else -> LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          items(filtered, key = { it.id ?: it.number.toString() }) { d ->
            Card(
              modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable { selectedDiscussion = d }
                .testTag("repo_discussion_card_${d.number}"),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  d.category?.name?.let { catName ->
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                      Text(
                        text = catName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                      )
                    }
                  }
                  if (d.isAnswered) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "Respondido", tint = GithubGreenLight, modifier = Modifier.size(15.dp))
                  }
                  Spacer(modifier = Modifier.weight(1f))
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("${d.comments?.totalCount ?: 0}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = d.title,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                val rel = GitHubFormatters.formatRelativeTime(d.updatedAt ?: d.createdAt)
                Text(
                  text = "#${d.number} · @${d.author?.login ?: "autor"}${if (rel.isNotEmpty()) " · $rel" else ""}",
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

  selectedDiscussion?.let { d ->
    RepoDiscussionThreadDialog(
      owner = owner,
      repoName = repoName,
      discussion = d,
      hasToken = hasToken,
      apiService = apiService,
      onDismiss = { selectedDiscussion = null }
    )
  }

  val targetRepoId = repoId
  if (showCreateDialog && targetRepoId != null) {
    CreateRepoDiscussionDialog(
      repoId = targetRepoId,
      categories = categories,
      apiService = apiService,
      onCreated = {
        Toast.makeText(context, "Debate publicado en GitHub", Toast.LENGTH_SHORT).show()
        loadDiscussions(forceRefresh = true)
      },
      onDismiss = { showCreateDialog = false }
    )
  }
}

@Composable
private fun RepoDiscussionThreadDialog(
  owner: String,
  repoName: String,
  discussion: GitHubDiscussion,
  hasToken: Boolean,
  apiService: GitHubApiService,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var detail by remember(discussion.id) { mutableStateOf<GraphQLDiscussionDetail?>(null) }
  var comments by remember(discussion.id) { mutableStateOf<List<GraphQLDiscussionComment>>(emptyList()) }
  var isLoading by remember(discussion.id) { mutableStateOf(true) }
  var errorMsg by remember(discussion.id) { mutableStateOf<String?>(null) }
  var replyText by remember { mutableStateOf("") }
  var isSending by remember { mutableStateOf(false) }

  LaunchedEffect(discussion.id, discussion.number) {
    isLoading = true
    errorMsg = null
    try {
      val query = """
        query(${'$'}owner: String!, ${'$'}name: String!) {
          repository(owner: ${'$'}owner, name: ${'$'}name) {
            discussion(number: ${discussion.number}) {
              id number title body url createdAt
              author { login avatarUrl }
              comments(first: 30) {
                nodes { id body createdAt author { login avatarUrl } }
              }
            }
          }
        }
      """.trimIndent()
      val resp = apiService.executeGraphQL(
        GraphQLRequest(query = query, variables = mapOf("owner" to owner, "name" to repoName))
      )
      val loaded = resp.data?.repository?.discussion
      if (loaded != null) {
        detail = loaded
        comments = loaded.comments?.nodes.orEmpty().filterNotNull()
      } else {
        errorMsg = resp.errors?.firstOrNull()?.message ?: "No se pudo cargar el debate."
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
            if (hasToken) {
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
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Cerrar") }
    }
  )
}

@Composable
private fun CreateRepoDiscussionDialog(
  repoId: String,
  categories: List<GraphQLDiscussionCategoryNode>,
  apiService: GitHubApiService,
  onCreated: () -> Unit,
  onDismiss: () -> Unit
) {
  val scope = rememberCoroutineScope()
  var selectedCategory by remember(categories) { mutableStateOf(categories.firstOrNull()) }
  var title by remember { mutableStateOf("") }
  var body by remember { mutableStateOf("") }
  var isSubmitting by remember { mutableStateOf(false) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text(stringResource(R.string.new_discussion)) },
    text = {
      Column(
        modifier = Modifier
          .heightIn(max = 400.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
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
          modifier = Modifier
            .fillMaxWidth()
            .testTag("repo_discussion_title_input")
        )
        OutlinedTextField(
          value = body,
          onValueChange = { body = it },
          label = { Text("Contenido (Markdown)") },
          minLines = 3,
          maxLines = 6,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("repo_discussion_body_input")
        )
        errorMsg?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        enabled = !isSubmitting && selectedCategory != null && title.isNotBlank() && body.isNotBlank(),
        onClick = {
          val catId = selectedCategory?.id ?: return@Button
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
                    "repoId" to repoId,
                    "catId" to catId,
                    "title" to title.trim(),
                    "body" to body.trim()
                  )
                )
              )
              if (resp.data?.createDiscussion?.discussion != null) {
                onCreated()
                onDismiss()
              } else {
                errorMsg = resp.errors?.firstOrNull()?.message ?: "No se pudo publicar el debate."
              }
            } catch (e: Exception) {
              errorMsg = GitHubFormatters.errorMessageSpanish(e)
            } finally {
              isSubmitting = false
            }
          }
        },
        modifier = Modifier.testTag("submit_repo_discussion_btn")
      ) {
        Text(if (isSubmitting) "Publicando…" else "Publicar")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancelar") }
    }
  )
}
