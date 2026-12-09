package com.example.myapplication.data.remote

import com.example.myapplication.data.local.StoredSession
import com.google.gson.Gson
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import java.io.IOException

/** A separate client avoids recursion into the authenticated client's 401 handler. */
internal class AuthSessionTransport(
    private val baseUrl: String,
    private val client: OkHttpClient,
    allowLocalDebug: Boolean = false,
) {
    private val gson = Gson()
    init { requireSecureAuthUrl(baseUrl, allowLocalDebug) }

    fun refresh(refreshToken: String): TokenResponse {
        val request = request("refresh", RefreshRequest(refreshToken)).build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw httpError(response)
            val session = try {
                gson.fromJson(response.body?.charStream(), TokenResponse::class.java)
            } catch (error: Exception) {
                throw IOException("Invalid session refresh response", error)
            }
            if (session == null || session.accessToken.isNullOrBlank() || session.refreshToken.isNullOrBlank()) {
                throw IOException("Invalid session refresh response")
            }
            session
        }
    }

    fun logout(session: StoredSession) {
        try {
            logoutOnce(session)
        } catch (error: HttpException) {
            if (error.code() != 401 || session.refreshToken == null) throw error
            // An expired access token cannot authorize logout. Rotate solely to revoke, never to save.
            val renewed = refresh(session.refreshToken)
            logoutOnce(StoredSession(renewed.accessToken, renewed.refreshToken))
        }
    }

    private fun logoutOnce(session: StoredSession) {
        val request = request("logout", LogoutRequest(session.refreshToken))
            .header("Authorization", "Bearer ${session.accessToken}").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw httpError(response)
        }
    }

    private fun request(path: String, body: Any) = Request.Builder()
        .url(baseUrl.trimEnd('/') + "/api/v1/auth/$path")
        .post(gson.toJson(body).toRequestBody("application/json".toMediaType()))

    private fun httpError(response: okhttp3.Response) = HttpException(
        // Retain status/Retry-After without copying credentials or arbitrary error bodies.
        retrofit2.Response.error<Any>("".toResponseBody(), response),
    )
}

internal fun requireSecureAuthUrl(baseUrl: String, allowLocalDebug: Boolean) {
    val url = baseUrl.toHttpUrl()
    require(url.isHttps || (allowLocalDebug && url.host in setOf("localhost", "127.0.0.1", "::1", "10.0.2.2"))) {
        "API_BASE_URL must use HTTPS."
    }
}
