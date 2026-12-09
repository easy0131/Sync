package com.example.myapplication.data.remote

import com.example.myapplication.data.local.StoredSession
import com.google.gson.JsonParser
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.HttpException
import java.io.IOException

class AuthSessionTransportTest {
    @Test
    fun credentialsRequireHttpsExceptExactDebugLoopbackHosts() {
        requireSecureAuthUrl("https://session.test", false)
        requireSecureAuthUrl("http://10.0.2.2:8080", true)
        requireSecureAuthUrl("http://localhost:8080", true)
        for (url in listOf("http://session.test", "http://localhost.evil.test", "http://10.0.2.2.evil.test", "http://localhost@evil.test")) {
            assertThrows(IllegalArgumentException::class.java) { requireSecureAuthUrl(url, true) }
        }
        assertThrows(IllegalArgumentException::class.java) { requireSecureAuthUrl("http://localhost:8080", false) }
    }

    @Test
    fun logoutSendsTheExactLatestTokenPair() {
        val server = RecordedTransport(listOf(Reply(200)))
        server.transport.logout(StoredSession("latest-access", "latest-refresh"))
        assertEquals(1, server.requests.size)
        assertEquals("/api/v1/auth/logout", server.requests.single().url.encodedPath)
        assertEquals("Bearer latest-access", server.requests.single().header("Authorization"))
        assertEquals("latest-refresh", refreshBody(server.requests.single()))
    }

    @Test
    fun expiredAccessIsRotatedOnlyToLogOutTheNewPair() {
        val server = RecordedTransport(listOf(Reply(401), Reply(200, sessionJson), Reply(200)))
        server.transport.logout(StoredSession("expired-access", "old-refresh"))
        assertEquals(listOf("/api/v1/auth/logout", "/api/v1/auth/refresh", "/api/v1/auth/logout"), server.requests.map { it.url.encodedPath })
        assertEquals("old-refresh", refreshBody(server.requests[1]))
        assertNull(server.requests[1].header("Authorization"))
        assertEquals("Bearer new-access", server.requests[2].header("Authorization"))
        assertEquals("new-refresh", refreshBody(server.requests[2]))
    }

    @Test
    fun temporaryLogoutFailuresDoNotRotateOrLoop() {
        for (code in listOf(429, 500, 503)) {
            val server = RecordedTransport(listOf(Reply(code)))
            val error = assertThrows(HttpException::class.java) { server.transport.logout(StoredSession("a", "r")) }
            assertEquals(code, error.code())
            assertEquals(1, server.requests.size)
        }
    }

    @Test
    fun aRejectedRefreshDuringLogoutStopsAfterOneRecoveryAttempt() {
        val server = RecordedTransport(listOf(Reply(401), Reply(401)))
        assertThrows(HttpException::class.java) { server.transport.logout(StoredSession("a", "r")) }
        assertEquals(2, server.requests.size)
    }

    @Test
    fun refreshRetainsRetryAfterAndRequiresBothNewCredentials() {
        val limited = RecordedTransport(listOf(Reply(429)))
        val error = assertThrows(HttpException::class.java) { limited.transport.refresh("old-refresh") }
        assertEquals("30", error.response()?.headers()?.get("Retry-After"))
        for (body in listOf("null", "{}", "not-json", """{"accessToken":"a"}""", """{"accessToken":"","refreshToken":"r"}""")) {
            val malformed = RecordedTransport(listOf(Reply(200, body)))
            assertThrows(IOException::class.java) { malformed.transport.refresh("old-refresh") }
        }
        val valid = RecordedTransport(listOf(Reply(200, sessionJson))).transport.refresh("old-refresh")
        assertEquals("new-access", valid.accessToken)
        assertEquals("new-refresh", valid.refreshToken)
    }

    @Test
    fun accessOnlyLogoutDoesNotAttemptAnImpossibleRefresh() {
        val server = RecordedTransport(listOf(Reply(401)))
        assertThrows(HttpException::class.java) { server.transport.logout(StoredSession("a", null)) }
        assertEquals(1, server.requests.size)
    }

    private fun refreshBody(request: Request): String = JsonParser.parseString(
        Buffer().also { request.body!!.writeTo(it) }.readUtf8(),
    ).asJsonObject["refreshToken"].asString

    private data class Reply(val code: Int, val body: String = "{}")
    private class RecordedTransport(private val replies: List<Reply>) {
        val requests = mutableListOf<Request>()
        val transport = AuthSessionTransport("https://session.test", OkHttpClient.Builder().addInterceptor { chain ->
            requests += chain.request()
            val reply = replies[requests.lastIndex]
            okhttp3.Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(reply.code).message("test").header("Retry-After", "30").body(reply.body.toResponseBody()).build()
        }.build())
    }

    private val sessionJson = """{"accessToken":"new-access","refreshToken":"new-refresh","expiresInSeconds":3600}"""
}
