package com.example.data.remote

import com.example.data.model.AddCollaboratorRequest
import com.example.data.model.CodeScanningAlert
import com.example.data.model.CreateCommentRequest
import com.example.data.model.CreateGistRequest
import com.example.data.model.CreateIssueRequest
import com.example.data.model.CreateLabelRequest
import com.example.data.model.CreateMilestoneRequest
import com.example.data.model.CreatePullRequestBody
import com.example.data.model.CreatePullReviewCommentRequest
import com.example.data.model.CreatePullReviewRequest
import com.example.data.model.CreateReactionRequest
import com.example.data.model.CreateRefRequest
import com.example.data.model.CreateReleaseRequest
import com.example.data.model.CreateRepoRequest
import com.example.data.model.CreateSshKeyRequest
import com.example.data.model.DeleteFileRequest
import com.example.data.model.DispatchWorkflowRequest
import com.example.data.model.EmailsPayloadRequest
import com.example.data.model.GitHubArtifactsResponse
import com.example.data.model.GitHubBranch
import com.example.data.model.GitHubCheckRunsResponse
import com.example.data.model.GitHubCodeSearchResponse
import com.example.data.model.GitHubCommitActivity
import com.example.data.model.GitHubCommitFull
import com.example.data.model.GitHubCommitItem
import com.example.data.model.GitHubCompareResponse
import com.example.data.model.GitHubContentItem
import com.example.data.model.GitHubContributor
import com.example.data.model.GitHubDependabotAlert
import com.example.data.model.GitHubEmail
import com.example.data.model.GitHubEvent
import com.example.data.model.GitHubGist
import com.example.data.model.GitHubGpgKey
import com.example.data.model.GitHubIssue
import com.example.data.model.GitHubIssueComment
import com.example.data.model.GitHubIssueSearchResponse
import com.example.data.model.GitHubLabel
import com.example.data.model.GitHubMilestone
import com.example.data.model.GitHubNotification
import com.example.data.model.GitHubOrg
import com.example.data.model.GitHubPullRequestDetail
import com.example.data.model.GitHubPullRequestFile
import com.example.data.model.GitHubPullReviewComment
import com.example.data.model.GitHubReaction
import com.example.data.model.GitHubRelease
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubSshKey
import com.example.data.model.GitHubTag
import com.example.data.model.GitHubUser
import com.example.data.model.GitHubWorkflowJobsResponse
import com.example.data.model.GitHubWorkflowRunsResponse
import com.example.data.model.GitHubWorkflowsResponse
import com.example.data.model.GraphQLRequest
import com.example.data.model.GraphQLResponse
import com.example.data.model.MergePullRequest
import com.example.data.model.MergePullResult
import com.example.data.model.RateLimitResponse
import com.example.data.model.ReadmeResponse
import com.example.data.model.ReplaceTopicsRequest
import com.example.data.model.RepoSearchResponse
import com.example.data.model.ReplyPullReviewCommentRequest
import com.example.data.model.RequestReviewersRequest
import com.example.data.model.SecretScanningAlert
import com.example.data.model.SetLabelsRequest
import com.example.data.model.SubscriptionResponse
import com.example.data.model.UpdateEmailVisibilityRequest
import com.example.data.model.UpdateFileRequest
import com.example.data.model.UpdateFileResponse
import com.example.data.model.UpdateGistRequest
import com.example.data.model.UpdateIssueContentRequest
import com.example.data.model.UpdateIssueMetaRequest
import com.example.data.model.UpdateIssueRequest
import com.example.data.model.UpdateMilestoneRequest
import com.example.data.model.UpdateProfileRequest
import com.example.data.model.UpdatePullBranchRequest
import com.example.data.model.UpdatePullBranchResponse
import com.example.data.model.UpdateReleaseRequest
import com.example.data.model.UpdateRepoRequest
import com.example.data.model.UpdateSubscriptionRequest
import com.example.data.model.UserSearchResponse
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Streaming
import retrofit2.http.Query
import retrofit2.http.Url

interface GitHubApiService {

  @GET("search/repositories")
  suspend fun searchRepositories(
    @Query("q") query: String,
    @Query("sort") sort: String = "stars",
    @Query("order") order: String = "desc",
    @Query("per_page") perPage: Int = 20,
    @Query("page") page: Int = 1
  ): RepoSearchResponse

  @GET("search/users")
  suspend fun searchUsers(
    @Query("q") query: String,
    @Query("per_page") perPage: Int = 20,
    @Query("page") page: Int = 1
  ): UserSearchResponse

  @GET("repos/{owner}/{repo}")
  suspend fun getRepository(
    @Path("owner") owner: String,
    @Path("repo") repo: String
  ): GitHubRepo

  @GET("user")
  suspend fun getAuthenticatedUser(): GitHubUser

  @GET("user/repos")
  suspend fun getMyRepos(
    @Query("sort") sort: String = "pushed",
    @Query("per_page") perPage: Int = 20,
    @Query("affiliation") affiliation: String = "owner,collaborator,organization_member"
  ): List<GitHubRepo>

  @GET("rate_limit")
  suspend fun getRateLimit(): RateLimitResponse

  @GET("users/{username}")
  suspend fun getUser(
    @Path("username") username: String
  ): GitHubUser

  @GET("users/{username}/repos")
  suspend fun getUserRepos(
    @Path("username") username: String,
    @Query("sort") sort: String = "updated",
    @Query("per_page") perPage: Int = 30
  ): List<GitHubRepo>

  @GET("users/{username}/received_events")
  suspend fun getReceivedEvents(
    @Path("username") username: String,
    @Query("per_page") perPage: Int = 30
  ): List<GitHubEvent>

  @GET("repos/{owner}/{repo}/readme")
  suspend fun getReadme(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("ref") ref: String? = null
  ): ReadmeResponse

  @GET("repos/{owner}/{repo}/contents/{path}")
  suspend fun getContents(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("path", encoded = true) path: String,
    @Query("ref") ref: String? = null
  ): List<GitHubContentItem>

  @GET("repos/{owner}/{repo}/contents")
  suspend fun getRootContents(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("ref") ref: String? = null
  ): List<GitHubContentItem>

  @GET("repos/{owner}/{repo}/contents/{path}")
  suspend fun getFileContent(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("path", encoded = true) path: String,
    @Query("ref") ref: String? = null
  ): ReadmeResponse

  @GET("repos/{owner}/{repo}/branches")
  suspend fun getBranches(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("per_page") perPage: Int = 50
  ): List<GitHubBranch>

  @GET("repos/{owner}/{repo}/commits")
  suspend fun getCommits(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("sha") sha: String? = null,
    @Query("path") path: String? = null,
    @Query("per_page") perPage: Int = 30
  ): List<GitHubCommitItem>

  @GET("repos/{owner}/{repo}/releases")
  suspend fun getReleases(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("per_page") perPage: Int = 20
  ): List<GitHubRelease>

  @GET("repos/{owner}/{repo}/issues")
  suspend fun getIssues(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("state") state: String = "open",
    @Query("per_page") perPage: Int = 30
  ): List<GitHubIssue>

  @POST("repos/{owner}/{repo}/issues")
  suspend fun createIssue(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: CreateIssueRequest
  ): GitHubIssue

  @GET("repos/{owner}/{repo}/issues/{issue_number}/comments")
  suspend fun getIssueComments(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("issue_number") issueNumber: Int,
    @Query("per_page") perPage: Int = 50
  ): List<GitHubIssueComment>

  @POST("repos/{owner}/{repo}/issues/{issue_number}/comments")
  suspend fun createIssueComment(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("issue_number") issueNumber: Int,
    @Body request: CreateCommentRequest
  ): GitHubIssueComment

  // Star / Unstar real GitHub repository
  @GET("user/starred/{owner}/{repo}")
  suspend fun isRepoStarred(
    @Path("owner") owner: String,
    @Path("repo") repo: String
  ): Response<Unit>

  @PUT("user/starred/{owner}/{repo}")
  suspend fun starRepo(
    @Path("owner") owner: String,
    @Path("repo") repo: String
  ): Response<Unit>

  @DELETE("user/starred/{owner}/{repo}")
  suspend fun unstarRepo(
    @Path("owner") owner: String,
    @Path("repo") repo: String
  ): Response<Unit>

  // Notifications Inbox
  @GET("notifications")
  suspend fun getNotifications(
    @Query("all") all: Boolean = false,
    @Query("per_page") perPage: Int = 40
  ): List<GitHubNotification>

  @PATCH("notifications/threads/{thread_id}")
  suspend fun markThreadRead(
    @Path("thread_id") threadId: String
  ): Response<Unit>

  @PUT("notifications")
  suspend fun markAllNotificationsRead(): Response<Unit>

  // Issue State Update & Labels
  @PATCH("repos/{owner}/{repo}/issues/{issue_number}")
  suspend fun updateIssueState(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("issue_number") issueNumber: Int,
    @Body request: UpdateIssueRequest
  ): GitHubIssue

  @GET("repos/{owner}/{repo}/labels")
  suspend fun getRepoLabels(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("per_page") perPage: Int = 30
  ): List<GitHubLabel>

  // Pull Requests: Details, Diffs & CI Checks
  @GET("repos/{owner}/{repo}/pulls/{pull_number}")
  suspend fun getPullRequestDetail(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("pull_number") pullNumber: Int
  ): GitHubPullRequestDetail

  @GET("repos/{owner}/{repo}/pulls/{pull_number}/files")
  suspend fun getPullRequestFiles(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("pull_number") pullNumber: Int,
    @Query("per_page") perPage: Int = 50
  ): List<GitHubPullRequestFile>

  @GET("repos/{owner}/{repo}/pulls/{pull_number}/commits")
  suspend fun getPullRequestCommits(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("pull_number") pullNumber: Int,
    @Query("per_page") perPage: Int = 50
  ): List<GitHubCommitItem>

  @GET("repos/{owner}/{repo}/commits/{ref}/check-runs")
  suspend fun getCheckRuns(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("ref") ref: String,
    @Query("per_page") perPage: Int = 30
  ): GitHubCheckRunsResponse

  // GitHub Actions Workflows
  @GET("repos/{owner}/{repo}/actions/runs")
  suspend fun getWorkflowRuns(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("per_page") perPage: Int = 30
  ): GitHubWorkflowRunsResponse

  @GET("repos/{owner}/{repo}/actions/runs/{run_id}/jobs")
  suspend fun getWorkflowRunJobs(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("run_id") runId: Long,
    @Query("per_page") perPage: Int = 30
  ): GitHubWorkflowJobsResponse

  @POST("repos/{owner}/{repo}/actions/runs/{run_id}/rerun-failed-jobs")
  suspend fun rerunFailedJobs(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("run_id") runId: Long
  ): Response<Unit>

  // Code Search inside repository or globally
  @GET("search/code")
  suspend fun searchCode(
    @Query("q") query: String,
    @Query("per_page") perPage: Int = 25,
    @Query("page") page: Int = 1
  ): GitHubCodeSearchResponse

  // Home / My Work & Explore Issues/PRs endpoints
  @GET("search/issues")
  suspend fun searchIssues(
    @Query("q") query: String,
    @Query("sort") sort: String = "updated",
    @Query("order") order: String = "desc",
    @Query("per_page") perPage: Int = 30,
    @Query("page") page: Int = 1
  ): GitHubIssueSearchResponse

  @GET("user/starred")
  suspend fun getStarredRepos(
    @Query("sort") sort: String = "created",
    @Query("per_page") perPage: Int = 30
  ): List<GitHubRepo>

  @GET("user/orgs")
  suspend fun getMyOrgs(
    @Query("per_page") perPage: Int = 20
  ): List<GitHubOrg>

  @POST("graphql")
  suspend fun executeGraphQL(
    @Body request: GraphQLRequest
  ): GraphQLResponse

  // Pull Request Review & Merge
  @POST("repos/{owner}/{repo}/pulls/{pull_number}/reviews")
  suspend fun createPullReview(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("pull_number") pullNumber: Int,
    @Body request: CreatePullReviewRequest
  ): Response<Unit>

  @PUT("repos/{owner}/{repo}/pulls/{pull_number}/merge")
  suspend fun mergePullRequest(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("pull_number") pullNumber: Int,
    @Body request: MergePullRequest
  ): MergePullResult

  // Social Graph (Follow / Followers / Following)
  @GET("users/{username}/followers")
  suspend fun getUserFollowers(
    @Path("username") username: String,
    @Query("per_page") perPage: Int = 30
  ): List<GitHubUser>

  @GET("users/{username}/following")
  suspend fun getUserFollowing(
    @Path("username") username: String,
    @Query("per_page") perPage: Int = 30
  ): List<GitHubUser>

  @GET("user/following/{username}")
  suspend fun isFollowingUser(
    @Path("username") username: String
  ): Response<Unit>

  @PUT("user/following/{username}")
  suspend fun followUser(
    @Path("username") username: String
  ): Response<Unit>

  @DELETE("user/following/{username}")
  suspend fun unfollowUser(
    @Path("username") username: String
  ): Response<Unit>

  // Gists
  @GET("gists")
  suspend fun getMyGists(
    @Query("per_page") perPage: Int = 30
  ): List<GitHubGist>

  @GET("gists/public")
  suspend fun getPublicGists(
    @Query("per_page") perPage: Int = 30
  ): List<GitHubGist>

  @GET("gists/{gist_id}")
  suspend fun getGist(
    @Path("gist_id") gistId: String
  ): GitHubGist

  @POST("gists")
  suspend fun createGist(
    @Body request: CreateGistRequest
  ): GitHubGist

  // Edit File & Commit
  @PUT("repos/{owner}/{repo}/contents/{path}")
  suspend fun updateFileContent(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("path", encoded = true) path: String,
    @Body request: UpdateFileRequest
  ): UpdateFileResponse

  // Create Repo, Fork, Watch
  @POST("user/repos")
  suspend fun createRepo(
    @Body request: CreateRepoRequest
  ): GitHubRepo

  @POST("repos/{owner}/{repo}/forks")
  suspend fun forkRepo(
    @Path("owner") owner: String,
    @Path("repo") repo: String
  ): GitHubRepo

  @GET("repos/{owner}/{repo}/subscription")
  suspend fun getRepoSubscription(
    @Path("owner") owner: String,
    @Path("repo") repo: String
  ): SubscriptionResponse

  @PUT("repos/{owner}/{repo}/subscription")
  suspend fun updateRepoSubscription(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: UpdateSubscriptionRequest
  ): SubscriptionResponse

  @DELETE("repos/{owner}/{repo}/subscription")
  suspend fun deleteRepoSubscription(
    @Path("owner") owner: String,
    @Path("repo") repo: String
  ): Response<Unit>

  // Create Pull Request & Set Issue/PR Labels
  @POST("repos/{owner}/{repo}/pulls")
  suspend fun createPullRequest(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: CreatePullRequestBody
  ): GitHubPullRequestDetail

  @PUT("repos/{owner}/{repo}/issues/{issue_number}/labels")
  suspend fun setIssueLabels(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("issue_number") issueNumber: Int,
    @Body request: SetLabelsRequest
  ): List<GitHubLabel>

  // Commit Detail & Branch Compare
  @GET("repos/{owner}/{repo}/commits/{ref}")
  suspend fun getCommitDetail(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("ref") ref: String
  ): GitHubCommitFull

  @GET("repos/{owner}/{repo}/compare/{baseHead}")
  suspend fun compareBranches(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("baseHead", encoded = true) baseHead: String
  ): GitHubCompareResponse

  // Create Branch & Delete File
  @POST("repos/{owner}/{repo}/git/refs")
  suspend fun createGitRef(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: CreateRefRequest
  ): Response<Unit>

  @HTTP(method = "DELETE", path = "repos/{owner}/{repo}/contents/{path}", hasBody = true)
  suspend fun deleteFileContent(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("path", encoded = true) path: String,
    @Body request: DeleteFileRequest
  ): Response<Unit>

  // Assignees, Milestones, Reviewers & Reactions
  @GET("repos/{owner}/{repo}/assignees")
  suspend fun getRepoAssignees(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("per_page") perPage: Int = 40
  ): List<GitHubUser>

  @GET("repos/{owner}/{repo}/milestones")
  suspend fun getRepoMilestones(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("state") state: String = "open",
    @Query("per_page") perPage: Int = 30
  ): List<GitHubMilestone>

  @PATCH("repos/{owner}/{repo}/issues/{issue_number}")
  suspend fun updateIssueMeta(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("issue_number") issueNumber: Int,
    @Body request: UpdateIssueMetaRequest
  ): GitHubIssue

  @POST("repos/{owner}/{repo}/pulls/{pull_number}/requested_reviewers")
  suspend fun requestPullReviewers(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("pull_number") pullNumber: Int,
    @Body request: RequestReviewersRequest
  ): Response<Unit>

  @GET("repos/{owner}/{repo}/issues/{issue_number}/reactions")
  suspend fun getIssueReactions(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("issue_number") issueNumber: Int,
    @Query("per_page") perPage: Int = 100
  ): List<GitHubReaction>

  @POST("repos/{owner}/{repo}/issues/{issue_number}/reactions")
  suspend fun addIssueReaction(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("issue_number") issueNumber: Int,
    @Body request: CreateReactionRequest
  ): GitHubReaction

  @POST("repos/{owner}/{repo}/issues/comments/{comment_id}/reactions")
  suspend fun addCommentReaction(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("comment_id") commentId: Long,
    @Body request: CreateReactionRequest
  ): GitHubReaction

  // Inline PR Diff Review Comments
  @GET("repos/{owner}/{repo}/pulls/{pull_number}/comments")
  suspend fun getPullReviewComments(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("pull_number") pullNumber: Int,
    @Query("per_page") perPage: Int = 100
  ): List<GitHubPullReviewComment>

  @POST("repos/{owner}/{repo}/pulls/{pull_number}/comments")
  suspend fun createPullReviewComment(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("pull_number") pullNumber: Int,
    @Body request: CreatePullReviewCommentRequest
  ): GitHubPullReviewComment

  @POST("repos/{owner}/{repo}/pulls/{pull_number}/comments")
  suspend fun replyPullReviewComment(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("pull_number") pullNumber: Int,
    @Body request: ReplyPullReviewCommentRequest
  ): GitHubPullReviewComment

  // Workflow Dispatch
  @GET("repos/{owner}/{repo}/actions/workflows")
  suspend fun getRepoWorkflows(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("per_page") perPage: Int = 30
  ): GitHubWorkflowsResponse

  @POST("repos/{owner}/{repo}/actions/workflows/{workflow_id}/dispatches")
  suspend fun dispatchWorkflow(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("workflow_id") workflowId: Long,
    @Body request: DispatchWorkflowRequest
  ): Response<Unit>

  // Create Release
  @POST("repos/{owner}/{repo}/releases")
  suspend fun createRelease(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: CreateReleaseRequest
  ): GitHubRelease

  // Edit / Delete Gists
  @PATCH("gists/{gist_id}")
  suspend fun updateGist(
    @Path("gist_id") gistId: String,
    @Body request: UpdateGistRequest
  ): GitHubGist

  @DELETE("gists/{gist_id}")
  suspend fun deleteGist(
    @Path("gist_id") gistId: String
  ): Response<Unit>

  // Update Repo Settings & Topics
  @PATCH("repos/{owner}/{repo}")
  suspend fun updateRepo(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: UpdateRepoRequest
  ): GitHubRepo

  @PUT("repos/{owner}/{repo}/topics")
  suspend fun replaceRepoTopics(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: ReplaceTopicsRequest
  ): Response<Unit>

  // Edit Issue/PR content & Edit/Delete comments
  @PATCH("repos/{owner}/{repo}/issues/{issue_number}")
  suspend fun updateIssueContent(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("issue_number") issueNumber: Int,
    @Body request: UpdateIssueContentRequest
  ): GitHubIssue

  @PATCH("repos/{owner}/{repo}/issues/comments/{comment_id}")
  suspend fun updateIssueComment(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("comment_id") commentId: Long,
    @Body request: CreateCommentRequest
  ): GitHubIssueComment

  @DELETE("repos/{owner}/{repo}/issues/comments/{comment_id}")
  suspend fun deleteIssueComment(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("comment_id") commentId: Long
  ): Response<Unit>

  // Actions: cancel run & fetch real job logs
  @POST("repos/{owner}/{repo}/actions/runs/{run_id}/cancel")
  suspend fun cancelWorkflowRun(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("run_id") runId: Long
  ): Response<Unit>

  @Streaming
  @GET("repos/{owner}/{repo}/actions/jobs/{job_id}/logs")
  suspend fun getWorkflowJobLogs(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("job_id") jobId: Long
  ): Response<ResponseBody>

  // Branch deletion
  @DELETE("repos/{owner}/{repo}/git/refs/heads/{ref}")
  suspend fun deleteBranch(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path(value = "ref", encoded = true) ref: String
  ): Response<Unit>

  // Labels & Milestones management
  @POST("repos/{owner}/{repo}/labels")
  suspend fun createLabel(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: CreateLabelRequest
  ): GitHubLabel

  @DELETE("repos/{owner}/{repo}/labels/{name}")
  suspend fun deleteLabel(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("name") name: String
  ): Response<Unit>

  @POST("repos/{owner}/{repo}/milestones")
  suspend fun createMilestone(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: CreateMilestoneRequest
  ): GitHubMilestone

  @PATCH("repos/{owner}/{repo}/milestones/{milestone_number}")
  suspend fun updateMilestone(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("milestone_number") milestoneNumber: Int,
    @Body request: UpdateMilestoneRequest
  ): GitHubMilestone

  // Collaborators
  @GET("repos/{owner}/{repo}/collaborators")
  suspend fun getRepoCollaborators(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("per_page") perPage: Int = 50
  ): List<GitHubUser>

  @PUT("repos/{owner}/{repo}/collaborators/{username}")
  suspend fun addRepoCollaborator(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("username") username: String,
    @Body request: AddCollaboratorRequest = AddCollaboratorRequest()
  ): Response<Unit>

  // Single issue/PR fetch (for deep-opening from notifications)
  @GET("repos/{owner}/{repo}/issues/{issue_number}")
  suspend fun getSingleIssue(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("issue_number") issueNumber: Int
  ): GitHubIssue

  // Mute / unsubscribe notification thread
  @DELETE("notifications/threads/{thread_id}/subscription")
  suspend fun unsubscribeNotificationThread(
    @Path("thread_id") threadId: String
  ): Response<Unit>

  // Repo Insights: Contributors, Commit Activity, Dependabot Alerts
  @GET("repos/{owner}/{repo}/contributors")
  suspend fun getRepoContributors(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("per_page") perPage: Int = 30
  ): List<GitHubContributor>

  @GET("repos/{owner}/{repo}/stats/commit_activity")
  suspend fun getCommitActivity(
    @Path("owner") owner: String,
    @Path("repo") repo: String
  ): Response<List<GitHubCommitActivity>>

  @GET("repos/{owner}/{repo}/dependabot/alerts")
  suspend fun getDependabotAlerts(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("state") state: String = "open",
    @Query("per_page") perPage: Int = 25
  ): List<GitHubDependabotAlert>

  // Edit / Delete Releases
  @PATCH("repos/{owner}/{repo}/releases/{release_id}")
  suspend fun updateRelease(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("release_id") releaseId: Long,
    @Body request: UpdateReleaseRequest
  ): GitHubRelease

  @DELETE("repos/{owner}/{repo}/releases/{release_id}")
  suspend fun deleteRelease(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("release_id") releaseId: Long
  ): Response<Unit>

  // Lock / Unlock Issues & PRs
  @PUT("repos/{owner}/{repo}/issues/{issue_number}/lock")
  suspend fun lockIssue(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("issue_number") issueNumber: Int
  ): Response<Unit>

  @DELETE("repos/{owner}/{repo}/issues/{issue_number}/lock")
  suspend fun unlockIssue(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("issue_number") issueNumber: Int
  ): Response<Unit>

  // Edit Authenticated User Profile & Account Settings
  @GET("user")
  suspend fun getAuthenticatedUserResponse(): Response<GitHubUser>

  @PATCH("user")
  suspend fun updateAuthenticatedUser(
    @Body request: UpdateProfileRequest
  ): GitHubUser

  // Emails
  @GET("user/emails")
  suspend fun getUserEmails(): List<GitHubEmail>

  @POST("user/emails")
  suspend fun addUserEmails(
    @Body request: EmailsPayloadRequest
  ): List<GitHubEmail>

  @HTTP(method = "DELETE", path = "user/emails", hasBody = true)
  suspend fun deleteUserEmails(
    @Body request: EmailsPayloadRequest
  ): Response<Unit>

  @PATCH("user/email/visibility")
  suspend fun updateEmailVisibility(
    @Body request: UpdateEmailVisibilityRequest
  ): List<GitHubEmail>

  // SSH Keys
  @GET("user/keys")
  suspend fun getUserSshKeys(): List<GitHubSshKey>

  @POST("user/keys")
  suspend fun createUserSshKey(
    @Body request: CreateSshKeyRequest
  ): GitHubSshKey

  @DELETE("user/keys/{key_id}")
  suspend fun deleteUserSshKey(
    @Path("key_id") keyId: Long
  ): Response<Unit>

  // GPG Keys
  @GET("user/gpg_keys")
  suspend fun getUserGpgKeys(): List<GitHubGpgKey>

  @DELETE("user/gpg_keys/{gpg_key_id}")
  suspend fun deleteUserGpgKey(
    @Path("gpg_key_id") keyId: Long
  ): Response<Unit>

  // Blocked Users
  @GET("user/blocks")
  suspend fun getBlockedUsers(): List<GitHubUser>

  @PUT("user/blocks/{username}")
  suspend fun blockUser(
    @Path("username") username: String
  ): Response<Unit>

  @DELETE("user/blocks/{username}")
  suspend fun unblockUser(
    @Path("username") username: String
  ): Response<Unit>

  // Workflow Run Artifacts
  @GET("repos/{owner}/{repo}/actions/runs/{run_id}/artifacts")
  suspend fun getWorkflowRunArtifacts(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("run_id") runId: Long,
    @Query("per_page") perPage: Int = 30
  ): GitHubArtifactsResponse

  @Streaming
  @GET("repos/{owner}/{repo}/actions/artifacts/{artifact_id}/zip")
  suspend fun downloadWorkflowArtifactZip(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("artifact_id") artifactId: Long
  ): Response<ResponseBody>

  // Release Assets & Direct URL Streaming
  @Streaming
  @GET
  suspend fun downloadUrl(
    @Url url: String
  ): Response<ResponseBody>

  // Organization Members & Repositories
  @GET("orgs/{org}/public_members")
  suspend fun getOrgPublicMembers(
    @Path("org") org: String,
    @Query("per_page") perPage: Int = 30
  ): List<GitHubUser>

  @GET("orgs/{org}/repos")
  suspend fun getOrgRepos(
    @Path("org") org: String,
    @Query("sort") sort: String = "updated",
    @Query("per_page") perPage: Int = 30
  ): List<GitHubRepo>

  // Stargazers, Forks, Tags & ZIP archive
  @GET("repos/{owner}/{repo}/stargazers")
  suspend fun getRepoStargazers(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("per_page") perPage: Int = 30,
    @Query("page") page: Int = 1
  ): List<GitHubUser>

  @GET("repos/{owner}/{repo}/forks")
  suspend fun getRepoForks(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("sort") sort: String = "newest",
    @Query("per_page") perPage: Int = 30,
    @Query("page") page: Int = 1
  ): List<GitHubRepo>

  @GET("repos/{owner}/{repo}/tags")
  suspend fun getRepoTags(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("per_page") perPage: Int = 50
  ): List<GitHubTag>

  @Streaming
  @GET("repos/{owner}/{repo}/zipball/{ref}")
  suspend fun downloadRepoZipball(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("ref", encoded = true) ref: String
  ): Response<ResponseBody>

  // PR branch update & expanded security alerts
  @PUT("repos/{owner}/{repo}/pulls/{pull_number}/update-branch")
  suspend fun updatePullBranch(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("pull_number") pullNumber: Int,
    @Body request: UpdatePullBranchRequest = UpdatePullBranchRequest()
  ): Response<UpdatePullBranchResponse>

  @GET("repos/{owner}/{repo}/code-scanning/alerts")
  suspend fun getCodeScanningAlerts(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("state") state: String = "open",
    @Query("per_page") perPage: Int = 25
  ): List<CodeScanningAlert>

  @GET("repos/{owner}/{repo}/secret-scanning/alerts")
  suspend fun getSecretScanningAlerts(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("state") state: String = "open",
    @Query("per_page") perPage: Int = 25
  ): List<SecretScanningAlert>

  companion object {
    private const val BASE_URL = "https://api.github.com/"
    private const val CACHE_SIZE_BYTES = 50L * 1024L * 1024L
    private const val MAX_STALE_SECONDS = 7 * 24 * 60 * 60

    fun create(
      tokenProvider: () -> String,
      cacheDir: File? = null,
      isOnline: () -> Boolean = { true }
    ): GitHubApiService {
      val logging = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
      }
      val offlineCacheControl = CacheControl.Builder()
        .onlyIfCached()
        .maxStale(MAX_STALE_SECONDS, TimeUnit.SECONDS)
        .build()

      val clientBuilder = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)

      if (cacheDir != null) {
        val httpDir = File(cacheDir, "github_http_cache").apply { if (!exists()) mkdirs() }
        clientBuilder.cache(Cache(httpDir, CACHE_SIZE_BYTES))
      }

      clientBuilder.addInterceptor { chain ->
        var request = chain.request()
        val builder = request.newBuilder()
          .header("Accept", "application/vnd.github+json")
          .header("User-Agent", "GitPulse-Android/1.2")
          .header("X-GitHub-Api-Version", "2022-11-28")
        val token = tokenProvider().trim()
        if (token.isNotEmpty() && request.url.host.endsWith("github.com")) {
          builder.header("Authorization", "Bearer $token")
        }

        val isGet = request.method.equals("GET", ignoreCase = true)
        if (cacheDir != null && isGet && !isOnline()) {
          builder.cacheControl(offlineCacheControl)
        }
        request = builder.build()

        try {
          chain.proceed(request)
        } catch (e: IOException) {
          if (cacheDir != null && isGet) {
            val fallbackReq = request.newBuilder()
              .cacheControl(offlineCacheControl)
              .build()
            chain.proceed(fallbackReq)
          } else {
            throw e
          }
        }
      }

      if (cacheDir != null) {
        clientBuilder.addNetworkInterceptor { chain ->
          val request = chain.request()
          val response = chain.proceed(request)
          if (!request.method.equals("GET", ignoreCase = true) || !response.isSuccessful) {
            return@addNetworkInterceptor response
          }
          val path = request.url.encodedPath
          val maxAgeSeconds = when {
            path.endsWith("/notifications") ||
              path.endsWith("/rate_limit") ||
              path.endsWith("/user") ||
              path.contains("/events") ||
              path.contains("/actions/runs") -> 20
            path.contains("/commits/") ||
              path.contains("/git/trees/") ||
              path.contains("/compare/") ||
              path.contains("/releases") -> 300
            else -> 120
          }
          val visibility = if (request.header("Authorization") != null) "private" else "public"
          response.newBuilder()
            .removeHeader("Pragma")
            .header("Cache-Control", "$visibility, max-age=$maxAgeSeconds")
            .build()
        }
      }

      val client = clientBuilder
        .addInterceptor(RetryInterceptor())
        .addInterceptor(logging)
        .build()

      val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

      val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

      return retrofit.create(GitHubApiService::class.java)
    }
  }
}
