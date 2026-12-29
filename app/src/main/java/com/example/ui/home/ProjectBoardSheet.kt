package com.example.ui.home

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ViewKanban
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.GitHubProjectV2
import com.example.data.model.GraphQLRequest
import com.example.data.model.ProjectV2FieldOption
import com.example.data.model.ProjectV2ItemNode
import com.example.data.model.ProjectV2StatusValue
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.theme.GithubGreenLight
import com.example.ui.theme.GithubPurple
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectBoardSheet(
  project: GitHubProjectV2,
  apiService: GitHubApiService,
  onOpenRepo: (String, String) -> Unit = { _, _ -> },
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()

  var items by remember(project.id) { mutableStateOf<List<ProjectV2ItemNode>>(emptyList()) }
  var statusFieldId by remember(project.id) { mutableStateOf<String?>(null) }
  var statusOptions by remember(project.id) { mutableStateOf<List<ProjectV2FieldOption>>(emptyList()) }
  var selectedColumn by remember(project.id) { mutableStateOf<String>("__ALL__") }
  var isLoading by remember(project.id) { mutableStateOf(true) }
  var errorMsg by remember(project.id) { mutableStateOf<String?>(null) }
  var updatingItemId by remember { mutableStateOf<String?>(null) }

  fun loadBoard() {
    val pId = project.id
    if (pId.isNullOrBlank()) {
      isLoading = false
      errorMsg = "Este proyecto no tiene identificador GraphQL."
      return
    }
    isLoading = true
    errorMsg = null
    scope.launch {
      try {
        val query = """
          query(${'$'}id: ID!) {
            node(id: ${'$'}id) {
              ... on ProjectV2 {
                id
                title
                fields(first: 20) {
                  nodes {
                    ... on ProjectV2SingleSelectField {
                      id
                      name
                      options { id name }
                    }
                  }
                }
                items(first: 50) {
                  nodes {
                    id
                    type
                    fieldValueByName(name: "Status") {
                      ... on ProjectV2ItemFieldSingleSelectValue {
                        name
                        optionId
                      }
                    }
                    content {
                      ... on Issue {
                        number title state url
                        repository { nameWithOwner }
                      }
                      ... on PullRequest {
                        number title state url
                        repository { nameWithOwner }
                      }
                      ... on DraftIssue {
                        title
                      }
                    }
                  }
                }
              }
            }
          }
        """.trimIndent()
        val resp = apiService.executeGraphQL(
          GraphQLRequest(query = query, variables = mapOf("id" to pId))
        )
        val node = resp.data?.node
        val err = resp.errors?.firstOrNull()?.message
        if (!err.isNullOrBlank() && node == null) {
          errorMsg = err
        } else {
          val fields = node?.fields?.nodes.orEmpty().filterNotNull()
          val statusField = fields.firstOrNull { it.name.equals("Status", ignoreCase = true) }
            ?: fields.firstOrNull { !it.options.isNullOrEmpty() }
          statusFieldId = statusField?.id
          statusOptions = statusField?.options.orEmpty()
          items = node?.items?.nodes.orEmpty().filterNotNull()
        }
      } catch (e: Exception) {
        errorMsg = GitHubFormatters.errorMessageSpanish(e)
      } finally {
        isLoading = false
      }
    }
  }

  fun moveItemToOption(item: ProjectV2ItemNode, option: ProjectV2FieldOption) {
    val pId = project.id ?: return
    val fId = statusFieldId ?: return
    if (updatingItemId != null) return
    updatingItemId = item.id
    scope.launch {
      try {
        val mutation = """
          mutation(${'$'}projectId: ID!, ${'$'}itemId: ID!, ${'$'}fieldId: ID!, ${'$'}optionId: String!) {
            updateProjectV2ItemFieldValue(
              input: {
                projectId: ${'$'}projectId,
                itemId: ${'$'}itemId,
                fieldId: ${'$'}fieldId,
                value: { singleSelectOptionId: ${'$'}optionId }
              }
            ) {
              projectV2Item { id }
            }
          }
        """.trimIndent()
        val resp = apiService.executeGraphQL(
          GraphQLRequest(
            query = mutation,
            variables = mapOf(
              "projectId" to pId,
              "itemId" to item.id,
              "fieldId" to fId,
              "optionId" to option.id
            )
          )
        )
        if (resp.data?.updateProjectV2ItemFieldValue?.projectV2Item != null) {
          items = items.map {
            if (it.id == item.id) {
              it.copy(statusValue = ProjectV2StatusValue(name = option.name, optionId = option.id))
            } else it
          }
          Toast.makeText(context, "Movido a ${option.name}", Toast.LENGTH_SHORT).show()
        } else {
          val msg = resp.errors?.firstOrNull()?.message ?: "Se necesita el permiso 'project' para editar el tablero."
          Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
      } catch (e: Exception) {
        Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
      } finally {
        updatingItemId = null
      }
    }
  }

  LaunchedEffect(project.id) { loadBoard() }

  val filteredItems = remember(items, selectedColumn) {
    when (selectedColumn) {
      "__ALL__" -> items
      "__NONE__" -> items.filter { it.statusValue?.name.isNullOrBlank() }
      else -> items.filter { it.statusValue?.name == selectedColumn }
    }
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
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(Icons.Default.ViewKanban, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = project.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = "#${project.number} · ${items.size} elementos",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        project.url?.takeIf { it.isNotBlank() }?.let { url ->
          IconButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }) {
            Icon(Icons.Default.OpenInBrowser, contentDescription = "Abrir en GitHub")
          }
        }
      }

      if (statusOptions.isNotEmpty() || items.isNotEmpty()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          FilterChip(
            selected = selectedColumn == "__ALL__",
            onClick = { selectedColumn = "__ALL__" },
            label = { Text("Todos (${items.size})") }
          )
          statusOptions.forEach { opt ->
            val count = items.count { it.statusValue?.name == opt.name }
            FilterChip(
              selected = selectedColumn == opt.name,
              onClick = { selectedColumn = opt.name },
              label = { Text("${opt.name} ($count)") }
            )
          }
          val noneCount = items.count { it.statusValue?.name.isNullOrBlank() }
          if (noneCount > 0) {
            FilterChip(
              selected = selectedColumn == "__NONE__",
              onClick = { selectedColumn = "__NONE__" },
              label = { Text("Sin estado ($noneCount)") }
            )
          }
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
            onRetry = { loadBoard() },
            modifier = Modifier.align(Alignment.Center)
          )
          filteredItems.isEmpty() -> EmptyStateView(
            icon = Icons.Default.ViewKanban,
            title = "Columna vacía",
            subtitle = "No hay tarjetas en esta columna del proyecto.",
            modifier = Modifier.align(Alignment.Center)
          )
          else -> LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(filteredItems, key = { it.id }) { item ->
              var showMoveMenu by remember(item.id) { mutableStateOf(false) }
              val repoFull = item.content?.repository?.nameWithOwner
              val number = item.content?.number
              val isOpenState = item.content?.state?.equals("OPEN", ignoreCase = true) == true
              Card(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(MaterialTheme.shapes.medium)
                  .clickable(enabled = !repoFull.isNullOrBlank()) {
                    val parts = repoFull.orEmpty().split("/", limit = 2)
                    if (parts.size == 2) {
                      onDismiss()
                      onOpenRepo(parts[0], parts[1])
                    }
                  }
                  .testTag("project_item_${item.id}"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text(
                      text = listOfNotNull(
                        repoFull,
                        number?.let { "#$it" }
                      ).joinToString(" ").ifBlank {
                        if (item.type == "DRAFT_ISSUE") "Borrador" else item.type
                      },
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f)
                    )
                    item.statusValue?.name?.let { statusName ->
                      Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                      ) {
                        Text(
                          text = statusName,
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onPrimaryContainer,
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                      }
                    }
                  }

                  Text(
                    text = item.content?.title?.takeIf { it.isNotBlank() } ?: "Elemento sin título",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                  )

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    item.content?.state?.let { st ->
                      Surface(
                        shape = CircleShape,
                        color = (if (isOpenState) GithubGreenLight else GithubPurple).copy(alpha = 0.16f)
                      ) {
                        Text(
                          text = st,
                          style = MaterialTheme.typography.labelSmall,
                          color = if (isOpenState) GithubGreenLight else GithubPurple,
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                      }
                    } ?: Spacer(modifier = Modifier.width(1.dp))

                    if (statusFieldId != null && statusOptions.isNotEmpty()) {
                      Box {
                        OutlinedButton(
                          enabled = updatingItemId == null,
                          onClick = { showMoveMenu = true },
                          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                          if (updatingItemId == item.id) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                          } else {
                            Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                          }
                          Spacer(modifier = Modifier.width(4.dp))
                          Text("Mover", style = MaterialTheme.typography.labelSmall)
                        }
                        DropdownMenu(
                          expanded = showMoveMenu,
                          onDismissRequest = { showMoveMenu = false }
                        ) {
                          statusOptions.forEach { opt ->
                            DropdownMenuItem(
                              text = { Text(opt.name) },
                              onClick = {
                                showMoveMenu = false
                                moveItemToOption(item, opt)
                              }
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
    }
  }
}
