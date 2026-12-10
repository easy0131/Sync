package com.example.myapplication.music.playback

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.myapplication.BuildConfig
import com.spotify.sdk.android.auth.AuthorizationRequest
import com.spotify.sdk.android.auth.AuthorizationResponse
import com.spotify.sdk.android.auth.PKCEInformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

internal class PlaybackFailure(val action: PlaybackAction, message: String) : Exception(message)

/** Authorization code + PKCE; a client secret must never be added to the Android app. */
class SpotifyAccount private constructor(context: Context) {
    private val credentials = SpotifyCredentials(context.applicationContext)
    private val mutex = Mutex()
    private val http = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()

    fun authorizationRequest(): AuthorizationRequest {
        check(BuildConfig.SPOTIFY_CLIENT_ID.isNotBlank()) { "Spotify Client ID 설정이 필요해요." }
        val verifier = randomValue()
        val state = randomValue()
        credentials.write("pending", JSONObject().put("verifier", verifier).put("state", state)
            .put("created", System.currentTimeMillis()))
        val challenge = base64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))
        return AuthorizationRequest.Builder(BuildConfig.SPOTIFY_CLIENT_ID, AuthorizationResponse.Type.CODE, REDIRECT_URI)
            .setScopes(arrayOf("app-remote-control"))
            .setState(state)
            .setPkceInformation(PKCEInformation.sha256(verifier, challenge))
            .build()
    }

    suspend fun completeAuthorization(uri: Uri) = mutex.withLock {
        require(uri.scheme == "sync-music" && uri.host == "spotify-callback" && uri.path.orEmpty().isEmpty())
        val pending = credentials.read("pending") ?: error("로그인을 다시 시작해 주세요.")
        require(isValidCallback(pending.optString("state"), uri.getQueryParameter("state"),
            pending.optLong("created"), System.currentTimeMillis())) { "로그인 응답을 확인하지 못했어요. 다시 연결해 주세요." }
        credentials.remove("pending") // One use, including cancellation and failed exchanges.
        require(uri.getQueryParameter("error") == null) { "Spotify 연결을 취소했어요." }
        val code = uri.getQueryParameter("code")?.takeIf(String::isNotBlank) ?: error("로그인 코드가 없어요.")
        val body = FormBody.Builder().add("grant_type", "authorization_code")
            .add("client_id", BuildConfig.SPOTIFY_CLIENT_ID).add("redirect_uri", REDIRECT_URI)
            .add("code_verifier", pending.getString("verifier")).add("code", code).build()
        saveToken(exchange(body), null)
    }

    private suspend fun exchange(body: FormBody): JSONObject = withContext(Dispatchers.IO) {
        http.newCall(Request.Builder().url("https://accounts.spotify.com/api/token").post(body).build()).execute().use {
            if (!it.isSuccessful) throw PlaybackFailure(PlaybackAction.CONNECT_SPOTIFY, "Spotify 로그인을 다시 연결해 주세요. (${it.code})")
            JSONObject(it.body?.string() ?: error("빈 로그인 응답"))
        }
    }

    private fun saveToken(response: JSONObject, previousRefresh: String?) {
        val access = response.getString("access_token")
        val refresh = response.optString("refresh_token").ifBlank { previousRefresh.orEmpty() }
        require(access.isNotBlank() && refresh.isNotBlank())
        credentials.write("tokens", JSONObject().put("access", access).put("refresh", refresh)
            .put("expires", System.currentTimeMillis() + response.getLong("expires_in") * 1000L))
    }

    private suspend fun accessToken(forceRefresh: Boolean = false): String = mutex.withLock {
        val current = credentials.read("tokens") ?: throw PlaybackFailure(PlaybackAction.CONNECT_SPOTIFY, "Spotify를 연결해 주세요.")
        if (!forceRefresh && current.optLong("expires") > System.currentTimeMillis() + 60_000) return@withLock current.getString("access")
        val refresh = current.getString("refresh")
        val response = exchange(FormBody.Builder().add("grant_type", "refresh_token")
            .add("client_id", BuildConfig.SPOTIFY_CLIENT_ID).add("refresh_token", refresh).build())
        saveToken(response, refresh)
        response.getString("access_token")
    }

    suspend fun search(request: PlaybackRequest): List<SpotifyTrackChoice> {
        // A broad query also finds localized artist/title aliases. Never silently play a fuzzy match.
        val url = "https://api.spotify.com/v1/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", "${request.artist} ${request.title}")
            .addQueryParameter("type", "track").addQueryParameter("limit", "10").build()
        for (attempt in 0..1) {
            val token = accessToken(forceRefresh = attempt == 1)
            val result = withContext(Dispatchers.IO) {
                http.newCall(Request.Builder().url(url).header("Authorization", "Bearer $token").build()).execute().use {
                    it.code to if (it.isSuccessful) it.body?.string() else null
                }
            }
            if (result.first == 401 && attempt == 0) continue
            if (result.first !in 200..299) throw PlaybackFailure(
                if (result.first == 401) PlaybackAction.CONNECT_SPOTIFY else PlaybackAction.RETRY,
                when (result.first) {
                    403 -> "Spotify 개발자 앱의 테스트 사용자 등록과 계정 이용권을 확인해 주세요."
                    429 -> "Spotify 요청이 많아요. 잠시 후 다시 시도해 주세요."
                    else -> "Spotify 곡 검색에 실패했어요. (${result.first})"
                })
            val items = JSONObject(result.second.orEmpty()).optJSONObject("tracks")?.optJSONArray("items") ?: return emptyList()
            return (0 until items.length()).mapNotNull { index ->
                val track = items.getJSONObject(index)
                val uri = track.optString("uri")
                if (!TRACK_URI.matches(uri) || track.optBoolean("is_playable", true).not()) return@mapNotNull null
                val artists = track.getJSONArray("artists")
                SpotifyTrackChoice(uri, track.getString("name"), (0 until artists.length()).joinToString(", ") { artists.getJSONObject(it).getString("name") }, track.optJSONObject("album")?.optString("name").orEmpty())
            }.distinctBy { it.uri }
        }
        return emptyList()
    }

    suspend fun disconnect() = mutex.withLock { credentials.clear() }

    companion object {
        const val REDIRECT_URI = "sync-music://spotify-callback"
        private val TRACK_URI = Regex("spotify:track:[A-Za-z0-9]{22}")
        @Volatile private var instance: SpotifyAccount? = null
        fun get(context: Context): SpotifyAccount = instance ?: synchronized(this) {
            instance ?: SpotifyAccount(context).also { instance = it }
        }
        private fun base64(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        private fun randomValue() = base64(ByteArray(32).also(SecureRandom()::nextBytes))
        internal fun isValidCallback(expected: String, actual: String?, created: Long, now: Long): Boolean =
            expected.isNotBlank() && actual != null && now - created in 0..600_000 &&
                MessageDigest.isEqual(expected.toByteArray(Charsets.UTF_8), actual.toByteArray(Charsets.UTF_8))
    }
}
