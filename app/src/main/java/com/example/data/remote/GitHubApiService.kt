package com.example.data.remote

import com.example.data.model.GitHubContentItem
import com.example.data.model.GitHubIssue
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubUser
import com.example.data.model.RateLimitResponse
import com.example.data.model.ReadmeResponse
import com.example.data.model.RepoSearchResponse
import com.example.data.model.UserSearchResponse
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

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

  @GET("repos/{owner}/{repo}/readme")
  suspend fun getReadme(
    @Path("owner") owner: String,
    @Path("repo") repo: String
  ): ReadmeResponse

  @GET("repos/{owner}/{repo}/contents/{path}")
  suspend fun getContents(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("path", encoded = true) path: String
  ): List<GitHubContentItem>

  @GET("repos/{owner}/{repo}/contents")
  suspend fun getRootContents(
    @Path("owner") owner: String,
    @Path("repo") repo: String
  ): List<GitHubContentItem>

  @GET("repos/{owner}/{repo}/contents/{path}")
  suspend fun getFileContent(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("path", encoded = true) path: String
  ): ReadmeResponse

  @GET("repos/{owner}/{repo}/issues")
  suspend fun getIssues(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("state") state: String = "open",
    @Query("per_page") perPage: Int = 30
  ): List<GitHubIssue>

  companion object {
    private const val BASE_URL = "https://api.github.com/"

    fun create(tokenProvider: () -> String): GitHubApiService {
      val logging = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
      }
      val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
          val builder = chain.request().newBuilder()
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "GitPulse-Android/1.1")
            .header("X-GitHub-Api-Version", "2022-11-28")
          val token = tokenProvider().trim()
          if (token.isNotEmpty()) {
            builder.header("Authorization", "Bearer $token")
          }
          chain.proceed(builder.build())
        }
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
