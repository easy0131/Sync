package com.melodybubble.server.auth

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.Mockito.mock
import org.mockito.Mockito.verifyNoInteractions
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.test.web.servlet.setup.StandaloneMockMvcBuilder
import org.springframework.web.server.ResponseStatusException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class AuthRateLimitingTest {
    private val counts = ConcurrentHashMap<Pair<AuthRateAction, String>, AtomicInteger>()
    private val keys = mutableListOf<String>()
    private val store = mock(AuthRateLimitStore::class.java) { call ->
        check(call.method.name == "consume")
        val action = call.arguments[0] as AuthRateAction
        val key = call.arguments[1] as String
        val policy = call.arguments[2] as AuthRatePolicy
        keys += key
        val count = counts.computeIfAbsent(action to key) { AtomicInteger() }.incrementAndGet()
        AuthRateDecision(count <= policy.limit, policy.seconds)
    }
    private val limiter = AuthRateLimiter(store, "local-test-secret-with-at-least-32-bytes")
    private val addresses = AuthClientAddressResolver("")
    private val filter = AuthRateLimitFilter(limiter, addresses)

    @ParameterizedTest
    @EnumSource(AuthRateAction::class)
    fun `every public authentication endpoint is limited before expensive work`(action: AuthRateAction) {
        var serviceCalls = 0
        repeat(action.ipPolicy.limit) {
            val response = MockHttpServletResponse()
            filter.doFilter(request(action), response) { _, _ -> serviceCalls++ }
            assertThat(response.status).isEqualTo(200)
        }
        val blocked = MockHttpServletResponse()
        filter.doFilter(request(action), blocked) { _, _ -> serviceCalls++ }
        assertThat(serviceCalls).isEqualTo(action.ipPolicy.limit)
        assertThat(blocked.status).isEqualTo(429)
        assertThat(blocked.getHeader("Retry-After")).isEqualTo(action.ipPolicy.seconds.toString())
        assertThat(blocked.getHeader("Cache-Control")).isEqualTo("no-store")
        assertThat(blocked.contentAsString).contains("retryAfterSeconds")
    }

    @Test
    fun `changing email case or client address cannot bypass the account quota`() {
        val auth = mock(AuthService::class.java) { throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password") }
        val mvc = MockMvcBuilders.standaloneSetup(AuthController(auth, limiter)).addFilters<StandaloneMockMvcBuilder>(filter).build()
        repeat(10) { attempt ->
            val email = if (attempt % 2 == 0) " Listener@Example.com " else "listener@example.com"
            val result = mvc.perform(post("/api/v1/auth/login").with { it.remoteAddr = "192.0.2.${attempt + 1}"; it }
                .contentType(MediaType.APPLICATION_JSON).content("""{"email":"$email","password":"wrong-password"}""")).andReturn()
            assertThat(result.response.status).isEqualTo(401)
        }
        val blocked = mvc.perform(post("/api/v1/auth/login").with { it.remoteAddr = "192.0.2.99"; it }
            .contentType(MediaType.APPLICATION_JSON).content("""{"email":"listener@example.com","password":"wrong-password"}""")).andReturn().response
        assertThat(blocked.status).isEqualTo(429)
        assertThat(blocked.getHeader("Retry-After")).isEqualTo("900")
    }

    @Test
    fun `signup email lookup and refresh enforce identity quotas before their services`() {
        for ((action, value) in listOf(
            AuthRateAction.SIGNUP to "listener@example.com",
            AuthRateAction.EMAIL_AVAILABILITY to "listener@example.com",
            AuthRateAction.REFRESH to "opaque-refresh-token",
        )) {
            repeat(requireNotNull(action.identityPolicy).limit) { limiter.enforceIdentity(action, value) }
            val auth = mock(AuthService::class.java)
            val mvc = MockMvcBuilders.standaloneSetup(AuthController(auth, limiter)).addFilters<StandaloneMockMvcBuilder>(filter).build()
            val builder = when (action) {
                AuthRateAction.SIGNUP -> post(action.path).contentType(MediaType.APPLICATION_JSON)
                    .content("""{"email":"$value","password":"password123","passwordConfirmation":"password123","displayName":"Listener"}""")
                AuthRateAction.REFRESH -> post(action.path).contentType(MediaType.APPLICATION_JSON).content("""{"refreshToken":"$value"}""")
                else -> get(action.path).param("email", value)
            }
            val response = mvc.perform(builder).andReturn().response
            assertThat(response.status).isEqualTo(429)
            assertThat(response.getHeader("Retry-After")).isNotBlank()
            verifyNoInteractions(auth)
        }
    }

    @Test
    fun `malformed JSON still consumes the network quota`() {
        val auth = mock(AuthService::class.java)
        val mvc = MockMvcBuilders.standaloneSetup(AuthController(auth, limiter)).addFilters<StandaloneMockMvcBuilder>(filter).build()
        repeat(30) {
            val response = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{")).andReturn().response
            assertThat(response.status).isEqualTo(400)
        }
        assertThat(mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{")).andReturn().response.status).isEqualTo(429)
        verifyNoInteractions(auth)
    }

    @Test
    fun `untrusted forwarded headers cannot reset a source quota`() {
        repeat(30) { attempt ->
            val request = request(AuthRateAction.LOGIN).apply {
                addHeader("X-Forwarded-For", "192.0.2.${attempt + 1}")
                addHeader("Forwarded", "for=192.0.2.${attempt + 1}")
            }
            filter.doFilter(request, MockHttpServletResponse()) { _, _ -> }
        }
        val response = MockHttpServletResponse()
        filter.doFilter(request(AuthRateAction.LOGIN).apply { addHeader("X-Forwarded-For", "203.0.113.99") }, response) { _, _ -> error("Must be blocked") }
        assertThat(response.status).isEqualTo(429)
    }

    @Test
    fun `trusted ALB uses the appended address rather than a forged prefix`() {
        val resolver = AuthClientAddressResolver("10.20.0.0/16")
        val request = request(AuthRateAction.LOGIN).apply {
            remoteAddr = "10.20.1.2"
            addHeader("X-Forwarded-For", "203.0.113.99, 192.0.2.10")
            addHeader("X-Real-IP", "203.0.113.88")
        }
        assertThat(resolver.resolve(request)).isEqualTo("192.0.2.10")
        request.remoteAddr = "10.21.1.2"
        assertThat(resolver.resolve(request)).isEqualTo("10.21.1.2")
    }

    @Test
    fun `IPv6 spellings normalize to the same source`() {
        val first = request(AuthRateAction.LOGIN).apply { remoteAddr = "2001:db8::1" }
        val second = request(AuthRateAction.LOGIN).apply { remoteAddr = "2001:0db8:0000:0000:0000:0000:0000:0001" }
        assertThat(addresses.resolve(first)).isEqualTo(addresses.resolve(second))
    }

    @Test
    fun `ambiguous or invalid forwarding data is rejected instead of selecting a different quota`() {
        val trustedFilter = AuthRateLimitFilter(limiter, AuthClientAddressResolver("10.20.0.0/16"))
        for (headers in listOf(emptyList(), listOf("attacker.invalid"), listOf("999.1.1.1"), listOf("192.0.2.1", "192.0.2.2"))) {
            val request = request(AuthRateAction.LOGIN).apply {
                remoteAddr = "10.20.1.2"
                headers.forEach { addHeader("X-Forwarded-For", it) }
            }
            val response = MockHttpServletResponse()
            trustedFilter.doFilter(request, response) { _, _ -> error("Invalid proxy data must not reach authentication") }
            assertThat(response.status).isEqualTo(400)
        }
        assertThat(counts).isEmpty()
        assertThrows(IllegalArgumentException::class.java) { AuthClientAddressResolver("0.0.0.0/0") }
        assertThrows(IllegalArgumentException::class.java) { AuthClientAddressResolver("::/0") }
    }

    @Test
    fun `encoded URLs and a context prefix cannot bypass the endpoint quota`() {
        repeat(30) {
            val request = MockHttpServletRequest("POST", "/sync/api/v1/auth/%67oogle").apply {
                contextPath = "/sync"
                remoteAddr = "192.0.2.1"
            }
            filter.doFilter(request, MockHttpServletResponse()) { _, _ -> }
        }
        val blocked = MockHttpServletResponse()
        filter.doFilter(request(AuthRateAction.GOOGLE), blocked) { _, _ -> error("Encoded requests must share the quota") }
        assertThat(blocked.status).isEqualTo(429)
    }

    @Test
    fun `stored keys conceal raw identities and separate IP email and token namespaces`() {
        limiter.enforceIp(AuthRateAction.LOGIN, "192.0.2.1")
        limiter.enforceIdentity(AuthRateAction.LOGIN, "192.0.2.1")
        limiter.enforceIdentity(AuthRateAction.REFRESH, "CaseSensitiveToken")
        limiter.enforceIdentity(AuthRateAction.REFRESH, "casesensitivetoken")
        assertThat(keys).hasSize(4).doesNotHaveDuplicates()
        assertThat(keys.all { it.matches(Regex("[0-9a-f]{64}")) }).isTrue()
    }

    @Test
    fun `health checks ordinary app requests and preflights do not use auth quotas`() {
        for ((method, path) in listOf("GET" to "/actuator/health", "GET" to "/api/v1/nearby/snapshot", "OPTIONS" to "/api/v1/auth/login")) {
            filter.doFilter(MockHttpServletRequest(method, path), MockHttpServletResponse()) { _, _ -> }
        }
        assertThat(counts).isEmpty()
    }

    @Test
    fun `separate sources and auth actions have independent quotas`() {
        repeat(30) { limiter.enforceIp(AuthRateAction.LOGIN, "192.0.2.1") }
        assertThrows(AuthRateLimitExceeded::class.java) { limiter.enforceIp(AuthRateAction.LOGIN, "192.0.2.1") }
        limiter.enforceIp(AuthRateAction.LOGIN, "192.0.2.2")
        limiter.enforceIp(AuthRateAction.GOOGLE, "192.0.2.1")
    }

    private fun request(action: AuthRateAction) = MockHttpServletRequest("POST", action.path).apply { remoteAddr = "192.0.2.1" }
}
