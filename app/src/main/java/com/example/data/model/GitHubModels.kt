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
  @Json(name = "pull_request") val pullRequest: GitHubPullRequestRef? = null
) {
  val isPullRequest: Boolean get() = pullRequest != null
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
