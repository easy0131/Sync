package com.example.myapplication.data.remote

import com.example.myapplication.BuildConfig
import com.example.myapplication.data.local.SessionStore
import com.example.myapplication.data.local.StoredSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Authenticator
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.Route
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.CopyOnWriteArraySet
import java.io.IOException

object ApiClient {
    fun configureSession(tokenStore: SessionStore, onSessionExpired: () -> Unit) {
        SessionRuntime.configure(tokenStore, onSessionExpired)
    }

    fun addAccessTokenListener(listener: (String) -> Unit): () -> Unit =
        SessionRuntime.addAccessTokenListener(listener)

    fun addSessionExpiredListener(listener: () -> Unit) {
        SessionRuntime.addSessionExpiredListener(listener)
    }

    fun invalidateSession() {
        SessionRuntime.invalidate()
    }

    internal fun currentSession(): StoredSession? = SessionRuntime.currentSession()
    internal fun sessionVersion(): Long = SessionRuntime.version()
    internal fun acceptSession(expectedVersion: Long, response: TokenResponse): Boolean =
        SessionRuntime.install(expectedVersion, response)

    internal suspend fun restoreSession(environment: ApiEnvironment = ApiEnvironment()): Result<TokenResponse>? {
        val ticket = SessionRuntime.ticket() ?: return null
        return withContext(Dispatchers.IO) { SessionRuntime.refresh(environment, ticket) }
    }

    internal fun logout(environment: ApiEnvironment = ApiEnvironment()) = SessionRuntime.logout(environment)
    internal fun clearSession() = SessionRuntime.clear()

    private fun retrofit(environment: ApiEnvironment): Retrofit = Retrofit.Builder()
        .baseUrl(environment.apiBaseUrl.trimEnd('/') + "/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    private fun authenticatedRetrofit(environment: ApiEnvironment): Retrofit = Retrofit.Builder()
        .baseUrl(environment.apiBaseUrl.trimEnd('/') + "/")
        .client(authenticatedClient(environment))
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    private fun authenticatedClient(environment: ApiEnvironment, builder: OkHttpClient.Builder = OkHttpClient.Builder()): OkHttpClient =
        builder
            .addInterceptor { chain ->
                val authorization = chain.request().header("Authorization")
                val request = if (authorization != null) {
                    val ticket = SessionRuntime.ticketFor(authorization.removePrefix("Bearer "))
                        ?: throw IOException("Login session changed; request cancelled")
                    chain.request().newBuilder()
                        .header("Authorization", "Bearer ${ticket.session.accessToken}")
                        .tag(SessionTicket::class.java, ticket).build()
                } else chain.request()
                chain.proceed(request)
            }
            .authenticator(SessionAuthenticator(environment))
            .build()

    fun createAuthApi(environment: ApiEnvironment = ApiEnvironment()): AuthApi {
        requireSecureAuthUrl(environment.apiBaseUrl, BuildConfig.DEBUG)
        return retrofit(environment).create(AuthApi::class.java)
    }

    fun createMusicSearchApi(): MusicSearchApi = Retrofit.Builder()
        .baseUrl("https://itunes.apple.com/")
        .client(
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()
        )
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(MusicSearchApi::class.java)

    fun createDeezerArtistApi(): DeezerArtistApi = Retrofit.Builder()
        .baseUrl("https://api.deezer.com/")
        .client(
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()
        )
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(DeezerArtistApi::class.java)

    fun createNearbyApi(environment: ApiEnvironment = ApiEnvironment()): NearbyApi =
        authenticatedRetrofit(environment).create(NearbyApi::class.java)

    fun createTasteApi(environment: ApiEnvironment = ApiEnvironment()): TasteApi =
        authenticatedRetrofit(environment).create(TasteApi::class.java)

    fun createProfileApi(environment: ApiEnvironment = ApiEnvironment()): ProfileApi =
        authenticatedRetrofit(environment).create(ProfileApi::class.java)

    fun createSocialApi(environment: ApiEnvironment = ApiEnvironment()): SocialApi =
        authenticatedRetrofit(environment).create(SocialApi::class.java)

    fun createBuildingLoungeApi(environment: ApiEnvironment = ApiEnvironment()): BuildingLoungeApi =
        retrofit(environment).create(BuildingLoungeApi::class.java)

    fun createLocationLoungeApi(environment: ApiEnvironment = ApiEnvironment()): LocationLoungeApi =
        authenticatedRetrofit(environment).create(LocationLoungeApi::class.java)

}

private object SessionRuntime {
    @Volatile private var coordinator: SessionCoordinator? = null
    @Volatile private var expiredCallback: (() -> Unit)? = null
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val authClient = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).build()
    private val accessTokenListeners = CopyOnWriteArraySet<(String) -> Unit>()
    private val sessionExpiredListeners = CopyOnWriteArraySet<() -> Unit>()

    @Synchronized
    fun configure(tokenStore: SessionStore, onSessionExpired: () -> Unit) {
        expiredCallback = onSessionExpired
        // Application and ViewModel configure the same login; never reset its generation or refresh lock.
        if (coordinator == null) coordinator = SessionCoordinator(
            tokenStore,
            onRefreshed = { token -> accessTokenListeners.forEach { runCatching { it(token) } } },
            onCleared = { expired ->
                if (expired) runCatching { expiredCallback?.invoke() }
                sessionExpiredListeners.forEach { runCatching(it) }
            },
            discardSession = { revokeLater(it, ApiEnvironment()) },
        )
    }

    fun currentSession(): StoredSession? = coordinator?.current()
    fun version(): Long = requireNotNull(coordinator).version()
    fun ticket(): SessionTicket? = coordinator?.ticket()
    fun ticketFor(token: String): SessionTicket? = coordinator?.ticketFor(token)
    fun install(expectedVersion: Long, response: TokenResponse): Boolean =
        requireNotNull(coordinator).install(expectedVersion, response)

    fun addAccessTokenListener(listener: (String) -> Unit): () -> Unit {
        accessTokenListeners += listener
        return { accessTokenListeners -= listener }
    }

    fun addSessionExpiredListener(listener: () -> Unit) {
        sessionExpiredListeners += listener
    }

    fun invalidate() {
        coordinator?.clear(expired = true)
    }

    fun clear() { coordinator?.clear() }

    fun logout(environment: ApiEnvironment) {
        coordinator?.clear()?.let { revokeLater(it, environment) }
    }

    fun refresh(environment: ApiEnvironment, ticket: SessionTicket): Result<TokenResponse>? {
        val state = coordinator ?: return null
        return try {
            state.refresh(ticket, discard = { revokeLater(it, environment) },
                fetch = AuthSessionTransport(environment.apiBaseUrl, authClient, BuildConfig.DEBUG)::refresh)?.let { Result.success(it) }
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    private fun revokeLater(session: StoredSession, environment: ApiEnvironment) {
        // This outlives the screen; an abandoned refresh response must also be revoked remotely.
        cleanupScope.launch { runCatching { AuthSessionTransport(environment.apiBaseUrl, authClient, BuildConfig.DEBUG).logout(session) } }
    }
}

private class SessionAuthenticator(private val environment: ApiEnvironment) : Authenticator {
    override fun authenticate(route: Route?, response: Response): okhttp3.Request? {
        if (response.priorResponse != null) return null
        val ticket = response.request.tag(SessionTicket::class.java) ?: return null
        val renewed = SessionRuntime.refresh(environment, ticket)?.getOrNull()?.accessToken ?: return null
        if (SessionRuntime.currentSession()?.accessToken != renewed) return null
        return response.request.newBuilder().header("Authorization", "Bearer $renewed").build()
    }
}
