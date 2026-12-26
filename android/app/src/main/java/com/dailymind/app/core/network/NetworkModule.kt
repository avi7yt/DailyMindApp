package com.dailymind.app.core.network

import com.dailymind.app.BuildConfig
import com.dailymind.app.core.datastore.AuthTokenStore
import com.dailymind.app.core.datastore.SessionManager
import retrofit2.HttpException
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

@Singleton
class AuthHeaderInterceptor @Inject constructor(
    private val tokenStore: AuthTokenStore
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val path = original.url.encodedPath
        if (path.endsWith("/auth/google") ||
            path.endsWith("/auth/dev-session") ||
            path.endsWith("/auth/refresh")
        ) {
            return chain.proceed(original)
        }

        val accessToken = tokenStore.currentTokensSync().accessToken
        val request = if (!accessToken.isNullOrBlank()) {
            original.newBuilder()
                .header("Authorization", "Bearer $accessToken")
                .build()
        } else {
            original
        }
        return chain.proceed(request)
    }
}

@Singleton
class TokenRefreshAuthenticator @Inject constructor(
    private val tokenStore: AuthTokenStore,
    private val apiServiceProvider: Provider<DailyMindApiService>,
    private val sessionManager: Provider<SessionManager>
) : Authenticator {
    private val refreshLock = Any()

    override fun authenticate(route: Route?, response: Response): Request? {
        if (responseCount(response) >= 2) return null
        // A 401 from the auth endpoints themselves must not trigger another refresh
        // (a rejected refresh would otherwise recurse into itself).
        val path = response.request.url.encodedPath
        if (path.endsWith("/auth/refresh") || path.endsWith("/auth/google") ||
            path.endsWith("/auth/dev-session")
        ) return null

        // Several requests can fail with 401 at once when the access token expires. Only one may
        // refresh: the server rotates the refresh token, so a second refresh with the old token
        // looks like token reuse and revokes the whole session (signing the user out).
        synchronized(refreshLock) {
            val current = tokenStore.currentTokensSync()
            val sentToken = response.request.header("Authorization")?.removePrefix("Bearer ")
            val latestAccess = current.accessToken
            if (!latestAccess.isNullOrBlank() && latestAccess != sentToken) {
                // Another request already refreshed while this one waited: reuse its token.
                return response.request.newBuilder()
                    .header("Authorization", "Bearer $latestAccess")
                    .build()
            }
            return refresh(response, current.refreshToken ?: return null)
        }
    }

    private fun refresh(response: Response, refreshToken: String): Request? {
        val result = runCatching {
            runBlocking {
                apiServiceProvider.get().refreshToken(RefreshTokenRequest(refreshToken))
            }
        }
        result.exceptionOrNull()?.let { error ->
            // The server rejected the refresh token (expired/revoked): the session is over.
            // Network errors are different: keep the tokens and try again later.
            if (error is HttpException && error.code() in setOf(400, 401, 403)) {
                runBlocking { sessionManager.get().onSessionExpired() }
            }
            return null
        }
        val refreshed = result.getOrNull()?.data ?: return null

        runBlocking {
            tokenStore.saveTokens(
                userId = refreshed.user?.id,
                accessToken = refreshed.accessToken,
                refreshToken = refreshed.refreshToken
            )
        }

        return response.request.newBuilder()
            .header("Authorization", "Bearer ${refreshed.accessToken}")
            .build()
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        authHeaderInterceptor: AuthHeaderInterceptor,
        tokenRefreshAuthenticator: TokenRefreshAuthenticator
    ): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
            redactHeader("Authorization")
            redactHeader("Cookie")
        }

        return OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            // Render's free plan sleeps when idle; the first request waits ~30–60 s for it to wake.
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                // AI endpoints run a model call server-side (a photo can take Gemini's main and backup model,
                // up to 60 s each); give them a longer read timeout.
                val longRunning = chain.request().tag(retrofit2.Invocation::class.java)
                    ?.method()?.isAnnotationPresent(LongRunning::class.java) == true
                if (longRunning) chain.withReadTimeout(150, TimeUnit.SECONDS).proceed(chain.request())
                else chain.proceed(chain.request())
            }
            .addInterceptor(authHeaderInterceptor)
            .addInterceptor(logging)
            .authenticator(tokenRefreshAuthenticator)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(
        okHttpClient: OkHttpClient,
        json: Json
    ): Retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    @Provides
    @Singleton
    fun provideDailyMindApiService(retrofit: Retrofit): DailyMindApiService =
        retrofit.create(DailyMindApiService::class.java)
}
