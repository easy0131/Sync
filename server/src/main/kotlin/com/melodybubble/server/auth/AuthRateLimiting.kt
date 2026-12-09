package com.melodybubble.server.auth

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.security.web.util.matcher.IpAddressMatcher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.filter.OncePerRequestFilter
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.util.UrlPathHelper
import java.net.InetAddress
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class AuthRatePolicy(val limit: Int, val seconds: Long)

enum class AuthRateAction(val path: String, val ipPolicy: AuthRatePolicy, val identityPolicy: AuthRatePolicy? = null) {
    LOGIN("/api/v1/auth/login", AuthRatePolicy(30, 60), AuthRatePolicy(10, 900)),
    SIGNUP("/api/v1/auth/signup", AuthRatePolicy(10, 3_600), AuthRatePolicy(5, 3_600)),
    GOOGLE("/api/v1/auth/google", AuthRatePolicy(30, 60)),
    REFRESH("/api/v1/auth/refresh", AuthRatePolicy(120, 60), AuthRatePolicy(10, 60)),
    EMAIL_AVAILABILITY("/api/v1/auth/email-availability", AuthRatePolicy(60, 60), AuthRatePolicy(10, 60)),
}

data class AuthRateDecision(val allowed: Boolean, val retryAfterSeconds: Long)

@Service
class AuthRateLimitStore(private val jdbc: JdbcTemplate) {
    // Commit the attempt independently, even if the subsequent authentication transaction fails.
    // Return a decision instead of throwing here, so a rejected request cannot roll back its counter.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun consume(action: AuthRateAction, subjectHash: String, policy: AuthRatePolicy): AuthRateDecision = jdbc.query(
        """
        INSERT INTO auth_request_rate_limits(action,subject_hash,request_count,reset_at)
        VALUES (?,?,1,statement_timestamp() + ? * interval '1 second')
        ON CONFLICT(action,subject_hash) DO UPDATE SET
          request_count = CASE WHEN auth_request_rate_limits.reset_at <= statement_timestamp()
            THEN 1 ELSE LEAST(auth_request_rate_limits.request_count + 1, ?) END,
          reset_at = CASE WHEN auth_request_rate_limits.reset_at <= statement_timestamp()
            THEN excluded.reset_at ELSE auth_request_rate_limits.reset_at END
        RETURNING request_count,
          GREATEST(1,CEIL(EXTRACT(EPOCH FROM (reset_at - statement_timestamp())))) AS retry_after
        """.trimIndent(),
        { rs, _ -> AuthRateDecision(rs.getInt("request_count") <= policy.limit, rs.getLong("retry_after")) },
        action.name, subjectHash, policy.seconds, policy.limit + 1,
    ).single()

    @Scheduled(fixedDelay = 3_600_000)
    fun pruneExpired() {
        jdbc.update("DELETE FROM auth_request_rate_limits WHERE reset_at < statement_timestamp() - interval '1 day'")
    }
}

@Service
class AuthRateLimiter(
    private val store: AuthRateLimitStore,
    @Value("\${app.jwt.secret}") secret: String,
) {
    private val key = SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256")

    init {
        require(secret.toByteArray(Charsets.UTF_8).size >= 32) { "JWT_SECRET must be at least 32 bytes" }
    }

    fun enforceIp(action: AuthRateAction, address: String) = enforce(action, "ip", address, action.ipPolicy)

    fun enforceIdentity(action: AuthRateAction, value: String) {
        val policy = requireNotNull(action.identityPolicy)
        val token = action == AuthRateAction.REFRESH
        val canonical = if (token) value else value.trim().lowercase(Locale.ROOT)
        enforce(action, if (token) "refresh-token" else "email", canonical, policy)
    }

    private fun enforce(action: AuthRateAction, kind: String, value: String, policy: AuthRatePolicy) {
        val mac = Mac.getInstance("HmacSHA256").apply { init(key) }
        val digest = mac.doFinal("sync-auth-rate-limit\u0000$kind\u0000$value".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val decision = store.consume(action, digest, policy)
        if (!decision.allowed) throw AuthRateLimitExceeded(decision.retryAfterSeconds)
    }
}

class AuthRateLimitExceeded(val retryAfterSeconds: Long) : ResponseStatusException(
    HttpStatus.TOO_MANY_REQUESTS, "요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.",
) {
    override fun getHeaders() = HttpHeaders().apply {
        set(HttpHeaders.RETRY_AFTER, retryAfterSeconds.toString())
        set(HttpHeaders.CACHE_CONTROL, "no-store")
    }
}

@Service
class AuthClientAddressResolver(
    @Value("\${app.auth-rate-limit.trusted-proxy-cidrs:}") trustedProxyCidrs: String,
) {
    private val trustedProxies = trustedProxyCidrs.split(',').map(String::trim).filter(String::isNotEmpty).map {
        require(!it.endsWith("/0")) { "Trust only the actual proxy networks, not all addresses" }
        IpAddressMatcher(it)
    }

    fun resolve(request: HttpServletRequest): String {
        val peer = literalAddress(request.remoteAddr) ?: "unknown-peer"
        if (peer == "unknown-peer" || trustedProxies.none { it.matches(peer) }) return peer
        // A single trusted ALB in append mode adds the real client at the RIGHT end.
        // Client-supplied prefixes and Forwarded/X-Real-IP headers are never trusted.
        val headers = request.getHeaders("X-Forwarded-For").toList()
        if (headers.size != 1) throw InvalidAuthClientAddress()
        return literalAddress(headers.single().substringAfterLast(',').trim()) ?: throw InvalidAuthClientAddress()
    }

    private fun literalAddress(raw: String?): String? {
        val value = raw?.trim() ?: return null
        if (value.length !in 2..64 || !value.matches(Regex("[0-9a-fA-F:.]+"))) return null
        if (!value.contains(':')) {
            val octets = value.split('.')
            if (octets.size != 4) return null
            val numbers = octets.map { it.toIntOrNull()?.takeIf { n -> n in 0..255 } ?: return null }
            return InetAddress.getByAddress(numbers.map(Int::toByte).toByteArray()).hostAddress
        }
        // Only IPv6 literals reach this branch; host names never reach the name resolver.
        return runCatching { InetAddress.getByName(value).hostAddress }.getOrNull()
    }
}

private class InvalidAuthClientAddress : RuntimeException()

// Constructed only in the security chain, not auto-registered as a second servlet filter.
class AuthRateLimitFilter(
    private val limiter: AuthRateLimiter,
    private val addresses: AuthClientAddressResolver,
) : OncePerRequestFilter() {
    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        // Match the same decoded application path as MVC, including encoded unreserved characters.
        val path = UrlPathHelper.defaultInstance.getPathWithinApplication(request)
        val action = AuthRateAction.entries.firstOrNull { it.path == path }
        if (action == null || request.method == "OPTIONS") {
            chain.doFilter(request, response)
            return
        }
        try {
            limiter.enforceIp(action, addresses.resolve(request))
        } catch (_: InvalidAuthClientAddress) {
            response.status = HttpStatus.BAD_REQUEST.value()
            response.contentType = "application/json"
            response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store")
            response.writer.write("""{"status":400,"message":"Invalid client address headers"}""")
            return
        } catch (error: AuthRateLimitExceeded) {
            response.status = HttpStatus.TOO_MANY_REQUESTS.value()
            response.characterEncoding = "UTF-8"
            response.contentType = "application/json"
            response.setHeader(HttpHeaders.RETRY_AFTER, error.retryAfterSeconds.toString())
            response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store")
            response.writer.write("""{"status":429,"message":"요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.","retryAfterSeconds":${error.retryAfterSeconds}}""")
            return
        }
        chain.doFilter(request, response)
    }
}
