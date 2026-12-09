package com.melodybubble.server.auth

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken
import com.melodybubble.server.realtime.RealtimeSessionPolicy
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

/** Exercises account selection and token issuance, including database uniqueness conflicts. */
class GoogleAccountIsolationTest {
    private val accounts = AuthTables()
    private var googlePayload = verifiedGoogleIdentity("google-owner", "listener@example.com")
    private val issuedAccessTokens = mutableListOf<UUID>()
    private val jwt = mock(JwtService::class.java) { call ->
        when (call.method.name) {
            "issue" -> (call.arguments[0] as UUID).let { userId ->
                issuedAccessTokens += userId
                "access-$userId"
            }
            "ttlSeconds" -> 3_600L
            else -> error("Unexpected JWT operation: ${call.method.name}")
        }
    }
    private val verifier = mock(GoogleTokenVerifier::class.java) { call ->
        check(call.method.name == "verify")
        googlePayload
    }
    private val service = AuthService(accounts.jdbc, jwt, verifier, mock(RealtimeSessionPolicy::class.java))

    @Test
    fun `password signup cannot capture a later Google login with the same email`() {
        service.signup(SignupRequest("listener@example.com", "password123", "password123", "Existing user"))
        val originalUser = accounts.users.values.single()
        issuedAccessTokens.clear()
        accounts.refreshSessions.clear()

        val error = assertThrows(ResponseStatusException::class.java) {
            service.googleLogin(GoogleLoginRequest("verified-token"))
        }

        assertThat(error.statusCode).isEqualTo(HttpStatus.CONFLICT)
        assertThat(accounts.users.values).containsExactly(originalUser)
        assertThat(accounts.identities).isEmpty()
        assertThat(issuedAccessTokens).isEmpty()
        assertThat(accounts.refreshSessions).isEmpty()
    }

    @Test
    fun `new Google user gets a new account with no password credential`() {
        googlePayload = verifiedGoogleIdentity("google-owner", "Listener@Example.com")

        val response = service.googleLogin(GoogleLoginRequest("verified-token"))

        val user = accounts.users.getValue("listener@example.com")
        assertThat(response.isNewUser).isTrue()
        assertThat(user.passwordHash).isNull()
        assertThat(accounts.identities["google-owner"]).isEqualTo(user.id)
        assertThat(issuedAccessTokens).containsExactly(user.id)
        assertThat(accounts.refreshSessions).containsExactly(user.id)
    }

    @Test
    fun `existing Google identity logs into its original account even after an email change`() {
        val original = accounts.addGoogleUser("old@example.com", "google-owner")
        val other = accounts.addPasswordUser("listener@example.com")

        val response = service.googleLogin(GoogleLoginRequest("verified-token"))

        assertThat(response.isNewUser).isFalse()
        assertThat(issuedAccessTokens).containsExactly(original.id)
        assertThat(accounts.refreshSessions).containsExactly(original.id)
        assertThat(accounts.users).hasSize(2)
        assertThat(accounts.users["listener@example.com"]).isEqualTo(other)
    }

    @Test
    fun `different Google subjects cannot merge through an equal email`() {
        accounts.addGoogleUser("listener@example.com", "different-google-subject")

        val error = assertThrows(ResponseStatusException::class.java) {
            service.googleLogin(GoogleLoginRequest("verified-token"))
        }

        assertThat(error.statusCode).isEqualTo(HttpStatus.CONFLICT)
        assertThat(accounts.identities).doesNotContainKey("google-owner")
        assertThat(issuedAccessTokens).isEmpty()
        assertThat(accounts.refreshSessions).isEmpty()
    }

    @Test
    fun `password signup winning the insert race does not get a Google identity or tokens`() {
        accounts.beforeUserInsert = { accounts.addPasswordUser("listener@example.com") }

        val error = assertThrows(ResponseStatusException::class.java) {
            service.googleLogin(GoogleLoginRequest("verified-token"))
        }

        assertThat(error.statusCode).isEqualTo(HttpStatus.CONFLICT)
        assertThat(accounts.identities).isEmpty()
        assertThat(issuedAccessTokens).isEmpty()
        assertThat(accounts.refreshSessions).isEmpty()
    }

    @Test
    fun `concurrent signup for the same verified Google subject can reuse only that identity`() {
        var concurrentUser: UUID? = null
        accounts.beforeUserInsert = {
            concurrentUser = accounts.addGoogleUser("listener@example.com", "google-owner").id
        }

        val response = service.googleLogin(GoogleLoginRequest("verified-token"))

        assertThat(response.isNewUser).isFalse()
        assertThat(accounts.users).hasSize(1)
        assertThat(issuedAccessTokens).containsExactly(concurrentUser)
        assertThat(accounts.refreshSessions).containsExactly(concurrentUser)
    }

    @Test
    fun `identity uniqueness conflict never issues a session for the newly inserted user`() {
        accounts.beforeIdentityInsert = {
            accounts.addGoogleUser("another-address@example.com", "google-owner")
        }

        val error = assertThrows(ResponseStatusException::class.java) {
            service.googleLogin(GoogleLoginRequest("verified-token"))
        }

        assertThat(error.statusCode).isEqualTo(HttpStatus.CONFLICT)
        assertThat(issuedAccessTokens).isEmpty()
        assertThat(accounts.refreshSessions).isEmpty()
    }

    @Test
    fun `unverified Google email cannot create an account`() {
        googlePayload.emailVerified = false

        val error = assertThrows(ResponseStatusException::class.java) {
            service.googleLogin(GoogleLoginRequest("unverified-token"))
        }

        assertThat(error.statusCode).isEqualTo(HttpStatus.UNAUTHORIZED)
        assertThat(accounts.users).isEmpty()
        assertThat(accounts.identities).isEmpty()
        assertThat(issuedAccessTokens).isEmpty()
        assertThat(accounts.refreshSessions).isEmpty()
    }

    private fun verifiedGoogleIdentity(subject: String, email: String) = GoogleIdToken.Payload().apply {
        this.subject = subject
        this.email = email
        emailVerified = true
        set("name", "Google listener")
    }
}

/** Models SQL uniqueness outcomes, not the account-linking policy under test. No network or DB. */
private class AuthTables {
    data class User(val id: UUID, val email: String, val passwordHash: String?)

    val users = linkedMapOf<String, User>()
    val identities = linkedMapOf<String, UUID>()
    val refreshSessions = mutableListOf<UUID>()
    var beforeUserInsert: (() -> Unit)? = null
    var beforeIdentityInsert: (() -> Unit)? = null

    fun addPasswordUser(email: String): User =
        User(UUID.randomUUID(), email, "existing-password-hash").also { users[email] = it }

    fun addGoogleUser(email: String, subject: String): User =
        User(UUID.randomUUID(), email, null).also {
            users[email] = it
            identities[subject] = it.id
        }

    val jdbc: JdbcTemplate = mock(JdbcTemplate::class.java) { call ->
        val args = call.arguments
        val sql = (args.firstOrNull() as? String).orEmpty().lowercase().replace(Regex("\\s+"), " ")
        when {
            call.method.name == "query" && sql.contains("from user_identities") ->
                listOfNotNull(identities[args[2] as String])
            call.method.name == "query" && sql.contains("from users where email") ->
                listOfNotNull(users[args[2] as String]?.id)
            call.method.name == "queryForObject" && sql.contains("onboarding_completed") -> false
            call.method.name == "update" && sql.startsWith("insert into users(") -> {
                beforeUserInsert?.also { beforeUserInsert = null }?.invoke()
                val email = args[2] as String
                if (users.containsKey(email)) 0 else {
                    val passwordHash = if (sql.contains("?,?,null,?")) null else args[3] as String
                    users[email] = User(args[1] as UUID, email, passwordHash)
                    1
                }
            }
            call.method.name == "update" && sql.startsWith("insert into user_identities(") -> {
                beforeIdentityInsert?.also { beforeIdentityInsert = null }?.invoke()
                if (identities.putIfAbsent(args[1] as String, args[2] as UUID) == null) 1 else 0
            }
            call.method.name == "update" && sql.startsWith("insert into user_privacy_settings(") -> 1
            call.method.name == "update" && sql.startsWith("insert into refresh_tokens(") -> {
                refreshSessions += args[2] as UUID
                1
            }
            else -> error("Unexpected database operation: ${call.method.name} $sql")
        }
    }
}
