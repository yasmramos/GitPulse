package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GitHubLicense(
  @Json(name = "key") val key: String? = null,
  @Json(name = "name") val name: String? = null,
  @Json(name = "spdx_id") val spdxId: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubUser(
  @Json(name = "id") val id: Long,
  @Json(name = "login") val login: String,
  @Json(name = "avatar_url") val avatarUrl: String? = null,
  @Json(name = "html_url") val htmlUrl: String? = null,
  @Json(name = "name") val name: String? = null,
  @Json(name = "bio") val bio: String? = null,
  @Json(name = "company") val company: String? = null,
  @Json(name = "location") val location: String? = null,
  @Json(name = "blog") val blog: String? = null,
  @Json(name = "twitter_username") val twitterUsername: String? = null,
  @Json(name = "public_repos") val publicRepos: Int? = null,
  @Json(name = "public_gists") val publicGists: Int? = null,
  @Json(name = "followers") val followers: Int? = null,
  @Json(name = "following") val following: Int? = null,
  @Json(name = "created_at") val createdAt: String? = null,
  @Json(name = "type") val type: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubRepo(
  @Json(name = "id") val id: Long,
  @Json(name = "name") val name: String,
  @Json(name = "full_name") val fullName: String,
  @Json(name = "description") val description: String? = null,
  @Json(name = "html_url") val htmlUrl: String,
  @Json(name = "stargazers_count") val stargazersCount: Int,
  @Json(name = "forks_count") val forksCount: Int,
  @Json(name = "watchers_count") val watchersCount: Int? = null,
  @Json(name = "open_issues_count") val openIssuesCount: Int? = null,
  @Json(name = "language") val language: String? = null,
  @Json(name = "owner") val owner: GitHubUser,
  @Json(name = "updated_at") val updatedAt: String? = null,
  @Json(name = "pushed_at") val pushedAt: String? = null,
  @Json(name = "default_branch") val defaultBranch: String? = null,
  @Json(name = "topics") val topics: List<String>? = null,
  @Json(name = "license") val license: GitHubLicense? = null,
  @Json(name = "private") val isPrivate: Boolean? = null,
  @Json(name = "archived") val isArchived: Boolean? = null,
  @Json(name = "homepage") val homepage: String? = null
)

@JsonClass(generateAdapter = true)
data class RepoSearchResponse(
  @Json(name = "total_count") val totalCount: Int,
  @Json(name = "items") val items: List<GitHubRepo>
)

@JsonClass(generateAdapter = true)
data class UserSearchResponse(
  @Json(name = "total_count") val totalCount: Int,
  @Json(name = "items") val items: List<GitHubUser>
)

@JsonClass(generateAdapter = true)
data class ReadmeResponse(
  @Json(name = "name") val name: String,
  @Json(name = "sha") val sha: String? = null,
  @Json(name = "content") val content: String? = null,
  @Json(name = "encoding") val encoding: String? = null,
  @Json(name = "download_url") val downloadUrl: String? = null,
  @Json(name = "size") val size: Long? = null
)

@JsonClass(generateAdapter = true)
data class GitHubContentItem(
  @Json(name = "name") val name: String,
  @Json(name = "path") val path: String,
  @Json(name = "type") val type: String,
  @Json(name = "size") val size: Long = 0L,
  @Json(name = "html_url") val htmlUrl: String? = null,
  @Json(name = "download_url") val downloadUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubLabel(
  @Json(name = "name") val name: String,
  @Json(name = "color") val color: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubPullRequestRef(
  @Json(name = "url") val url: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubIssue(
  @Json(name = "id") val id: Long,
  @Json(name = "number") val number: Int,
  @Json(name = "title") val title: String,
  @Json(name = "state") val state: String,
  @Json(name = "body") val body: String? = null,
  @Json(name = "html_url") val htmlUrl: String,
  @Json(name = "comments") val comments: Int = 0,
  @Json(name = "created_at") val createdAt: String? = null,
  @Json(name = "updated_at") val updatedAt: String? = null,
  @Json(name = "user") val user: GitHubUser? = null,
  @Json(name = "labels") val labels: List<GitHubLabel> = emptyList(),
  @Json(name = "assignees") val assignees: List<GitHubUser> = emptyList(),
  @Json(name = "milestone") val milestone: GitHubMilestone? = null,
  @Json(name = "pull_request") val pullRequest: GitHubPullRequestRef? = null,
  @Json(name = "repository_url") val repositoryUrl: String? = null,
  @Json(name = "locked") val isLocked: Boolean = false
) {
  val isPullRequest: Boolean get() = pullRequest != null
  val repoFullName: String?
    get() = repositoryUrl?.substringAfter("/repos/", "")?.takeIf { it.contains("/") }
}

@JsonClass(generateAdapter = true)
data class GitHubIssueComment(
  @Json(name = "id") val id: Long,
  @Json(name = "body") val body: String,
  @Json(name = "created_at") val createdAt: String? = null,
  @Json(name = "updated_at") val updatedAt: String? = null,
  @Json(name = "user") val user: GitHubUser? = null
)

@JsonClass(generateAdapter = true)
data class CreateIssueRequest(
  @Json(name = "title") val title: String,
  @Json(name = "body") val body: String? = null
)

@JsonClass(generateAdapter = true)
data class CreateCommentRequest(
  @Json(name = "body") val body: String
)

@JsonClass(generateAdapter = true)
data class GitHubBranchCommitRef(
  @Json(name = "sha") val sha: String
)

@JsonClass(generateAdapter = true)
data class GitHubTreeEntry(
  @Json(name = "path") val path: String,
  @Json(name = "type") val type: String,
  @Json(name = "sha") val sha: String = "",
  @Json(name = "size") val size: Long = 0L
)

@JsonClass(generateAdapter = true)
data class GitHubTree(
  @Json(name = "sha") val sha: String = "",
  @Json(name = "truncated") val truncated: Boolean = false,
  @Json(name = "tree") val tree: List<GitHubTreeEntry> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubBranch(
  @Json(name = "name") val name: String,
  @Json(name = "protected") val isProtected: Boolean = false,
  @Json(name = "commit") val commit: GitHubBranchCommitRef? = null
)

@JsonClass(generateAdapter = true)
data class GitHubCommitAuthorInfo(
  @Json(name = "name") val name: String? = null,
  @Json(name = "date") val date: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubCommitDetail(
  @Json(name = "message") val message: String,
  @Json(name = "author") val author: GitHubCommitAuthorInfo? = null
)

@JsonClass(generateAdapter = true)
data class GitHubCommitItem(
  @Json(name = "sha") val sha: String,
  @Json(name = "html_url") val htmlUrl: String,
  @Json(name = "commit") val commit: GitHubCommitDetail,
  @Json(name = "author") val author: GitHubUser? = null
)

@JsonClass(generateAdapter = true)
data class GitHubRelease(
  @Json(name = "id") val id: Long,
  @Json(name = "tag_name") val tagName: String,
  @Json(name = "name") val name: String? = null,
  @Json(name = "body") val body: String? = null,
  @Json(name = "html_url") val htmlUrl: String,
  @Json(name = "published_at") val publishedAt: String? = null,
  @Json(name = "prerelease") val isPrerelease: Boolean = false,
  @Json(name = "draft") val isDraft: Boolean = false,
  @Json(name = "author") val author: GitHubUser? = null,
  @Json(name = "assets") val assets: List<GitHubReleaseAsset> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubNotificationSubject(
  @Json(name = "title") val title: String,
  @Json(name = "type") val type: String, // "Issue", "PullRequest", "Release", etc.
  @Json(name = "url") val url: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubNotificationRepo(
  @Json(name = "full_name") val fullName: String,
  @Json(name = "name") val name: String,
  @Json(name = "owner") val owner: GitHubUser
)

@JsonClass(generateAdapter = true)
data class GitHubNotification(
  @Json(name = "id") val id: String,
  @Json(name = "unread") val unread: Boolean,
  @Json(name = "reason") val reason: String,
  @Json(name = "updated_at") val updatedAt: String? = null,
  @Json(name = "subject") val subject: GitHubNotificationSubject,
  @Json(name = "repository") val repository: GitHubNotificationRepo
)

@JsonClass(generateAdapter = true)
data class GitHubEventActor(
  @Json(name = "login") val login: String,
  @Json(name = "avatar_url") val avatarUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubEventRepo(
  @Json(name = "name") val name: String
)

@JsonClass(generateAdapter = true)
data class GitHubEvent(
  @Json(name = "id") val id: String,
  @Json(name = "type") val type: String,
  @Json(name = "actor") val actor: GitHubEventActor,
  @Json(name = "repo") val repo: GitHubEventRepo,
  @Json(name = "created_at") val createdAt: String? = null
)

@JsonClass(generateAdapter = true)
data class RateLimitBucket(
  @Json(name = "limit") val limit: Int,
  @Json(name = "remaining") val remaining: Int,
  @Json(name = "reset") val reset: Long
)

@JsonClass(generateAdapter = true)
data class RateLimitResources(
  @Json(name = "core") val core: RateLimitBucket? = null,
  @Json(name = "search") val search: RateLimitBucket? = null
)

@JsonClass(generateAdapter = true)
data class RateLimitResponse(
  @Json(name = "resources") val resources: RateLimitResources? = null
)

@JsonClass(generateAdapter = true)
data class UpdateIssueRequest(
  @Json(name = "state") val state: String
)

@JsonClass(generateAdapter = true)
data class GitHubPullRequestBranchRef(
  @Json(name = "ref") val ref: String,
  @Json(name = "sha") val sha: String
)

@JsonClass(generateAdapter = true)
data class GitHubPullRequestDetail(
  @Json(name = "number") val number: Int,
  @Json(name = "node_id") val nodeId: String? = null,
  @Json(name = "title") val title: String,
  @Json(name = "state") val state: String,
  @Json(name = "body") val body: String? = null,
  @Json(name = "html_url") val htmlUrl: String,
  @Json(name = "merged") val merged: Boolean = false,
  @Json(name = "draft") val isDraft: Boolean = false,
  @Json(name = "mergeable_state") val mergeableState: String? = null,
  @Json(name = "additions") val additions: Int = 0,
  @Json(name = "deletions") val deletions: Int = 0,
  @Json(name = "changed_files") val changedFiles: Int = 0,
  @Json(name = "commits") val commits: Int = 0,
  @Json(name = "comments") val comments: Int = 0,
  @Json(name = "head") val head: GitHubPullRequestBranchRef,
  @Json(name = "base") val base: GitHubPullRequestBranchRef,
  @Json(name = "user") val user: GitHubUser? = null,
  @Json(name = "labels") val labels: List<GitHubLabel> = emptyList(),
  @Json(name = "created_at") val createdAt: String? = null,
  @Json(name = "updated_at") val updatedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubPullRequestFile(
  @Json(name = "sha") val sha: String? = null,
  @Json(name = "filename") val filename: String,
  @Json(name = "status") val status: String,
  @Json(name = "additions") val additions: Int = 0,
  @Json(name = "deletions") val deletions: Int = 0,
  @Json(name = "changes") val changes: Int = 0,
  @Json(name = "patch") val patch: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubCheckRun(
  @Json(name = "id") val id: Long,
  @Json(name = "name") val name: String,
  @Json(name = "status") val status: String,
  @Json(name = "conclusion") val conclusion: String? = null,
  @Json(name = "html_url") val htmlUrl: String? = null,
  @Json(name = "started_at") val startedAt: String? = null,
  @Json(name = "completed_at") val completedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubCheckRunsResponse(
  @Json(name = "total_count") val totalCount: Int = 0,
  @Json(name = "check_runs") val checkRuns: List<GitHubCheckRun> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubWorkflowRun(
  @Json(name = "id") val id: Long,
  @Json(name = "name") val name: String? = null,
  @Json(name = "display_title") val displayTitle: String? = null,
  @Json(name = "head_branch") val headBranch: String? = null,
  @Json(name = "head_sha") val headSha: String? = null,
  @Json(name = "event") val event: String? = null,
  @Json(name = "status") val status: String,
  @Json(name = "conclusion") val conclusion: String? = null,
  @Json(name = "run_number") val runNumber: Int = 0,
  @Json(name = "html_url") val htmlUrl: String,
  @Json(name = "created_at") val createdAt: String? = null,
  @Json(name = "updated_at") val updatedAt: String? = null,
  @Json(name = "path") val path: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubWorkflowRunsResponse(
  @Json(name = "total_count") val totalCount: Int = 0,
  @Json(name = "workflow_runs") val workflowRuns: List<GitHubWorkflowRun> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubWorkflowJobStep(
  @Json(name = "name") val name: String,
  @Json(name = "status") val status: String,
  @Json(name = "conclusion") val conclusion: String? = null,
  @Json(name = "number") val number: Int = 0
)

@JsonClass(generateAdapter = true)
data class GitHubWorkflowJob(
  @Json(name = "id") val id: Long,
  @Json(name = "name") val name: String,
  @Json(name = "status") val status: String,
  @Json(name = "conclusion") val conclusion: String? = null,
  @Json(name = "html_url") val htmlUrl: String? = null,
  @Json(name = "started_at") val startedAt: String? = null,
  @Json(name = "completed_at") val completedAt: String? = null,
  @Json(name = "steps") val steps: List<GitHubWorkflowJobStep> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubWorkflowJobsResponse(
  @Json(name = "total_count") val totalCount: Int = 0,
  @Json(name = "jobs") val jobs: List<GitHubWorkflowJob> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubCodeSearchRepoRef(
  @Json(name = "full_name") val fullName: String,
  @Json(name = "name") val name: String,
  @Json(name = "html_url") val htmlUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubCodeSearchItem(
  @Json(name = "name") val name: String,
  @Json(name = "path") val path: String,
  @Json(name = "sha") val sha: String,
  @Json(name = "html_url") val htmlUrl: String,
  @Json(name = "repository") val repository: GitHubCodeSearchRepoRef? = null
)

@JsonClass(generateAdapter = true)
data class GitHubCodeSearchResponse(
  @Json(name = "total_count") val totalCount: Int = 0,
  @Json(name = "items") val items: List<GitHubCodeSearchItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubIssueSearchResponse(
  @Json(name = "total_count") val totalCount: Int = 0,
  @Json(name = "items") val items: List<GitHubIssue> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubOrg(
  @Json(name = "id") val id: Long,
  @Json(name = "login") val login: String,
  @Json(name = "avatar_url") val avatarUrl: String? = null,
  @Json(name = "description") val description: String? = null
)

// GraphQL API models (for Discussions & Projects v2)
@JsonClass(generateAdapter = true)
data class GraphQLRequest(
  @Json(name = "query") val query: String,
  @Json(name = "variables") val variables: Map<String, String>? = null
)

@JsonClass(generateAdapter = true)
data class GraphQLError(
  @Json(name = "message") val message: String? = null,
  @Json(name = "type") val type: String? = null
)

@JsonClass(generateAdapter = true)
data class GraphQLCount(
  @Json(name = "totalCount") val totalCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class GraphQLRepoRef(
  @Json(name = "nameWithOwner") val nameWithOwner: String
)

@JsonClass(generateAdapter = true)
data class GraphQLAuthorRef(
  @Json(name = "login") val login: String? = null,
  @Json(name = "avatarUrl") val avatarUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class GraphQLDiscussionCategory(
  @Json(name = "name") val name: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubDiscussion(
  @Json(name = "id") val id: String? = null,
  @Json(name = "number") val number: Int = 0,
  @Json(name = "title") val title: String = "",
  @Json(name = "url") val url: String? = null,
  @Json(name = "createdAt") val createdAt: String? = null,
  @Json(name = "updatedAt") val updatedAt: String? = null,
  @Json(name = "isAnswered") val isAnswered: Boolean = false,
  @Json(name = "comments") val comments: GraphQLCount? = null,
  @Json(name = "category") val category: GraphQLDiscussionCategory? = null,
  @Json(name = "repository") val repository: GraphQLRepoRef? = null,
  @Json(name = "author") val author: GraphQLAuthorRef? = null
)

@JsonClass(generateAdapter = true)
data class GitHubProjectV2(
  @Json(name = "id") val id: String? = null,
  @Json(name = "number") val number: Int = 0,
  @Json(name = "title") val title: String = "",
  @Json(name = "url") val url: String? = null,
  @Json(name = "shortDescription") val shortDescription: String? = null,
  @Json(name = "closed") val closed: Boolean = false,
  @Json(name = "public") val isPublic: Boolean = false,
  @Json(name = "updatedAt") val updatedAt: String? = null,
  @Json(name = "items") val items: GraphQLCount? = null
)

@JsonClass(generateAdapter = true)
data class GraphQLDiscussionsConnection(
  @Json(name = "nodes") val nodes: List<GitHubDiscussion?> = emptyList(),
  @Json(name = "totalCount") val totalCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class GraphQLProjectsConnection(
  @Json(name = "nodes") val nodes: List<GitHubProjectV2?> = emptyList(),
  @Json(name = "totalCount") val totalCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class GraphQLViewer(
  @Json(name = "repositoryDiscussions") val repositoryDiscussions: GraphQLDiscussionsConnection? = null,
  @Json(name = "projectsV2") val projectsV2: GraphQLProjectsConnection? = null
)

@JsonClass(generateAdapter = true)
data class GraphQLDiscussionSearch(
  @Json(name = "discussionCount") val discussionCount: Int = 0,
  @Json(name = "nodes") val nodes: List<GitHubDiscussion?> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ContributionDay(
  @Json(name = "date") val date: String,
  @Json(name = "contributionCount") val contributionCount: Int = 0,
  @Json(name = "color") val color: String? = null
)

@JsonClass(generateAdapter = true)
data class ContributionWeek(
  @Json(name = "contributionDays") val contributionDays: List<ContributionDay> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ContributionCalendar(
  @Json(name = "totalContributions") val totalContributions: Int = 0,
  @Json(name = "weeks") val weeks: List<ContributionWeek> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ContributionsCollection(
  @Json(name = "contributionCalendar") val contributionCalendar: ContributionCalendar? = null
)

@JsonClass(generateAdapter = true)
data class GraphQLUserNode(
  @Json(name = "contributionsCollection") val contributionsCollection: ContributionsCollection? = null
)

@JsonClass(generateAdapter = true)
data class GraphQLDiscussionComment(
  @Json(name = "id") val id: String? = null,
  @Json(name = "body") val body: String = "",
  @Json(name = "createdAt") val createdAt: String? = null,
  @Json(name = "author") val author: GraphQLAuthorRef? = null
)

@JsonClass(generateAdapter = true)
data class GraphQLDiscussionCommentsConnection(
  @Json(name = "nodes") val nodes: List<GraphQLDiscussionComment?> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GraphQLDiscussionDetail(
  @Json(name = "id") val id: String,
  @Json(name = "number") val number: Int = 0,
  @Json(name = "title") val title: String = "",
  @Json(name = "body") val body: String? = null,
  @Json(name = "url") val url: String? = null,
  @Json(name = "createdAt") val createdAt: String? = null,
  @Json(name = "author") val author: GraphQLAuthorRef? = null,
  @Json(name = "comments") val comments: GraphQLDiscussionCommentsConnection? = null
)

@JsonClass(generateAdapter = true)
data class GraphQLDiscussionCategoryNode(
  @Json(name = "id") val id: String,
  @Json(name = "name") val name: String
)

@JsonClass(generateAdapter = true)
data class GraphQLDiscussionCategoriesConnection(
  @Json(name = "nodes") val nodes: List<GraphQLDiscussionCategoryNode?> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GraphQLRepoNode(
  @Json(name = "id") val id: String? = null,
  @Json(name = "hasDiscussionsEnabled") val hasDiscussionsEnabled: Boolean = true,
  @Json(name = "discussion") val discussion: GraphQLDiscussionDetail? = null,
  @Json(name = "discussions") val discussions: GraphQLDiscussionsConnection? = null,
  @Json(name = "discussionCategories") val discussionCategories: GraphQLDiscussionCategoriesConnection? = null,
  @Json(name = "ref") val ref: GraphQLGitRef? = null
)

@JsonClass(generateAdapter = true)
data class AddDiscussionCommentPayload(
  @Json(name = "comment") val comment: GraphQLDiscussionComment? = null
)

@JsonClass(generateAdapter = true)
data class CreateDiscussionPayload(
  @Json(name = "discussion") val discussion: GitHubDiscussion? = null
)

@JsonClass(generateAdapter = true)
data class GraphQLData(
  @Json(name = "viewer") val viewer: GraphQLViewer? = null,
  @Json(name = "search") val search: GraphQLDiscussionSearch? = null,
  @Json(name = "user") val user: GraphQLUserNode? = null,
  @Json(name = "repository") val repository: GraphQLRepoNode? = null,
  @Json(name = "organization") val organization: GraphQLOrgNode? = null,
  @Json(name = "node") val node: GraphQLProjectNode? = null,
  @Json(name = "addDiscussionComment") val addDiscussionComment: AddDiscussionCommentPayload? = null,
  @Json(name = "createDiscussion") val createDiscussion: CreateDiscussionPayload? = null,
  @Json(name = "updateProjectV2ItemFieldValue") val updateProjectV2ItemFieldValue: UpdateProjectFieldPayload? = null,
  @Json(name = "markPullRequestReadyForReview") val markPullRequestReadyForReview: MarkPullRequestReadyPayload? = null
)

@JsonClass(generateAdapter = true)
data class GraphQLResponse(
  @Json(name = "data") val data: GraphQLData? = null,
  @Json(name = "errors") val errors: List<GraphQLError>? = null
)

// PR Review & Merge models
@JsonClass(generateAdapter = true)
data class CreatePullReviewRequest(
  @Json(name = "body") val body: String,
  @Json(name = "event") val event: String // "APPROVE", "REQUEST_CHANGES", "COMMENT"
)

@JsonClass(generateAdapter = true)
data class MergePullRequest(
  @Json(name = "commit_title") val commitTitle: String? = null,
  @Json(name = "merge_method") val mergeMethod: String = "merge" // "merge", "squash", "rebase"
)

@JsonClass(generateAdapter = true)
data class MergePullResult(
  @Json(name = "sha") val sha: String? = null,
  @Json(name = "merged") val merged: Boolean = false,
  @Json(name = "message") val message: String? = null
)

// Gists models
@JsonClass(generateAdapter = true)
data class GitHubGistFile(
  @Json(name = "filename") val filename: String? = null,
  @Json(name = "language") val language: String? = null,
  @Json(name = "content") val content: String? = null,
  @Json(name = "raw_url") val rawUrl: String? = null,
  @Json(name = "size") val size: Int = 0
)

@JsonClass(generateAdapter = true)
data class GitHubGist(
  @Json(name = "id") val id: String,
  @Json(name = "description") val description: String? = null,
  @Json(name = "html_url") val htmlUrl: String,
  @Json(name = "public") val isPublic: Boolean = true,
  @Json(name = "created_at") val createdAt: String? = null,
  @Json(name = "updated_at") val updatedAt: String? = null,
  @Json(name = "files") val files: Map<String, GitHubGistFile> = emptyMap(),
  @Json(name = "owner") val owner: GitHubUser? = null
)

@JsonClass(generateAdapter = true)
data class CreateGistFileRequest(
  @Json(name = "content") val content: String
)

@JsonClass(generateAdapter = true)
data class CreateGistRequest(
  @Json(name = "description") val description: String,
  @Json(name = "public") val isPublic: Boolean = false,
  @Json(name = "files") val files: Map<String, CreateGistFileRequest>
)

// File Edit / Commit models
@JsonClass(generateAdapter = true)
data class UpdateFileRequest(
  @Json(name = "message") val message: String,
  @Json(name = "content") val content: String, // Base64
  @Json(name = "sha") val sha: String? = null,
  @Json(name = "branch") val branch: String? = null
)

@JsonClass(generateAdapter = true)
data class UpdateFileContentRef(
  @Json(name = "sha") val sha: String? = null,
  @Json(name = "path") val path: String? = null
)

@JsonClass(generateAdapter = true)
data class UpdateFileResponse(
  @Json(name = "content") val content: UpdateFileContentRef? = null
)

// Create Repo, Watch Subscription
@JsonClass(generateAdapter = true)
data class CreateRepoRequest(
  @Json(name = "name") val name: String,
  @Json(name = "description") val description: String? = null,
  @Json(name = "private") val isPrivate: Boolean = false,
  @Json(name = "auto_init") val autoInit: Boolean = true
)

@JsonClass(generateAdapter = true)
data class SubscriptionResponse(
  @Json(name = "subscribed") val subscribed: Boolean = false,
  @Json(name = "ignored") val ignored: Boolean = false
)

@JsonClass(generateAdapter = true)
data class UpdateSubscriptionRequest(
  @Json(name = "subscribed") val subscribed: Boolean,
  @Json(name = "ignored") val ignored: Boolean = false
)

// Create Pull Request & Set Labels
@JsonClass(generateAdapter = true)
data class CreatePullRequestBody(
  @Json(name = "title") val title: String,
  @Json(name = "body") val body: String? = null,
  @Json(name = "head") val head: String,
  @Json(name = "base") val base: String,
  @Json(name = "draft") val draft: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SetLabelsRequest(
  @Json(name = "labels") val labels: List<String>
)

// Milestones & Release Assets
@JsonClass(generateAdapter = true)
data class GitHubMilestone(
  @Json(name = "number") val number: Int,
  @Json(name = "title") val title: String,
  @Json(name = "state") val state: String = "open",
  @Json(name = "due_on") val dueOn: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubReleaseAsset(
  @Json(name = "id") val id: Long,
  @Json(name = "name") val name: String,
  @Json(name = "size") val size: Long = 0L,
  @Json(name = "download_count") val downloadCount: Int = 0,
  @Json(name = "browser_download_url") val browserDownloadUrl: String
)

// Commit Detail & Branch Compare
@JsonClass(generateAdapter = true)
data class GitHubCommitStats(
  @Json(name = "total") val total: Int = 0,
  @Json(name = "additions") val additions: Int = 0,
  @Json(name = "deletions") val deletions: Int = 0
)

@JsonClass(generateAdapter = true)
data class GitHubCommitFull(
  @Json(name = "sha") val sha: String,
  @Json(name = "html_url") val htmlUrl: String,
  @Json(name = "commit") val commit: GitHubCommitDetail,
  @Json(name = "author") val author: GitHubUser? = null,
  @Json(name = "stats") val stats: GitHubCommitStats? = null,
  @Json(name = "files") val files: List<GitHubPullRequestFile> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubCompareResponse(
  @Json(name = "status") val status: String = "",
  @Json(name = "ahead_by") val aheadBy: Int = 0,
  @Json(name = "behind_by") val behindBy: Int = 0,
  @Json(name = "total_commits") val totalCommits: Int = 0,
  @Json(name = "html_url") val htmlUrl: String? = null,
  @Json(name = "commits") val commits: List<GitHubCommitItem> = emptyList(),
  @Json(name = "files") val files: List<GitHubPullRequestFile> = emptyList()
)

// Branch creation & file deletion
@JsonClass(generateAdapter = true)
data class CreateRefRequest(
  @Json(name = "ref") val ref: String, // e.g. "refs/heads/feature-x"
  @Json(name = "sha") val sha: String
)

@JsonClass(generateAdapter = true)
data class DeleteFileRequest(
  @Json(name = "message") val message: String,
  @Json(name = "sha") val sha: String,
  @Json(name = "branch") val branch: String? = null
)

// Assignees, Milestones, Reviewers & Reactions
@JsonClass(generateAdapter = true)
data class UpdateIssueMetaRequest(
  @Json(name = "assignees") val assignees: List<String>? = null,
  @Json(name = "milestone") val milestone: Int? = null
)

@JsonClass(generateAdapter = true)
data class RequestReviewersRequest(
  @Json(name = "reviewers") val reviewers: List<String>
)

@JsonClass(generateAdapter = true)
data class GitHubReaction(
  @Json(name = "id") val id: Long,
  @Json(name = "content") val content: String, // +1, -1, laugh, hooray, confused, heart, rocket, eyes
  @Json(name = "user") val user: GitHubUser? = null
)

@JsonClass(generateAdapter = true)
data class CreateReactionRequest(
  @Json(name = "content") val content: String
)

// Inline PR Diff Review Comments
@JsonClass(generateAdapter = true)
data class GitHubPullReviewComment(
  @Json(name = "id") val id: Long,
  @Json(name = "body") val body: String,
  @Json(name = "path") val path: String,
  @Json(name = "line") val line: Int? = null,
  @Json(name = "original_line") val originalLine: Int? = null,
  @Json(name = "side") val side: String? = null,
  @Json(name = "commit_id") val commitId: String? = null,
  @Json(name = "in_reply_to_id") val inReplyToId: Long? = null,
  @Json(name = "created_at") val createdAt: String? = null,
  @Json(name = "user") val user: GitHubUser? = null
)

@JsonClass(generateAdapter = true)
data class CreatePullReviewCommentRequest(
  @Json(name = "body") val body: String,
  @Json(name = "commit_id") val commitId: String,
  @Json(name = "path") val path: String,
  @Json(name = "line") val line: Int,
  @Json(name = "side") val side: String = "RIGHT"
)

@JsonClass(generateAdapter = true)
data class ReplyPullReviewCommentRequest(
  @Json(name = "body") val body: String,
  @Json(name = "in_reply_to") val inReplyTo: Long
)

// Workflow Dispatch
@JsonClass(generateAdapter = true)
data class GitHubWorkflow(
  @Json(name = "id") val id: Long,
  @Json(name = "name") val name: String,
  @Json(name = "path") val path: String,
  @Json(name = "state") val state: String = "active"
)

@JsonClass(generateAdapter = true)
data class GitHubWorkflowsResponse(
  @Json(name = "workflows") val workflows: List<GitHubWorkflow> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DispatchWorkflowRequest(
  @Json(name = "ref") val ref: String
)

// Create Release
@JsonClass(generateAdapter = true)
data class CreateReleaseRequest(
  @Json(name = "tag_name") val tagName: String,
  @Json(name = "name") val name: String? = null,
  @Json(name = "body") val body: String? = null,
  @Json(name = "draft") val draft: Boolean = false,
  @Json(name = "prerelease") val prerelease: Boolean = false
)

// Update Gist
@JsonClass(generateAdapter = true)
data class UpdateGistRequest(
  @Json(name = "description") val description: String,
  @Json(name = "files") val files: Map<String, CreateGistFileRequest>
)

// Update Repo Settings & Topics
@JsonClass(generateAdapter = true)
data class UpdateRepoRequest(
  @Json(name = "description") val description: String? = null,
  @Json(name = "homepage") val homepage: String? = null,
  @Json(name = "private") val isPrivate: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class ReplaceTopicsRequest(
  @Json(name = "names") val names: List<String>
)

// Edit Issue / PR title & body
@JsonClass(generateAdapter = true)
data class UpdateIssueContentRequest(
  @Json(name = "title") val title: String,
  @Json(name = "body") val body: String
)

// Repo Labels Management
@JsonClass(generateAdapter = true)
data class CreateLabelRequest(
  @Json(name = "name") val name: String,
  @Json(name = "color") val color: String,
  @Json(name = "description") val description: String? = null
)

// Repo Milestones Management
@JsonClass(generateAdapter = true)
data class CreateMilestoneRequest(
  @Json(name = "title") val title: String,
  @Json(name = "description") val description: String? = null,
  @Json(name = "state") val state: String = "open"
)

@JsonClass(generateAdapter = true)
data class UpdateMilestoneRequest(
  @Json(name = "state") val state: String? = null,
  @Json(name = "title") val title: String? = null,
  @Json(name = "description") val description: String? = null
)

// Repo Collaborators
@JsonClass(generateAdapter = true)
data class AddCollaboratorRequest(
  @Json(name = "permission") val permission: String = "push"
)

// Repo Insights: Contributors, Commit Activity, Dependabot Alerts
@JsonClass(generateAdapter = true)
data class GitHubContributor(
  @Json(name = "id") val id: Long = 0,
  @Json(name = "login") val login: String,
  @Json(name = "avatar_url") val avatarUrl: String? = null,
  @Json(name = "contributions") val contributions: Int = 0
)

@JsonClass(generateAdapter = true)
data class GitHubCommitActivity(
  @Json(name = "week") val week: Long = 0,
  @Json(name = "total") val total: Int = 0
)

@JsonClass(generateAdapter = true)
data class DependabotAdvisory(
  @Json(name = "summary") val summary: String = "",
  @Json(name = "severity") val severity: String = "medium"
)

@JsonClass(generateAdapter = true)
data class DependabotPackage(
  @Json(name = "name") val name: String = "",
  @Json(name = "ecosystem") val ecosystem: String = ""
)

@JsonClass(generateAdapter = true)
data class DependabotDependency(
  @Json(name = "package") val pkg: DependabotPackage? = null
)

@JsonClass(generateAdapter = true)
data class GitHubDependabotAlert(
  @Json(name = "number") val number: Int,
  @Json(name = "state") val state: String = "open",
  @Json(name = "html_url") val htmlUrl: String? = null,
  @Json(name = "security_advisory") val securityAdvisory: DependabotAdvisory? = null,
  @Json(name = "dependency") val dependency: DependabotDependency? = null
)

// Edit / Delete Release
@JsonClass(generateAdapter = true)
data class UpdateReleaseRequest(
  @Json(name = "name") val name: String? = null,
  @Json(name = "body") val body: String? = null,
  @Json(name = "draft") val draft: Boolean? = null,
  @Json(name = "prerelease") val prerelease: Boolean? = null
)

// Edit authenticated user profile
@JsonClass(generateAdapter = true)
data class UpdateProfileRequest(
  @Json(name = "name") val name: String? = null,
  @Json(name = "bio") val bio: String? = null,
  @Json(name = "company") val company: String? = null,
  @Json(name = "location") val location: String? = null,
  @Json(name = "blog") val blog: String? = null
)

// Account Settings: Emails, SSH Keys, GPG Keys
@JsonClass(generateAdapter = true)
data class GitHubEmail(
  @Json(name = "email") val email: String,
  @Json(name = "primary") val primary: Boolean = false,
  @Json(name = "verified") val verified: Boolean = false,
  @Json(name = "visibility") val visibility: String? = null
)

@JsonClass(generateAdapter = true)
data class EmailsPayloadRequest(
  @Json(name = "emails") val emails: List<String>
)

@JsonClass(generateAdapter = true)
data class UpdateEmailVisibilityRequest(
  @Json(name = "visibility") val visibility: String // "public" or "private"
)

@JsonClass(generateAdapter = true)
data class GitHubSshKey(
  @Json(name = "id") val id: Long,
  @Json(name = "key") val key: String,
  @Json(name = "title") val title: String? = null,
  @Json(name = "created_at") val createdAt: String? = null
)

@JsonClass(generateAdapter = true)
data class CreateSshKeyRequest(
  @Json(name = "title") val title: String,
  @Json(name = "key") val key: String
)

@JsonClass(generateAdapter = true)
data class GitHubGpgEmail(
  @Json(name = "email") val email: String,
  @Json(name = "verified") val verified: Boolean = false
)

@JsonClass(generateAdapter = true)
data class GitHubGpgKey(
  @Json(name = "id") val id: Long,
  @Json(name = "key_id") val keyId: String,
  @Json(name = "emails") val emails: List<GitHubGpgEmail> = emptyList(),
  @Json(name = "created_at") val createdAt: String? = null
)

// Actions Artifacts
@JsonClass(generateAdapter = true)
data class GitHubActionArtifact(
  @Json(name = "id") val id: Long,
  @Json(name = "name") val name: String,
  @Json(name = "size_in_bytes") val sizeInBytes: Long = 0,
  @Json(name = "archive_download_url") val archiveDownloadUrl: String = "",
  @Json(name = "expired") val expired: Boolean = false,
  @Json(name = "created_at") val createdAt: String? = null,
  @Json(name = "expires_at") val expiresAt: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubArtifactsResponse(
  @Json(name = "total_count") val totalCount: Int = 0,
  @Json(name = "artifacts") val artifacts: List<GitHubActionArtifact> = emptyList()
)

// GraphQL Git Blame
@JsonClass(generateAdapter = true)
data class GraphQLBlameAuthor(
  @Json(name = "name") val name: String? = null,
  @Json(name = "user") val user: GraphQLAuthorRef? = null
)

@JsonClass(generateAdapter = true)
data class GraphQLBlameCommit(
  @Json(name = "abbreviatedOid") val abbreviatedOid: String = "",
  @Json(name = "messageHeadline") val messageHeadline: String = "",
  @Json(name = "committedDate") val committedDate: String? = null,
  @Json(name = "author") val author: GraphQLBlameAuthor? = null
)

@JsonClass(generateAdapter = true)
data class GraphQLBlameRange(
  @Json(name = "startingLine") val startingLine: Int = 1,
  @Json(name = "endingLine") val endingLine: Int = 1,
  @Json(name = "commit") val commit: GraphQLBlameCommit? = null
)

@JsonClass(generateAdapter = true)
data class GraphQLBlame(
  @Json(name = "ranges") val ranges: List<GraphQLBlameRange> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GraphQLCommitTarget(
  @Json(name = "blame") val blame: GraphQLBlame? = null
)

@JsonClass(generateAdapter = true)
data class GraphQLGitRef(
  @Json(name = "target") val target: GraphQLCommitTarget? = null
)

// GraphQL Projects v2 Board & Organization
@JsonClass(generateAdapter = true)
data class GraphQLOrgNode(
  @Json(name = "projectsV2") val projectsV2: GraphQLProjectsConnection? = null
)

@JsonClass(generateAdapter = true)
data class ProjectV2FieldOption(
  @Json(name = "id") val id: String,
  @Json(name = "name") val name: String
)

@JsonClass(generateAdapter = true)
data class ProjectV2FieldNode(
  @Json(name = "id") val id: String? = null,
  @Json(name = "name") val name: String? = null,
  @Json(name = "options") val options: List<ProjectV2FieldOption>? = null
)

@JsonClass(generateAdapter = true)
data class ProjectV2FieldsConnection(
  @Json(name = "nodes") val nodes: List<ProjectV2FieldNode?> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ProjectV2StatusValue(
  @Json(name = "name") val name: String? = null,
  @Json(name = "optionId") val optionId: String? = null
)

@JsonClass(generateAdapter = true)
data class ProjectV2ItemContent(
  @Json(name = "number") val number: Int? = null,
  @Json(name = "title") val title: String? = null,
  @Json(name = "state") val state: String? = null,
  @Json(name = "url") val url: String? = null,
  @Json(name = "repository") val repository: GraphQLRepoRef? = null
)

@JsonClass(generateAdapter = true)
data class ProjectV2ItemNode(
  @Json(name = "id") val id: String,
  @Json(name = "type") val type: String = "",
  @Json(name = "content") val content: ProjectV2ItemContent? = null,
  @Json(name = "fieldValueByName") val statusValue: ProjectV2StatusValue? = null
)

@JsonClass(generateAdapter = true)
data class ProjectV2ItemsConnection(
  @Json(name = "nodes") val nodes: List<ProjectV2ItemNode?> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GraphQLProjectNode(
  @Json(name = "id") val id: String? = null,
  @Json(name = "title") val title: String? = null,
  @Json(name = "fields") val fields: ProjectV2FieldsConnection? = null,
  @Json(name = "items") val items: ProjectV2ItemsConnection? = null
)

@JsonClass(generateAdapter = true)
data class UpdateProjectFieldPayload(
  @Json(name = "projectV2Item") val projectV2Item: ProjectV2ItemRef? = null
)

@JsonClass(generateAdapter = true)
data class ProjectV2ItemRef(
  @Json(name = "id") val id: String? = null
)

// Repo Tags, PR Advanced Workflow & Expanded Security Alerts
@JsonClass(generateAdapter = true)
data class GitHubTag(
  @Json(name = "name") val name: String,
  @Json(name = "commit") val commit: GitHubBranchCommitRef? = null,
  @Json(name = "zipball_url") val zipballUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class MarkPullRequestReadyRef(
  @Json(name = "id") val id: String? = null,
  @Json(name = "isDraft") val isDraft: Boolean = false
)

@JsonClass(generateAdapter = true)
data class MarkPullRequestReadyPayload(
  @Json(name = "pullRequest") val pullRequest: MarkPullRequestReadyRef? = null
)

@JsonClass(generateAdapter = true)
data class UpdatePullBranchRequest(
  @Json(name = "expected_head_sha") val expectedHeadSha: String? = null
)

@JsonClass(generateAdapter = true)
data class UpdatePullBranchResponse(
  @Json(name = "message") val message: String? = null,
  @Json(name = "url") val url: String? = null
)

@JsonClass(generateAdapter = true)
data class CodeScanningRule(
  @Json(name = "id") val id: String? = null,
  @Json(name = "name") val name: String? = null,
  @Json(name = "severity") val severity: String? = null,
  @Json(name = "security_severity_level") val securitySeverityLevel: String? = null,
  @Json(name = "description") val description: String? = null
)

@JsonClass(generateAdapter = true)
data class CodeScanningTool(
  @Json(name = "name") val name: String? = null
)

@JsonClass(generateAdapter = true)
data class CodeScanningAlert(
  @Json(name = "number") val number: Int,
  @Json(name = "state") val state: String = "open",
  @Json(name = "html_url") val htmlUrl: String? = null,
  @Json(name = "rule") val rule: CodeScanningRule? = null,
  @Json(name = "tool") val tool: CodeScanningTool? = null
)

@JsonClass(generateAdapter = true)
data class SecretScanningAlert(
  @Json(name = "number") val number: Int,
  @Json(name = "state") val state: String = "open",
  @Json(name = "secret_type_display_name") val secretTypeDisplayName: String? = null,
  @Json(name = "secret_type") val secretType: String? = null,
  @Json(name = "html_url") val htmlUrl: String? = null
)

// GitHub OAuth Device Flow models
@JsonClass(generateAdapter = true)
data class DeviceCodeResponse(
  @Json(name = "device_code") val deviceCode: String,
  @Json(name = "user_code") val userCode: String,
  @Json(name = "verification_uri") val verificationUri: String,
  @Json(name = "expires_in") val expiresIn: Int = 900,
  @Json(name = "interval") val interval: Int = 5
)

@JsonClass(generateAdapter = true)
data class OAuthTokenResponse(
  @Json(name = "access_token") val accessToken: String? = null,
  @Json(name = "token_type") val tokenType: String? = null,
  @Json(name = "scope") val scope: String? = null,
  @Json(name = "error") val error: String? = null,
  @Json(name = "error_description") val errorDescription: String? = null
)


