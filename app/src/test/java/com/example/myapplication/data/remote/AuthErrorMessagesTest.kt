package com.example.myapplication.data.remote

import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException

class AuthErrorMessagesTest {
    @Test
    fun showsTheServerWaitInsteadOfAnIncorrectPasswordMessage() {
        assertTrue(requireNotNull(authRateLimitMessage(error(429, "900"))).contains("15분 후"))
        assertTrue(requireNotNull(authRateLimitMessage(error(429, "30"))).contains("30초 후"))
        assertTrue(requireNotNull(authRateLimitMessage(error(429, "61"))).contains("2분 후"))
    }

    @Test
    fun missingOrInvalidWaitHeadersStillGiveAUsefulRetryMessage() {
        for (header in listOf(null, "invalid", "0", "-1", "999999999999999999999999")) {
            assertTrue(requireNotNull(authRateLimitMessage(error(429, header))).contains("잠시 후"))
        }
    }

    @Test
    fun excessiveWaitValuesAreBounded() {
        assertTrue(requireNotNull(authRateLimitMessage(error(429, "86400"))).contains("60분 후"))
    }

    @Test
    fun otherFailuresKeepTheirExistingHandling() {
        assertNull(authRateLimitMessage(error(401, "60")))
        assertNull(authRateLimitMessage(error(409, null)))
        assertNull(authRateLimitMessage(java.io.IOException("offline")))
    }

    private fun error(code: Int, retryAfter: String?): HttpException {
        val raw = okhttp3.Response.Builder().request(Request.Builder().url("https://example.test/auth").build())
            .protocol(Protocol.HTTP_1_1).code(code).message("test")
        retryAfter?.let { raw.header("Retry-After", it) }
        return HttpException(retrofit2.Response.error<Any>("{}".toResponseBody(), raw.build()))
    }
}
