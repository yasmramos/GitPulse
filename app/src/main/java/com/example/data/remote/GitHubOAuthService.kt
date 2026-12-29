package com.example.data.remote

import com.example.data.model.DeviceCodeResponse
import com.example.data.model.OAuthTokenResponse
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST

interface GitHubOAuthService {

  @FormUrlEncoded
  @POST("login/device/code")
  suspend fun requestDeviceCode(
    @Field("client_id") clientId: String,
    @Field("scope") scope: String = DEFAULT_SCOPES
  ): DeviceCodeResponse

  @FormUrlEncoded
  @POST("login/oauth/access_token")
  suspend fun pollAccessToken(
    @Field("client_id") clientId: String,
    @Field("device_code") deviceCode: String,
    @Field("grant_type") grantType: String = DEVICE_GRANT_TYPE
  ): OAuthTokenResponse

  companion object {
    private const val BASE_URL = "https://github.com/"
    const val DEFAULT_SCOPES = "repo read:user read:org notifications gist"
    const val DEVICE_GRANT_TYPE = "urn:ietf:params:oauth:grant-type:device_code"

    fun create(): GitHubOAuthService {
      val logging = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
      }
      val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
          val request = chain.request().newBuilder()
            .header("Accept", "application/json")
            .header("User-Agent", "GitPulse-Android/1.2")
            .build()
          chain.proceed(request)
        }
        .addInterceptor(logging)
        .build()

      val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

      return Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(GitHubOAuthService::class.java)
    }
  }
}
