package com.melodybubble.server.auth

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.Principal
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.UUID
import javax.crypto.SecretKey
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpHeaders
import com.melodybubble.server.realtime.RealtimeSessionPolicy

data class LoginRequest(val email: String, val password: String)
data class SignupRequest(
    val email: String,
    val password: String,
    val passwordConfirmation: String,
    val displayName: String,
)
data class EmailAvailabilityResponse(val email: String, val available: Boolean)
data class GoogleLoginRequest(val idToken: String)
data class RefreshRequest(val refreshToken: String)
data class LogoutRequest(val refreshToken: String?)
data class OnboardingRequest(
    val acceptedTerms: Boolean,
    val termsVersion: String,
    val genres: List<String>,
)
data class TokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String = "Bearer",
    val expiresInSeconds: Long,
    val isNewUser: Boolean = false,
    val onboardingComplete: Boolean = false,
)

data class JwtSession(
    val userId: UUID,
    val tokenId: String,
    val issuedAt: Instant,
    val expiresAt: Instant,
)

@Component
class JwtService(
    @Value("\${app.jwt.secret}") private val rawSecret: String,
    @Value("\${app.jwt.access-token-minutes}") private val accessMinutes: Long,
) {
    private fun key(): SecretKey {
        if (rawSecret.toByteArray(StandardCharsets.UTF_8).size < 32) {
            throw IllegalStateException("JWT_SECRET must be at least 32 bytes")
        }
        return Keys.hmacShaKeyFor(rawSecret.toByteArray(StandardCharsets.UTF_8))
    }
    fun issue(userId: UUID): String = Jwts.builder().subject(userId.toString()).id(UUID.randomUUID().toString())
        .issuedAt(Date()).expiration(Date.from(Instant.now().plus(accessMinutes, ChronoUnit.MINUTES)))
        .signWith(key()).compact()
    fun parseSession(token: String): JwtSession? = runCatching {
        val claims = Jwts.parser().verifyWith(key()).build().parseSignedClaims(token).payload
        JwtSession(
            userId = UUID.fromString(claims.subject),
            tokenId = claims.id ?: MessageDigest.getInstance("SHA-256")
                .digest(token.toByteArray(StandardCharsets.UTF_8))
                .joinToString("") { "%02x".format(it) },
            issuedAt = claims.issuedAt.toInstant(),
            expiresAt = claims.expiration.toInstant(),
        )
    }.getOrNull()
    fun parse(token: String): UUID? = parseSession(token)?.userId
    fun ttlSeconds() = accessMinutes * 60
}

@Component
class GoogleTokenVerifier(
    @Value("\${app.google.web-client-id}") webClientId: String,
) {
    init {
        require(webClientId.isNotBlank()) { "GOOGLE_WEB_CLIENT_ID must be configured" }
    }
    private val verifier = GoogleIdTokenVerifier.Builder(NetHttpTransport(), GsonFactory.getDefaultInstance())
        .setAudience(listOf(webClientId))
        .build()

    fun verify(rawToken: String): GoogleIdToken.Payload = runCatching {
        verifier.verify(rawToken)?.payload
    }.getOrNull() ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid Google ID token")
}

@Service
class AuthService(
    private val jdbc: JdbcTemplate,
    private val jwt: JwtService,
    private val googleTokens: GoogleTokenVerifier,
    private val realtimeSessions: RealtimeSessionPolicy,
) {
    private val encoder = BCryptPasswordEncoder()
    private val refreshDays = 30L

    fun parseAccessSession(token: String): JwtSession? = jwt.parseSession(token)

    private fun tokenHash(token: String): String = MessageDigest.getInstance("SHA-256")
        .digest(token.toByteArray(StandardCharsets.UTF_8)).joinToString("") { "%02x".format(it) }

    private fun issueSession(userId: UUID, isNewUser: Boolean = false): TokenResponse {
        val refreshToken = "${UUID.randomUUID()}.${UUID.randomUUID()}"
        jdbc.update(
            "insert into refresh_tokens(id,user_id,token_hash,expires_at) values (?,?,?,?)",
            UUID.randomUUID(), userId, tokenHash(refreshToken),
            java.sql.Timestamp.from(Instant.now().plus(refreshDays, ChronoUnit.DAYS)),
        )
        val completed = jdbc.queryForObject(
            "select onboarding_completed from users where id=?", Boolean::class.java, userId,
        ) ?: false
        return TokenResponse(jwt.issue(userId), refreshToken, expiresInSeconds = jwt.ttlSeconds(),
            isNewUser = isNewUser, onboardingComplete = completed)
    }
    fun login(request: LoginRequest): TokenResponse {
        val email = normalizedEmail(request.email)
        if (!validEmail(email) || request.password.isBlank() || request.password.length > 72) {
            throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password")
        }
        val row = jdbc.query("select id, password_hash from users where email = ?", { rs, _ -> UUID.fromString(rs.getString("id")) to rs.getString("password_hash") }, email).firstOrNull()
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password")
        if (row.second == null || !encoder.matches(request.password, row.second)) throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password")
        return issueSession(row.first)
    }

    @Transactional
    fun signup(request: SignupRequest): TokenResponse {
        val email = normalizedEmail(request.email)
        val displayName = request.displayName.trim()
        if (!validEmail(email)) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "올바른 이메일 주소를 입력해 주세요.")
        }
        if (!validPassword(request.password)) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "비밀번호는 영문과 숫자를 포함한 8~72자여야 합니다.")
        }
        if (request.password != request.passwordConfirmation) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "비밀번호 확인이 일치하지 않습니다.")
        }
        if (displayName.length !in 2..40) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "프로필 이름은 2~40자로 입력해 주세요.")
        }
        val userId = UUID.randomUUID()
        val inserted = jdbc.update(
            "insert into users(id,email,password_hash,display_name) values (?,?,?,?) on conflict(email) do nothing",
            userId, email, encoder.encode(request.password), displayName,
        )
        if (inserted != 1) throw ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered")
        jdbc.update("insert into user_privacy_settings(user_id) values (?)", userId)
        return issueSession(userId, isNewUser = true)
    }

    fun emailAvailability(rawEmail: String): EmailAvailabilityResponse {
        val email = normalizedEmail(rawEmail)
        if (!validEmail(email)) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "올바른 이메일 주소를 입력해 주세요.")
        }
        val exists = jdbc.queryForObject(
            "select exists(select 1 from users where email=?)",
            Boolean::class.java,
            email,
        ) == true
        return EmailAvailabilityResponse(email, !exists)
    }

    private fun normalizedEmail(email: String) = email.trim().lowercase()
    private fun validEmail(email: String) = email.length <= 254 && EMAIL.matches(email)
    private fun validPassword(password: String) = password.length in 8..72 &&
        password.any(Char::isLetter) && password.any(Char::isDigit)

    @Transactional
    fun googleLogin(request: GoogleLoginRequest): TokenResponse {
        val payload = googleTokens.verify(request.idToken)
        if (payload.emailVerified != true || payload.email.isNullOrBlank() || payload.subject.isNullOrBlank()) {
            throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Google email is not verified")
        }
        val existingIdentity = findGoogleIdentity(payload.subject)
        val (userId, isNewUser) = existingIdentity?.let { it to false }
            ?: createGoogleUser(payload)
        return issueSession(userId, isNewUser)
    }

    @Transactional
    fun refresh(request: RefreshRequest): TokenResponse {
        val hash = tokenHash(request.refreshToken)
        // Consume only a still-valid token in the same statement that returns its owner.
        // Concurrent updates recheck revoked_at after the winner commits; only one can rotate.
        // Keep consumption and replacement issuance in this transaction so failures roll back both.
        val userId = jdbc.query(
            """update refresh_tokens set revoked_at=statement_timestamp()
               where token_hash=? and revoked_at is null and expires_at>statement_timestamp()
               returning user_id""",
            { rs, _ -> UUID.fromString(rs.getString(1)) }, hash,
        ).firstOrNull() ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is invalid")
        return issueSession(userId)
    }

    @Transactional
    fun logout(userId: UUID, request: LogoutRequest, accessSession: JwtSession?) {
        if (request.refreshToken.isNullOrBlank()) {
            jdbc.update("update refresh_tokens set revoked_at=now() where user_id=? and revoked_at is null", userId)
        } else {
            jdbc.update("update refresh_tokens set revoked_at=now() where user_id=? and token_hash=?", userId, tokenHash(request.refreshToken))
        }
        accessSession?.takeIf { it.userId == userId }?.let(realtimeSessions::revoke)
    }

    @Transactional
    fun completeOnboarding(userId: UUID, request: OnboardingRequest) {
        if (!request.acceptedTerms || request.termsVersion.isBlank()) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Terms must be accepted")
        }
        val genres = request.genres.map(String::trim).filter(String::isNotBlank).distinct().take(8)
        if (genres.isEmpty()) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one genre is required")
        }
        jdbc.update("""update users set onboarding_completed=true,terms_accepted_at=now(),terms_version=?,
            preferred_genres=?,updated_at=now() where id=?""",
            request.termsVersion.take(32), genres.joinToString(","), userId)
    }

    @Transactional
    fun deleteAccount(userId: UUID) {
        jdbc.update("delete from users where id=?", userId)
    }

    private fun findGoogleIdentity(subject: String): UUID? = jdbc.query(
        "select user_id from user_identities where provider='GOOGLE' and provider_subject=?",
        { rs, _ -> UUID.fromString(rs.getString(1)) },
        subject,
    ).firstOrNull()

    private fun createGoogleUser(payload: GoogleIdToken.Payload): Pair<UUID, Boolean> {
        val email = normalizedEmail(payload.email)
        val candidateId = UUID.randomUUID()
        val name = payload["name"]?.toString()?.take(40)?.ifBlank { null } ?: "Google Listener"
        val inserted = jdbc.update(
            "insert into users(id,email,password_hash,display_name) values (?,?,null,?) on conflict (email) do nothing",
            candidateId, email, name,
        )
        if (inserted != 1) {
            // A concurrent first login may have created this same verified Google identity.
            // An equal email alone never proves ownership of an existing local account.
            val concurrentIdentity = findGoogleIdentity(payload.subject)
            if (concurrentIdentity != null) return concurrentIdentity to false
            throw ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered; use the existing sign-in method")
        }
        jdbc.update(
            "insert into user_privacy_settings(user_id) values (?) on conflict (user_id) do nothing",
            candidateId,
        )
        val identityInserted = jdbc.update(
            "insert into user_identities(provider,provider_subject,user_id,email_at_link) values ('GOOGLE',?,?,?) on conflict do nothing",
            payload.subject, candidateId, email,
        )
        if (identityInserted != 1) {
            // Roll back the candidate account with the surrounding googleLogin transaction.
            throw ResponseStatusException(HttpStatus.CONFLICT, "Google identity is already registered; retry sign-in")
        }
        return candidateId to true
    }
}

@RestController
@RequestMapping("/api/v1/auth")
class AuthController(private val authService: AuthService, private val rateLimiter: AuthRateLimiter) {
    @GetMapping("/email-availability")
    fun emailAvailability(@RequestParam email: String): EmailAvailabilityResponse {
        rateLimiter.enforceIdentity(AuthRateAction.EMAIL_AVAILABILITY, email)
        return authService.emailAvailability(email)
    }
    @PostMapping("/login") fun login(@RequestBody request: LoginRequest): TokenResponse {
        rateLimiter.enforceIdentity(AuthRateAction.LOGIN, request.email)
        return authService.login(request)
    }
    @PostMapping("/signup") fun signup(@RequestBody request: SignupRequest): TokenResponse {
        rateLimiter.enforceIdentity(AuthRateAction.SIGNUP, request.email)
        return authService.signup(request)
    }
    @PostMapping("/google") fun googleLogin(@RequestBody request: GoogleLoginRequest) = authService.googleLogin(request)
    @PostMapping("/refresh") fun refresh(@RequestBody request: RefreshRequest): TokenResponse {
        rateLimiter.enforceIdentity(AuthRateAction.REFRESH, request.refreshToken)
        return authService.refresh(request)
    }
    @PostMapping("/logout")
    fun logout(
        principal: Principal,
        servletRequest: HttpServletRequest,
        @RequestBody request: LogoutRequest,
    ) = authService.logout(
        UUID.fromString(principal.name),
        request,
        servletRequest.getHeader(HttpHeaders.AUTHORIZATION)
            ?.removePrefix("Bearer ")
            ?.let(authService::parseAccessSession),
    )
    @PutMapping("/onboarding") fun onboarding(principal: Principal, @RequestBody request: OnboardingRequest) =
        authService.completeOnboarding(UUID.fromString(principal.name), request)
    @DeleteMapping("/account") fun deleteAccount(principal: Principal) =
        authService.deleteAccount(UUID.fromString(principal.name))
}

private val EMAIL = Regex("^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+$")
