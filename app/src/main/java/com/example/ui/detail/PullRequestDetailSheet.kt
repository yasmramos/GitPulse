package com.example.ui.detail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Commit
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.example.data.model.CreateCommentRequest
import com.example.data.model.CreatePullReviewCommentRequest
import com.example.data.model.GitHubCheckRun
import com.example.data.model.GitHubCommitItem
import com.example.data.model.GitHubIssue
import com.example.data.model.GitHubIssueComment
import com.example.data.model.GitHubLabel
import com.example.data.model.GitHubPullRequestDetail
import com.example.data.model.GitHubPullRequestFile
import com.example.data.model.GitHubPullReviewComment
import com.example.data.model.GraphQLRequest
import com.example.data.model.ReplyPullReviewCommentRequest
import com.example.data.model.UpdateIssueRequest
import com.example.data.model.UpdatePullBranchRequest
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.components.MarkdownView
import com.example.ui.theme.GithubAmber
import com.example.ui.theme.GithubGreenLight
import com.example.ui.theme.GithubPurple
import com.example.ui.theme.GithubRed
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

/**
 * Strings the sheet needs inside `scope.launch` blocks, where `stringResource` cannot be called.
 * They are resolved once per composition, so a locale change recomposes them.
 */
private data class PrSheetMessages(
  val prClosed: String,
  val prReopened: String,
  val conversationLocked: String,
  val conversationUnlocked: String,
  val markedReady: String,
  val undoDraftFailed: String,
  val branchUpdated: String,
  val branchUpdateFailed: String,
  val errorCode: String,
  val updateFailed: String,
  val commentPublished: String,
  val commentUpdated: String,
  val commentDeleted: String,
  val deleteFailed: String,
  val labelsUpdated: String,
  val metaUpdated: String,
  val prUpdated: String,
  val reviewApproved: String,
  val reviewChanges: String,
  val reviewPublished: String,
  val reviewRequested: String,
  val inlineCommentPublished: String,
  val replyPublished: String,
  val diffUnavailable: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullRequestDetailSheet(
  owner: String,
  repoName: String,
  issue: GitHubIssue,
  apiService: GitHubApiService,
  aiRepository: AiRepository,
  hasToken: Boolean,
  onCommentPosted: () -> Unit,
  onStateChanged: (String) -> Unit,
  onLabelsUpdated: (List<GitHubLabel>) -> Unit = {},
  onMetaUpdated: (GitHubIssue) -> Unit = {},
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  val messages = PrSheetMessages(
    prClosed = stringResource(R.string.pr_detail_pr_closed),
    prReopened = stringResource(R.string.pr_detail_pr_reopened),
    conversationLocked = stringResource(R.string.pr_detail_conversation_locked),
    conversationUnlocked = stringResource(R.string.pr_detail_conversation_unlocked),
    markedReady = stringResource(R.string.pr_detail_marked_ready),
    undoDraftFailed = stringResource(R.string.pr_detail_undo_draft_failed),
    branchUpdated = stringResource(R.string.pr_detail_branch_updated),
    branchUpdateFailed = stringResource(R.string.pr_detail_branch_update_failed),
    errorCode = stringResource(R.string.pr_detail_error_code),
    updateFailed = stringResource(R.string.pr_detail_update_failed),
    commentPublished = stringResource(R.string.pr_detail_comment_published),
    commentUpdated = stringResource(R.string.pr_detail_comment_updated),
    commentDeleted = stringResource(R.string.pr_detail_comment_deleted),
    deleteFailed = stringResource(R.string.pr_detail_delete_failed),
    labelsUpdated = stringResource(R.string.pr_detail_labels_updated),
    metaUpdated = stringResource(R.string.pr_detail_meta_updated),
    prUpdated = stringResource(R.string.pr_detail_pr_updated),
    reviewApproved = stringResource(R.string.pr_detail_review_approved),
    reviewChanges = stringResource(R.string.pr_detail_review_changes),
    reviewPublished = stringResource(R.string.pr_detail_review_published),
    reviewRequested = stringResource(R.string.pr_detail_review_requested),
    inlineCommentPublished = stringResource(R.string.pr_detail_inline_comment_published),
    replyPublished = stringResource(R.string.pr_detail_reply_published),
    diffUnavailable = stringResource(R.string.pr_detail_diff_unavailable)
  )

  var selectedPrTab by remember(issue.id) { mutableIntStateOf(0) }
  var prDetail by remember(issue.id) { mutableStateOf<GitHubPullRequestDetail?>(null) }
  var prFiles by remember(issue.id) { mutableStateOf<List<GitHubPullRequestFile>>(emptyList()) }
  var prCommits by remember(issue.id) { mutableStateOf<List<GitHubCommitItem>>(emptyList()) }
  var checkRuns by remember(issue.id) { mutableStateOf<List<GitHubCheckRun>>(emptyList()) }
  var comments by remember(issue.id) { mutableStateOf<List<GitHubIssueComment>>(emptyList()) }
  var reviewComments by remember(issue.id) { mutableStateOf<List<GitHubPullReviewComment>>(emptyList()) }
  var currentState by remember(issue.id) { mutableStateOf(issue.state) }
  var currentLabels by remember(issue.id) { mutableStateOf(issue.labels) }
  var currentAssignees by remember(issue.id) { mutableStateOf(issue.assignees) }
  var currentMilestone by remember(issue.id) { mutableStateOf(issue.milestone) }
  var currentTitle by remember(issue.id) { mutableStateOf(issue.title) }
  var currentBody by remember(issue.id) { mutableStateOf(issue.body) }

  var isLoading by remember(issue.id) { mutableStateOf(true) }
  var isChecksLoading by remember(issue.id) { mutableStateOf(false) }
  var errorMsg by remember(issue.id) { mutableStateOf<String?>(null) }

  var newComment by remember { mutableStateOf("") }
  var isSendingComment by remember { mutableStateOf(false) }
  var isTogglingState by remember { mutableStateOf(false) }
  var isLocked by remember(issue.id) { mutableStateOf(issue.isLocked) }
  var isTogglingLock by remember(issue.id) { mutableStateOf(false) }
  var isMarkingReady by remember(issue.id) { mutableStateOf(false) }
  var isUpdatingBranch by remember(issue.id) { mutableStateOf(false) }
  var aiReviewState by remember(issue.id) { mutableStateOf<AiUiState>(AiUiState.Idle) }
  var showReviewDialog by remember { mutableStateOf(false) }
  var showMergeDialog by remember { mutableStateOf(false) }
  var showLabelsDialog by remember { mutableStateOf(false) }
  var showMetaDialog by remember { mutableStateOf(false) }
  var showReviewersDialog by remember { mutableStateOf(false) }
  var showEditPrDialog by remember { mutableStateOf(false) }
  var editingComment by remember { mutableStateOf<GitHubIssueComment?>(null) }
  var deletingComment by remember { mutableStateOf<GitHubIssueComment?>(null) }
  var inlineDraftTarget by remember { mutableStateOf<Pair<String, Int>?>(null) }
  var inlineDraftText by remember { mutableStateOf("") }
  var isSendingInlineComment by remember { mutableStateOf(false) }
  var replyingReviewComment by remember { mutableStateOf<GitHubPullReviewComment?>(null) }
  var replyReviewText by remember { mutableStateOf("") }
  var isSendingReviewReply by remember { mutableStateOf(false) }
  var selectedPrCommitSha by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(issue.id) {
    isLoading = true
    errorMsg = null
    try {
      val detail = apiService.getPullRequestDetail(owner, repoName, issue.number)
      prDetail = detail
      currentState = detail.state
      try {
        prFiles = apiService.getPullRequestFiles(owner, repoName, issue.number)
      } catch (_: Exception) { }
      try {
        prCommits = apiService.getPullRequestCommits(owner, repoName, issue.number)
      } catch (_: Exception) { }
      try {
        comments = apiService.getIssueComments(owner, repoName, issue.number)
      } catch (_: Exception) { }
      try {
        reviewComments = apiService.getPullReviewComments(owner, repoName, issue.number)
      } catch (_: Exception) { }

      isChecksLoading = true
      try {
        checkRuns = apiService.getCheckRuns(owner, repoName, detail.head.sha).checkRuns
      } catch (_: Exception) {
      } finally {
        isChecksLoading = false
      }
    } catch (e: Exception) {
      errorMsg = GitHubFormatters.errorMessageSpanish(e)
    } finally {
      isLoading = false
    }
  }

  fun requestAiReview() {
    val detail = prDetail
    val diffText = buildString {
      prFiles.take(12).forEach { file ->
        append("Archivo: ${file.filename} (${file.status}, +${file.additions} -${file.deletions})\n")
        file.patch?.take(600)?.let { append(it).append("\n\n") }
      }
    }.ifBlank { messages.diffUnavailable }

    scope.launch {
      aiRepository.reviewPullRequestStream(
        repoName = "$owner/$repoName",
        prNumber = issue.number,
        prTitle = detail?.title ?: issue.title,
        prBody = detail?.body ?: issue.body,
        diffSummary = diffText
      ).collect { aiReviewState = it }
    }
  }

  fun togglePrState() {
    if (isTogglingState) return
    val nextState = if (currentState == "open") "closed" else "open"
    isTogglingState = true
    scope.launch {
      try {
        val updated = apiService.updateIssueState(owner, repoName, issue.number, UpdateIssueRequest(nextState))
        currentState = updated.state
        prDetail = prDetail?.copy(state = updated.state)
        onStateChanged(updated.state)
        Toast.makeText(
          context,
          if (updated.state == "closed") messages.prClosed else messages.prReopened,
          Toast.LENGTH_SHORT
        ).show()
      } catch (e: Exception) {
        Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
      } finally {
        isTogglingState = false
      }
    }
  }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 20.dp)
    ) {
      // Header
      Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          val isMerged = prDetail?.merged == true
          val badgeColor = when {
            isMerged -> GithubPurple
            currentState == "open" -> GithubGreenLight
            else -> GithubRed
          }
          val badgeLabel = when {
            isMerged -> stringResource(R.string.pr_detail_state_merged)
            prDetail?.isDraft == true -> stringResource(R.string.pr_detail_state_draft)
            currentState == "open" -> stringResource(R.string.pr_detail_state_open)
            else -> stringResource(R.string.pr_detail_state_closed)
          }
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = CircleShape, color = badgeColor.copy(alpha = 0.2f)) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Default.MergeType, contentDescription = null, tint = badgeColor, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(badgeLabel, style = MaterialTheme.typography.labelSmall, color = badgeColor, fontWeight = FontWeight.Bold)
              }
            }
            Text(
              text = "PR #${issue.number}",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold
            )
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            if (hasToken && prDetail?.merged != true) {
              OutlinedButton(
                onClick = { togglePrState() },
                enabled = !isTogglingState,
                modifier = Modifier.testTag("toggle_pr_state_btn")
              ) {
                Text(
                  text = stringResource(if (currentState == "open") R.string.close_issue else R.string.reopen_issue),
                  style = MaterialTheme.typography.labelSmall
                )
              }
            }
            if (hasToken) {
              IconButton(
                enabled = !isTogglingLock,
                onClick = {
                  if (isTogglingLock) return@IconButton
                  isTogglingLock = true
                  scope.launch {
                    try {
                      val resp = if (isLocked) {
                        apiService.unlockIssue(owner, repoName, issue.number)
                      } else {
                        apiService.lockIssue(owner, repoName, issue.number)
                      }
                      if (resp.isSuccessful) {
                        isLocked = !isLocked
                        onMetaUpdated(
                          issue.copy(
                            state = currentState,
                            title = currentTitle,
                            body = currentBody,
                            labels = currentLabels,
                            assignees = currentAssignees,
                            milestone = currentMilestone,
                            isLocked = isLocked
                          )
                        )
                        Toast.makeText(
                          context,
                          if (isLocked) messages.conversationLocked else messages.conversationUnlocked,
                          Toast.LENGTH_SHORT
                        ).show()
                      } else {
                        Toast.makeText(context, String.format(messages.updateFailed, resp.code()), Toast.LENGTH_SHORT).show()
                      }
                    } catch (e: Exception) {
                      Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                    } finally {
                      isTogglingLock = false
                    }
                  }
                },
                modifier = Modifier.testTag("toggle_pr_lock_btn")
              ) {
                Icon(
                  imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                  contentDescription = stringResource(if (isLocked) R.string.unlock_conversation else R.string.lock_conversation),
                  tint = if (isLocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(20.dp)
                )
              }
            }
            IconButton(
              onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(issue.htmlUrl))) }
            ) {
              Icon(Icons.Default.OpenInBrowser, contentDescription = stringResource(R.string.pr_detail_open_in_github))
            }
          }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = currentTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
          )
          if (hasToken) {
            IconButton(
              onClick = { showEditPrDialog = true },
              modifier = Modifier.testTag("edit_pr_header_btn")
            ) {
              Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit_issue_pr), modifier = Modifier.size(18.dp))
            }
          }
        }

        prDetail?.let { detail ->
          Spacer(modifier = Modifier.height(8.dp))
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "${detail.base.ref} ← ${detail.head.ref}",
                  fontFamily = JetBrainsMonoFontFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer
                )
              }
            }
            Text(
              text = "+${detail.additions}",
              fontFamily = JetBrainsMonoFontFamily,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = GithubGreenLight
            )
            Text(
              text = "-${detail.deletions}",
              fontFamily = JetBrainsMonoFontFamily,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = GithubRed
            )
            Text(
              text = "${detail.changedFiles} archivos",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      SecondaryTabRow(selectedTabIndex = selectedPrTab) {
        Tab(
          selected = selectedPrTab == 0,
          onClick = { selectedPrTab = 0 },
          text = { Text(stringResource(R.string.pr_tab_summary), maxLines = 1) }
        )
        Tab(
          selected = selectedPrTab == 1,
          onClick = { selectedPrTab = 1 },
          text = { Text("${stringResource(R.string.pr_tab_files)} (${prFiles.size})", maxLines = 1) }
        )
        Tab(
          selected = selectedPrTab == 2,
          onClick = { selectedPrTab = 2 },
          text = { Text("${stringResource(R.string.pr_tab_checks)} (${checkRuns.size})", maxLines = 1) }
        )
        Tab(
          selected = selectedPrTab == 3,
          onClick = { selectedPrTab = 3 },
          text = { Text("${stringResource(R.string.pr_tab_commits)} (${prCommits.size})", maxLines = 1) },
          modifier = Modifier.testTag("pr_tab_commits")
        )
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 240.dp, max = 440.dp)
      ) {
        when {
          isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
          errorMsg != null -> Text(
            text = errorMsg.orEmpty(),
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier
              .align(Alignment.Center)
              .padding(16.dp)
          )
          selectedPrTab == 0 -> Column(
            modifier = Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            // AI Review + Real PR Actions
            FilledTonalButton(
              onClick = { requestAiReview() },
              enabled = aiReviewState !is AiUiState.Loading && aiReviewState !is AiUiState.Streaming,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("pr_ai_review_btn")
            ) {
              Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                when (aiReviewState) {
                  AiUiState.Loading, is AiUiState.Streaming -> stringResource(R.string.pr_detail_ai_reviewing)
                  else -> stringResource(R.string.ai_review_pr)
                }
              )
            }

            if (hasToken && currentState == "open" && prDetail?.merged != true) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                OutlinedButton(
                  onClick = { showReviewDialog = true },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("pr_open_review_dialog_btn")
                ) {
                  Text(stringResource(R.string.pr_review_action))
                }
                FilledTonalButton(
                  onClick = { showMergeDialog = true },
                  colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = GithubGreenLight.copy(alpha = 0.22f),
                    contentColor = GithubGreenLight
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("pr_open_merge_dialog_btn")
                ) {
                  Icon(Icons.Default.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.pr_merge_action))
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                if (prDetail?.isDraft == true && !prDetail?.nodeId.isNullOrBlank()) {
                  OutlinedButton(
                    enabled = !isMarkingReady,
                    onClick = {
                      val nodeId = prDetail?.nodeId ?: return@OutlinedButton
                      if (isMarkingReady) return@OutlinedButton
                      isMarkingReady = true
                      scope.launch {
                        try {
                          val mutation = """
                            mutation(${'$'}id: ID!) {
                              markPullRequestReadyForReview(input: { pullRequestId: ${'$'}id }) {
                                pullRequest { id isDraft }
                              }
                            }
                          """.trimIndent()
                          val resp = apiService.executeGraphQL(
                            GraphQLRequest(query = mutation, variables = mapOf("id" to nodeId))
                          )
                          if (resp.errors.isNullOrEmpty()) {
                            prDetail = prDetail?.copy(isDraft = false)
                            Toast.makeText(context, messages.markedReady, Toast.LENGTH_SHORT).show()
                          } else {
                            Toast.makeText(
                              context,
                              resp.errors.firstOrNull()?.message ?: messages.undoDraftFailed,
                              Toast.LENGTH_SHORT
                            ).show()
                          }
                        } catch (e: Exception) {
                          Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                        } finally {
                          isMarkingReady = false
                        }
                      }
                    },
                    modifier = Modifier
                      .weight(1f)
                      .testTag("pr_mark_ready_btn")
                  ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = if (isMarkingReady) "Actualizando…" else stringResource(R.string.mark_ready_review),
                      style = MaterialTheme.typography.labelSmall,
                      maxLines = 1
                    )
                  }
                }

                if (prDetail != null) {
                  OutlinedButton(
                    enabled = !isUpdatingBranch,
                    onClick = {
                      val headSha = prDetail?.head?.sha
                      if (isUpdatingBranch) return@OutlinedButton
                      isUpdatingBranch = true
                      scope.launch {
                        try {
                          val resp = apiService.updatePullBranch(
                            owner = owner,
                            repo = repoName,
                            pullNumber = issue.number,
                            request = UpdatePullBranchRequest(expectedHeadSha = headSha)
                          )
                          if (resp.isSuccessful) {
                            Toast.makeText(context, messages.branchUpdated, Toast.LENGTH_SHORT).show()
                            try {
                              val refreshed = apiService.getPullRequestDetail(owner, repoName, issue.number)
                              prDetail = refreshed
                              checkRuns = apiService.getCheckRuns(owner, repoName, refreshed.head.sha).checkRuns
                            } catch (_: Exception) { }
                          } else {
                            val hint = if (resp.code() == 422) messages.branchUpdateFailed else String.format(messages.errorCode, resp.code())
                            Toast.makeText(context, hint, Toast.LENGTH_SHORT).show()
                          }
                        } catch (e: Exception) {
                          Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                        } finally {
                          isUpdatingBranch = false
                        }
                      }
                    },
                    modifier = Modifier
                      .weight(1f)
                      .testTag("pr_update_branch_btn")
                  ) {
                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = if (isUpdatingBranch) "Sincronizando…" else stringResource(R.string.update_pr_branch),
                      style = MaterialTheme.typography.labelSmall,
                      maxLines = 1
                    )
                  }
                }
              }
            }

            if (hasToken || currentLabels.isNotEmpty()) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                currentLabels.forEach { label ->
                  val badgeColor = GitHubFormatters.parseHexColor(label.color, MaterialTheme.colorScheme.primary)
                  Surface(
                    shape = CircleShape,
                    color = badgeColor.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f))
                  ) {
                    Text(
                      text = label.name,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurface,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                  }
                }
                if (hasToken) {
                  OutlinedButton(
                    onClick = { showLabelsDialog = true },
                    modifier = Modifier.testTag("pr_edit_labels_btn")
                  ) {
                    Icon(Icons.Default.Label, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.edit_labels), style = MaterialTheme.typography.labelSmall)
                  }
                  OutlinedButton(
                    onClick = { showMetaDialog = true },
                    modifier = Modifier.testTag("pr_edit_meta_btn")
                  ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.edit_assignees_milestone), style = MaterialTheme.typography.labelSmall)
                  }
                  OutlinedButton(
                    onClick = { showReviewersDialog = true },
                    modifier = Modifier.testTag("pr_request_reviewers_btn")
                  ) {
                    Icon(Icons.Default.RateReview, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.request_reviewers), style = MaterialTheme.typography.labelSmall)
                  }
                }
              }
            }

            ReactionBar(
              owner = owner,
              repoName = repoName,
              issueNumber = issue.number,
              hasToken = hasToken,
              apiService = apiService
            )

            when (val st = aiReviewState) {
              is AiUiState.Loading -> LinearAiNotice(stringResource(R.string.pr_detail_ai_analyzing))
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

            if (!currentBody.isNullOrBlank()) {
              MarkdownView(content = currentBody.orEmpty())
            } else {
              Text(stringResource(R.string.pr_detail_no_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Comentarios (${comments.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (comments.isEmpty()) {
              Text(stringResource(R.string.pr_detail_no_comments), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
              comments.forEach { c ->
                Card(
                  modifier = Modifier.fillMaxWidth(),
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                  Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      if (!c.user?.avatarUrl.isNullOrEmpty()) {
                        AsyncImage(
                          model = c.user?.avatarUrl,
                          contentDescription = c.user?.login,
                          modifier = Modifier.size(20.dp).clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                      }
                      Text(
                        text = "@${c.user?.login ?: stringResource(R.string.pr_detail_fallback_user)} · ${GitHubFormatters.formatRelativeTime(c.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    MarkdownView(content = c.body)
                    if (hasToken) {
                      CommentActionsRow(
                        owner = owner,
                        repoName = repoName,
                        commentId = c.id,
                        apiService = apiService,
                        onEdit = { editingComment = c },
                        onDelete = { deletingComment = c },
                        onQuote = {
                          val quoted = c.body.lines().firstOrNull()?.take(180).orEmpty()
                          if (quoted.isNotBlank()) {
                            newComment = buildString {
                              if (newComment.isNotBlank()) {
                                append(newComment.trimEnd())
                                append("\n\n")
                              }
                              append("> $quoted\n")
                            }
                          }
                        }
                      )
                    }
                  }
                }
              }
            }

            if (hasToken) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                OutlinedTextField(
                  value = newComment,
                  onValueChange = { newComment = it },
                  placeholder = { Text(stringResource(R.string.pr_detail_comment_placeholder)) },
                  maxLines = 3,
                  modifier = Modifier.weight(1f)
                )
                FilledIconButton(
                  onClick = {
                    val body = newComment.trim()
                    if (body.isEmpty() || isSendingComment) return@FilledIconButton
                    isSendingComment = true
                    scope.launch {
                      try {
                        val created = apiService.createIssueComment(owner, repoName, issue.number, CreateCommentRequest(body))
                        comments = comments + created
                        newComment = ""
                        onCommentPosted()
                        Toast.makeText(context, messages.commentPublished, Toast.LENGTH_SHORT).show()
                      } catch (e: Exception) {
                        Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                      } finally {
                        isSendingComment = false
                      }
                    }
                  },
                  enabled = !isSendingComment && newComment.isNotBlank(),
                  modifier = Modifier.size(48.dp)
                ) {
                  Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.pr_detail_publish_comment))
                }
              }
            }
          }

          selectedPrTab == 1 -> {
            if (prFiles.isEmpty()) {
              Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.pr_detail_no_files), color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            } else {
              LazyColumn(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                items(prFiles, key = { it.filename }) { file ->
                  DiffFileCard(
                    file = file,
                    reviewComments = reviewComments.filter { it.path == file.filename },
                    onLineClick = if (hasToken && prDetail?.head?.sha != null) { line ->
                      inlineDraftTarget = file.filename to line
                      inlineDraftText = ""
                    } else null,
                    onReplyClick = if (hasToken) { rc ->
                      replyingReviewComment = rc
                      replyReviewText = ""
                    } else null
                  )
                }
              }
            }
          }

          selectedPrTab == 2 -> {
            when {
              isChecksLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
              checkRuns.isEmpty() -> Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.pr_detail_no_checks), color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              else -> LazyColumn(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                items(checkRuns, key = { it.id }) { check ->
                  val (icon, tint, statusLabel) = when {
                    check.status != "completed" -> Triple(Icons.Default.Schedule, GithubAmber, stringResource(R.string.pr_detail_check_running))
                    check.conclusion == "success" -> Triple(Icons.Default.CheckCircle, GithubGreenLight, stringResource(R.string.pr_detail_check_success))
                    check.conclusion == "failure" || check.conclusion == "timed_out" -> Triple(Icons.Default.Cancel, GithubRed, stringResource(R.string.pr_detail_check_failed))
                    else -> Triple(Icons.Default.Schedule, MaterialTheme.colorScheme.onSurfaceVariant, check.conclusion ?: check.status)
                  }
                  Card(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(MaterialTheme.shapes.medium)
                      .clickable(enabled = !check.htmlUrl.isNullOrBlank()) {
                        check.htmlUrl?.let { url ->
                          context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                      },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                  ) {
                    Row(
                      modifier = Modifier.padding(12.dp),
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Icon(icon, contentDescription = statusLabel, tint = tint, modifier = Modifier.size(20.dp))
                      Spacer(modifier = Modifier.width(10.dp))
                      Column(modifier = Modifier.weight(1f)) {
                        Text(check.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(statusLabel, style = MaterialTheme.typography.bodySmall, color = tint)
                      }
                      if (!check.htmlUrl.isNullOrBlank()) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = stringResource(R.string.pr_detail_view_check), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                      }
                    }
                  }
                }
              }
            }
          }

          selectedPrTab == 3 -> {
            if (prCommits.isEmpty()) {
              Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.pr_detail_no_commits), color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            } else {
              LazyColumn(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                items(prCommits, key = { it.sha }) { c ->
                  Card(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(MaterialTheme.shapes.medium)
                      .clickable { selectedPrCommitSha = c.sha }
                      .testTag("pr_commit_item_${c.sha.take(7)}"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                  ) {
                    Row(
                      modifier = Modifier.padding(12.dp),
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Icon(
                        Icons.Default.Commit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                      )
                      Spacer(modifier = Modifier.width(10.dp))
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = c.commit.message.lines().firstOrNull().orEmpty(),
                          style = MaterialTheme.typography.bodyMedium,
                          fontWeight = FontWeight.Medium,
                          maxLines = 2,
                          overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        val author = c.author?.login ?: c.commit.author?.name ?: stringResource(R.string.pr_detail_fallback_author)
                        val rel = GitHubFormatters.formatRelativeTime(c.commit.author?.date)
                        Text(
                          text = "$author${if (rel.isNotEmpty()) " · $rel" else ""}",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                      }
                      Spacer(modifier = Modifier.width(8.dp))
                      Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(
                          text = c.sha.take(7),
                          fontFamily = JetBrainsMonoFontFamily,
                          style = MaterialTheme.typography.labelSmall,
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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

  if (showReviewDialog) {
    SubmitPrReviewDialog(
      owner = owner,
      repoName = repoName,
      prNumber = issue.number,
      apiService = apiService,
      onSubmitted = { event ->
        val msg = when (event) {
          "APPROVE" -> messages.reviewApproved
          "REQUEST_CHANGES" -> messages.reviewChanges
          else -> messages.reviewPublished
        }
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
      },
      onDismiss = { showReviewDialog = false }
    )
  }

  if (showMergeDialog) {
    MergePullRequestDialog(
      owner = owner,
      repoName = repoName,
      prNumber = issue.number,
      defaultTitle = prDetail?.title ?: issue.title,
      apiService = apiService,
      onMerged = { msg ->
        currentState = "closed"
        prDetail = prDetail?.copy(state = "closed", merged = true)
        onStateChanged("closed")
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
      },
      onDismiss = { showMergeDialog = false }
    )
  }

  if (showLabelsDialog) {
    EditLabelsDialog(
      owner = owner,
      repoName = repoName,
      issueNumber = issue.number,
      currentLabels = currentLabels,
      apiService = apiService,
      onSaved = { updated ->
        currentLabels = updated
        onLabelsUpdated(updated)
        Toast.makeText(context, messages.labelsUpdated, Toast.LENGTH_SHORT).show()
      },
      onDismiss = { showLabelsDialog = false }
    )
  }

  if (showMetaDialog) {
    EditIssueMetaDialog(
      owner = owner,
      repoName = repoName,
      issueNumber = issue.number,
      currentAssignees = currentAssignees,
      currentMilestone = currentMilestone,
      apiService = apiService,
      onSaved = { updated ->
        currentAssignees = updated.assignees
        currentMilestone = updated.milestone
        onMetaUpdated(updated)
        Toast.makeText(context, messages.metaUpdated, Toast.LENGTH_SHORT).show()
      },
      onDismiss = { showMetaDialog = false }
    )
  }

  if (showEditPrDialog) {
    EditIssueContentDialog(
      owner = owner,
      repoName = repoName,
      issueNumber = issue.number,
      initialTitle = currentTitle,
      initialBody = currentBody.orEmpty(),
      apiService = apiService,
      onSaved = { updated ->
        currentTitle = updated.title
        currentBody = updated.body
        prDetail = prDetail?.copy(title = updated.title, body = updated.body)
        onMetaUpdated(updated)
        Toast.makeText(context, messages.prUpdated, Toast.LENGTH_SHORT).show()
      },
      onDismiss = { showEditPrDialog = false }
    )
  }

  editingComment?.let { target ->
    EditCommentDialog(
      owner = owner,
      repoName = repoName,
      comment = target,
      apiService = apiService,
      onSaved = { updated ->
        comments = comments.map { if (it.id == updated.id) updated else it }
        Toast.makeText(context, messages.commentUpdated, Toast.LENGTH_SHORT).show()
      },
      onDismiss = { editingComment = null }
    )
  }

  deletingComment?.let { target ->
    AlertDialog(
      onDismissRequest = { deletingComment = null },
      title = { Text(stringResource(R.string.delete_comment)) },
      text = { Text(stringResource(R.string.pr_detail_delete_comment_confirm)) },
      confirmButton = {
        Button(
          onClick = {
            deletingComment = null
            scope.launch {
              try {
                val resp = apiService.deleteIssueComment(owner, repoName, target.id)
                if (resp.isSuccessful) {
                  comments = comments.filterNot { it.id == target.id }
                  Toast.makeText(context, messages.commentDeleted, Toast.LENGTH_SHORT).show()
                } else {
                  Toast.makeText(context, String.format(messages.deleteFailed, resp.code()), Toast.LENGTH_SHORT).show()
                }
              } catch (e: Exception) {
                Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
              }
            }
          }
        ) { Text(stringResource(R.string.common_delete)) }
      },
      dismissButton = {
        TextButton(onClick = { deletingComment = null }) { Text(stringResource(R.string.common_cancel)) }
      }
    )
  }

  if (showReviewersDialog) {
    RequestReviewersDialog(
      owner = owner,
      repoName = repoName,
      prNumber = issue.number,
      apiService = apiService,
      onRequested = { list ->
        Toast.makeText(
          context,
          String.format(messages.reviewRequested, list.joinToString(", ") { "@$it" }),
          Toast.LENGTH_SHORT
        ).show()
      },
      onDismiss = { showReviewersDialog = false }
    )
  }

  val draftTarget = inlineDraftTarget
  val headSha = prDetail?.head?.sha
  if (draftTarget != null && headSha != null) {
    val (targetPath, targetLine) = draftTarget
    AlertDialog(
      onDismissRequest = { if (!isSendingInlineComment) inlineDraftTarget = null },
      title = { Text("Comentar línea $targetLine") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = targetPath,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
          )
          OutlinedTextField(
            value = inlineDraftText,
            onValueChange = { inlineDraftText = it },
            placeholder = { Text(stringResource(R.string.pr_detail_review_comment_placeholder)) },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("inline_review_comment_input")
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val body = inlineDraftText.trim()
            if (body.isEmpty() || isSendingInlineComment) return@Button
            isSendingInlineComment = true
            scope.launch {
              try {
                val created = apiService.createPullReviewComment(
                  owner = owner,
                  repo = repoName,
                  pullNumber = issue.number,
                  request = CreatePullReviewCommentRequest(
                    body = body,
                    commitId = headSha,
                    path = targetPath,
                    line = targetLine,
                    side = "RIGHT"
                  )
                )
                reviewComments = reviewComments + created
                inlineDraftTarget = null
                inlineDraftText = ""
                Toast.makeText(context, messages.inlineCommentPublished, Toast.LENGTH_SHORT).show()
              } catch (e: Exception) {
                Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
              } finally {
                isSendingInlineComment = false
              }
            }
          },
          enabled = !isSendingInlineComment && inlineDraftText.isNotBlank(),
          modifier = Modifier.testTag("submit_inline_comment_btn")
        ) {
          Text(
                  if (isSendingInlineComment) stringResource(R.string.pr_detail_sending)
                  else stringResource(R.string.pr_detail_publish)
                )
        }
      },
      dismissButton = {
        TextButton(
          onClick = { inlineDraftTarget = null },
          enabled = !isSendingInlineComment
        ) {
          Text(stringResource(R.string.common_cancel))
        }
      }
    )
  }

  replyingReviewComment?.let { parentComment ->
    AlertDialog(
      onDismissRequest = { if (!isSendingReviewReply) replyingReviewComment = null },
      title = {
        Text(
          String.format(
            stringResource(R.string.pr_detail_reply_to),
            parentComment.user?.login ?: stringResource(R.string.pr_detail_fallback_reviewer)
          )
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "${parentComment.path}${parentComment.line?.let { ":$it" }.orEmpty()}",
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
          )
          OutlinedTextField(
            value = replyReviewText,
            onValueChange = { replyReviewText = it },
            placeholder = { Text(stringResource(R.string.pr_detail_reply_placeholder)) },
            minLines = 2,
            maxLines = 5,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("reply_review_comment_input")
          )
        }
      },
      confirmButton = {
        Button(
          enabled = !isSendingReviewReply && replyReviewText.isNotBlank(),
          onClick = {
            val body = replyReviewText.trim()
            if (body.isEmpty() || isSendingReviewReply) return@Button
            isSendingReviewReply = true
            scope.launch {
              try {
                val rootId = parentComment.inReplyToId ?: parentComment.id
                val created = apiService.replyPullReviewComment(
                  owner = owner,
                  repo = repoName,
                  pullNumber = issue.number,
                  request = ReplyPullReviewCommentRequest(body = body, inReplyTo = rootId)
                )
                reviewComments = reviewComments + created
                replyingReviewComment = null
                replyReviewText = ""
                Toast.makeText(context, messages.replyPublished, Toast.LENGTH_SHORT).show()
              } catch (e: Exception) {
                Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
              } finally {
                isSendingReviewReply = false
              }
            }
          },
          modifier = Modifier.testTag("submit_reply_review_btn")
        ) {
          Text(
                  if (isSendingReviewReply) stringResource(R.string.pr_detail_sending)
                  else stringResource(R.string.reply_comment)
                )
        }
      },
      dismissButton = {
        TextButton(onClick = { replyingReviewComment = null }, enabled = !isSendingReviewReply) {
          Text(stringResource(R.string.common_cancel))
        }
      }
    )
  }

  selectedPrCommitSha?.let { sha ->
    CommitDiffSheet(
      owner = owner,
      repoName = repoName,
      sha = sha,
      apiService = apiService,
      aiRepository = aiRepository,
      onDismiss = { selectedPrCommitSha = null }
    )
  }
}

@Composable
private fun LinearAiNotice(text: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.padding(vertical = 4.dp)
  ) {
    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
internal fun DiffFileCard(
  file: GitHubPullRequestFile,
  reviewComments: List<GitHubPullReviewComment> = emptyList(),
  onLineClick: ((Int) -> Unit)? = null,
  onReplyClick: ((GitHubPullReviewComment) -> Unit)? = null
) {
  var expanded by remember(file.filename) {
    mutableStateOf((file.patch != null && file.changes <= 120) || reviewComments.isNotEmpty())
  }
  val hunkRegex = remember { Regex("""@@ -\d+(?:,\d+)? \+(\d+)""") }
  val statusColor = when (file.status) {
    "added" -> GithubGreenLight
    "removed" -> GithubRed
    "renamed" -> GithubPurple
    else -> GithubAmber
  }

  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
  ) {
    Column {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { expanded = !expanded }
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(Icons.Default.Code, contentDescription = null, tint = statusColor, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = file.filename,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(file.status, style = MaterialTheme.typography.labelSmall, color = statusColor)
            if (file.additions > 0) {
              Text("+${file.additions}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = GithubGreenLight)
            }
            if (file.deletions > 0) {
              Text("-${file.deletions}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = GithubRed)
            }
            if (reviewComments.isNotEmpty()) {
              Text(
                text = "${reviewComments.size} coment.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
              )
            }
          }
        }
        Icon(
          imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
          contentDescription = if (expanded) stringResource(R.string.pr_detail_hide_diff)
        else stringResource(R.string.pr_detail_show_diff),
          tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      if (expanded) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (file.patch.isNullOrBlank()) {
          Text(
            text = stringResource(R.string.pr_detail_no_diff_preview),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp)
          )
        } else {
          if (onLineClick != null) {
            Text(
              text = stringResource(R.string.pr_detail_inline_hint),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
          }
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
              .padding(vertical = 6.dp)
          ) {
            var rightLine = 0
            file.patch.lines().take(250).forEach { line ->
              val isAdded = line.startsWith("+") && !line.startsWith("+++")
              val isRemoved = line.startsWith("-") && !line.startsWith("---")
              val isHunk = line.startsWith("@@")
              val isFileHeader = line.startsWith("+++") || line.startsWith("---")
              var clickableLine: Int? = null
              if (isHunk) {
                hunkRegex.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let {
                  rightLine = it
                }
              } else if (!isFileHeader && (isAdded || !isRemoved)) {
                clickableLine = rightLine
                rightLine += 1
              }
              val bgColor = when {
                isAdded -> GithubGreenLight.copy(alpha = 0.16f)
                isRemoved -> GithubRed.copy(alpha = 0.16f)
                isHunk -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                else -> Color.Transparent
              }
              val textColor = when {
                isAdded -> GithubGreenLight
                isRemoved -> GithubRed
                isHunk -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
              }
              val displayText = if (onLineClick != null && clickableLine != null && clickableLine > 0) {
                "${clickableLine.toString().padStart(4)} $line"
              } else {
                line
              }
              val lineMod = Modifier
                .fillMaxWidth()
                .background(bgColor)
                .let { mod ->
                  if (onLineClick != null && clickableLine != null && clickableLine > 0) {
                    mod.clickable { onLineClick(clickableLine) }
                  } else {
                    mod
                  }
                }
                .padding(horizontal = 10.dp, vertical = if (onLineClick != null) 3.dp else 1.dp)
              Text(
                text = displayText,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
                modifier = lineMod
              )
            }
          }
        }

        if (reviewComments.isNotEmpty()) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(
              text = "Comentarios de revisión (${reviewComments.size})",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary
            )
            val suggestionRegex = remember { Regex("```suggestion\\s*\\n([\\s\\S]*?)```") }
            val localContext = LocalContext.current
            val suggestionClipLabel = stringResource(R.string.pr_detail_suggestion_clip)
            val suggestionCopied = stringResource(R.string.pr_detail_suggestion_copied)
            reviewComments.forEach { rc ->
              val isReply = rc.inReplyToId != null
              val suggestionMatch = suggestionRegex.find(rc.body)
              val suggestedCode = suggestionMatch?.groupValues?.getOrNull(1)?.trimEnd()
              Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isReply) 0.16f else 0.25f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(start = if (isReply) 14.dp else 0.dp)
              ) {
                Column(modifier = Modifier.padding(10.dp)) {
                  val lineNum = rc.line ?: rc.originalLine
                  val lineLabel = stringResource(R.string.pr_detail_line)
                  val rel = GitHubFormatters.formatRelativeTime(rc.createdAt)
                  Text(
                    text = buildString {
                      if (isReply) append("↳ ")
                      append("@" + (rc.user?.login ?: stringResource(R.string.pr_detail_fallback_reviewer)))
                      if (lineNum != null) append(" · " + String.format(lineLabel, lineNum))
                      if (rel.isNotEmpty()) append(" · $rel")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  MarkdownView(content = rc.body)
                  if (suggestedCode != null || onReplyClick != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      if (suggestedCode != null) {
                        TextButton(
                          onClick = {
                            val clip = localContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clip.setPrimaryClip(ClipData.newPlainText(suggestionClipLabel, suggestedCode))
                            Toast.makeText(localContext, suggestionCopied, Toast.LENGTH_SHORT).show()
                          },
                          modifier = Modifier.testTag("copy_suggestion_btn_${rc.id}")
                        ) {
                          Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                          Spacer(modifier = Modifier.width(4.dp))
                          Text(stringResource(R.string.copy_suggestion), style = MaterialTheme.typography.labelSmall)
                        }
                      }
                      if (onReplyClick != null) {
                        TextButton(
                          onClick = { onReplyClick(rc) },
                          modifier = Modifier.testTag("reply_review_comment_btn_${rc.id}")
                        ) {
                          Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, modifier = Modifier.size(14.dp))
                          Spacer(modifier = Modifier.width(4.dp))
                          Text(stringResource(R.string.reply_comment), style = MaterialTheme.typography.labelSmall)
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
