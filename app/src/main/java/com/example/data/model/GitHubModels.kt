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
  @Json(name = "created_at") val createdAt: String? = null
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
  @Json(name = "pull_request") val pullRequest: GitHubPullRequestRef? = null,
  @Json(name = "repository_url") val repositoryUrl: String? = null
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
data class GitHubBranch(
  @Json(name = "name") val name: String,
  @Json(name = "protected") val isProtected: Boolean = false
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
  @Json(name = "author") val author: GitHubUser? = null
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
  @Json(name = "query") val query: String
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
data class GraphQLData(
  @Json(name = "viewer") val viewer: GraphQLViewer? = null,
  @Json(name = "search") val search: GraphQLDiscussionSearch? = null
)

@JsonClass(generateAdapter = true)
data class GraphQLResponse(
  @Json(name = "data") val data: GraphQLData? = null,
  @Json(name = "errors") val errors: List<GraphQLError>? = null
)
