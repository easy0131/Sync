package com.melodybubble.server.auth

import com.melodybubble.server.realtime.RealtimeSessionPolicy
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.mock
import org.mockito.Mockito.reset
import org.mockito.Mockito.spy
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.io.ClassPathResource
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import org.springframework.transaction.annotation.EnableTransactionManagement
import org.springframework.web.server.ResponseStatusException
import java.security.MessageDigest
import java.sql.Timestamp
import java.time.Instant
import java.util.Properties
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Uses the same explicitly disposable, loopback database as the rate-limit integration checks. */
@EnabledIfEnvironmentVariable(named = "AUTH_RATE_LIMIT_TEST_DB_URL", matches = "jdbc:postgresql://127[.]0[.]0[.]1:[0-9]+/auth_rate_limit_test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AuthRefreshPostgresTest {
    private lateinit var context: AnnotationConfigApplicationContext
    private lateinit var secondContext: AnnotationConfigApplicationContext
    private lateinit var jdbc: JdbcTemplate
    private lateinit var service: AuthService
    private lateinit var secondService: AuthService
    private lateinit var jwt: JwtService
    private val userId = UUID.randomUUID()

    @BeforeAll
    fun start() {
        context = AnnotationConfigApplicationContext(TestDatabase::class.java)
        secondContext = AnnotationConfigApplicationContext(TestDatabase::class.java)
        jdbc = context.getBean(JdbcTemplate::class.java)
        service = context.getBean(AuthService::class.java)
        secondService = secondContext.getBean(AuthService::class.java)
        jwt = context.getBean(JwtService::class.java)
        // Only the user columns needed by refresh are required; the token schema is the real migration.
        jdbc.execute("CREATE TABLE IF NOT EXISTS users (id uuid PRIMARY KEY)")
        ResourceDatabasePopulator(ClassPathResource("db/migration/V5__auth_onboarding.sql"))
            .execute(requireNotNull(jdbc.dataSource))
    }

    @BeforeEach
    fun resetTestSessions() {
        reset(jwt)
        jdbc.execute("TRUNCATE refresh_tokens, users")
        jdbc.update("INSERT INTO users(id, onboarding_completed) VALUES (?, true)", userId)
    }

    @AfterAll
    fun close() {
        secondContext.close()
        context.close()
    }

    @Test
    fun `rotation preserves the account and only the replacement token can be used again`() {
        val original = seedToken()
        val result = service.refresh(RefreshRequest(original))

        assertThat(jwt.parse(result.accessToken)).isEqualTo(userId)
        assertThat(result.refreshToken).isNotEqualTo(original)
        assertThat(result.onboardingComplete).isTrue()
        assertThat(result.isNewUser).isFalse()
        assertThat(result.expiresInSeconds).isEqualTo(3_600)
        assertThat(isRevoked(original)).isTrue()
        assertThat(isRevoked(result.refreshToken)).isFalse()
        assertThat(tokenCount()).isEqualTo(2)
        val storedHash = jdbc.queryForObject(
            "SELECT token_hash FROM refresh_tokens WHERE revoked_at IS NULL", String::class.java,
        )
        assertThat(storedHash).isEqualTo(hash(result.refreshToken))
        val expiresAt = requireNotNull(jdbc.queryForObject(
            "SELECT expires_at FROM refresh_tokens WHERE revoked_at IS NULL", Timestamp::class.java,
        )).toInstant()
        assertThat(expiresAt).isBetween(Instant.now().plusSeconds(29 * 86_400L), Instant.now().plusSeconds(31 * 86_400L))

        assertUnauthorized(original)
        assertThat(tokenCount()).isEqualTo(2)
        val next = secondService.refresh(RefreshRequest(result.refreshToken))
        assertThat(jwt.parse(next.accessToken)).isEqualTo(userId)
        assertThat(isRevoked(result.refreshToken)).isTrue()
        assertThat(activeTokenCount()).isEqualTo(1)
    }

    @Test
    fun `overlapping requests through separate service instances produce exactly one successor`() {
        val original = seedToken()
        val requestCount = 12
        val workers = Executors.newFixedThreadPool(requestCount)
        val start = CountDownLatch(1)
        try {
            val results = requireNotNull(jdbc.dataSource).connection.use { blocker ->
                blocker.autoCommit = false
                blocker.prepareStatement("SELECT id FROM refresh_tokens WHERE token_hash=? FOR UPDATE").use { statement ->
                    statement.setString(1, hash(original))
                    statement.executeQuery().use { assertThat(it.next()).isTrue() }
                }
                val attempts = (0 until requestCount).map { index ->
                    workers.submit<Result<TokenResponse>> {
                        check(start.await(10, TimeUnit.SECONDS))
                        runCatching {
                            val instance = if (index % 2 == 0) service else secondService
                            instance.refresh(RefreshRequest(original))
                        }
                    }
                }
                start.countDown()
                try {
                    // Force all requests to overlap at the database, rather than rely on thread timing.
                    awaitBlockedRequests(requestCount)
                } finally {
                    blocker.rollback()
                }
                attempts.map { it.get(20, TimeUnit.SECONDS) }
            }
            assertThat(results.count { it.isSuccess }).isEqualTo(1)
            results.filter { it.isFailure }.forEach { result ->
                val error = result.exceptionOrNull()
                assertThat(error).isInstanceOf(ResponseStatusException::class.java)
                assertThat((error as ResponseStatusException).statusCode).isEqualTo(HttpStatus.UNAUTHORIZED)
            }
            assertThat(tokenCount()).isEqualTo(2)
            assertThat(activeTokenCount()).isEqualTo(1)
            val winner = results.single { it.isSuccess }.getOrThrow()
            assertThat(isRevoked(original)).isTrue()
            assertThat(isRevoked(winner.refreshToken)).isFalse()
            assertThat(jwt.parse(winner.accessToken)).isEqualTo(userId)
        } finally {
            start.countDown()
            workers.shutdownNow()
            check(workers.awaitTermination(20, TimeUnit.SECONDS))
        }
    }

    @Test
    fun `failed token issuance rolls back consumption and replacement insertion together`() {
        val original = seedToken()
        doThrow(IllegalStateException("Test signing failure")).`when`(jwt).issue(userId)

        assertThrows<IllegalStateException> { service.refresh(RefreshRequest(original)) }

        assertThat(isRevoked(original)).isFalse()
        assertThat(tokenCount()).isEqualTo(1)
        reset(jwt)
        val retried = service.refresh(RefreshRequest(original))
        assertThat(jwt.parse(retried.accessToken)).isEqualTo(userId)
        assertThat(tokenCount()).isEqualTo(2)
        assertThat(activeTokenCount()).isEqualTo(1)
    }

    @Test
    fun `expired token cannot create or revoke a session`() {
        val expired = seedToken(expiresAt = Instant.now().minusSeconds(1))
        assertUnauthorized(expired)
        assertThat(isRevoked(expired)).isFalse()
        assertThat(tokenCount()).isEqualTo(1)
    }

    @Test
    fun `logged out token cannot be refreshed`() {
        val original = seedToken()
        service.logout(userId, LogoutRequest(original), null)
        val revokedAt = jdbc.queryForObject("SELECT revoked_at FROM refresh_tokens", Timestamp::class.java)
        assertUnauthorized(original)
        assertThat(jdbc.queryForObject("SELECT revoked_at FROM refresh_tokens", Timestamp::class.java)).isEqualTo(revokedAt)
        assertThat(tokenCount()).isEqualTo(1)
    }

    @Test
    fun `unknown empty and modified tokens cannot consume an existing session`() {
        val original = seedToken()
        listOf("", "unknown-token", "$original ", original.dropLast(1)).forEach(::assertUnauthorized)
        assertThat(isRevoked(original)).isFalse()
        assertThat(tokenCount()).isEqualTo(1)
    }

    @Test
    fun `rotating one token leaves other devices and other accounts usable`() {
        val original = seedToken()
        val otherDevice = seedToken()
        val otherUserId = UUID.randomUUID()
        jdbc.update("INSERT INTO users(id) VALUES (?)", otherUserId)
        val otherAccount = seedToken(owner = otherUserId)

        service.refresh(RefreshRequest(original))

        assertThat(isRevoked(otherDevice)).isFalse()
        assertThat(isRevoked(otherAccount)).isFalse()
        assertThat(jwt.parse(service.refresh(RefreshRequest(otherDevice)).accessToken)).isEqualTo(userId)
        assertThat(jwt.parse(service.refresh(RefreshRequest(otherAccount)).accessToken)).isEqualTo(otherUserId)
        assertThat(activeTokenCount()).isEqualTo(3)
    }

    private fun seedToken(owner: UUID = userId, expiresAt: Instant = Instant.now().plusSeconds(3_600)): String {
        val raw = "${UUID.randomUUID()}.${UUID.randomUUID()}"
        jdbc.update(
            "INSERT INTO refresh_tokens(id,user_id,token_hash,expires_at) VALUES (?,?,?,?)",
            UUID.randomUUID(), owner, hash(raw), Timestamp.from(expiresAt),
        )
        return raw
    }

    private fun assertUnauthorized(token: String) {
        val error = assertThrows<ResponseStatusException> { service.refresh(RefreshRequest(token)) }
        assertThat(error.statusCode).isEqualTo(HttpStatus.UNAUTHORIZED)
    }

    private fun isRevoked(token: String) = jdbc.queryForObject(
        "SELECT revoked_at IS NOT NULL FROM refresh_tokens WHERE token_hash=?", Boolean::class.java, hash(token),
    ) == true

    private fun tokenCount() = jdbc.queryForObject("SELECT count(*) FROM refresh_tokens", Int::class.java)!!
    private fun activeTokenCount() = jdbc.queryForObject(
        "SELECT count(*) FROM refresh_tokens WHERE revoked_at IS NULL AND expires_at>now()", Int::class.java,
    )!!

    private fun hash(token: String) = MessageDigest.getInstance("SHA-256")
        .digest(token.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    private fun awaitBlockedRequests(expected: Int) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        var blocked = 0
        while (System.nanoTime() < deadline) {
            blocked = jdbc.queryForObject(
                """SELECT count(*) FROM pg_stat_activity
                   WHERE datname=current_database() AND application_name='sync-refresh-test'
                     AND cardinality(pg_blocking_pids(pid))>0""", Int::class.java,
            )!!
            if (blocked == expected) return
            Thread.sleep(25)
        }
        assertThat(blocked).describedAs("requests waiting on the same token row").isEqualTo(expected)
    }

    @Configuration
    @EnableTransactionManagement
    class TestDatabase {
        @Bean fun dataSource() = DriverManagerDataSource(
            System.getenv("AUTH_RATE_LIMIT_TEST_DB_URL"), "postgres", "local-rate-limit-test-only",
        ).apply {
            setConnectionProperties(Properties().apply {
                setProperty("ApplicationName", "sync-refresh-test")
                setProperty("options", "-c statement_timeout=15000 -c lock_timeout=12000")
            })
        }
        @Bean fun jdbc(dataSource: DriverManagerDataSource) = JdbcTemplate(dataSource)
        @Bean fun transactionManager(dataSource: DriverManagerDataSource) = DataSourceTransactionManager(dataSource)
        @Bean fun jwt() = spy(JwtService("local-refresh-test-signing-key-at-least-32-bytes", 60))
        @Bean fun auth(jdbc: JdbcTemplate, jwt: JwtService) = AuthService(
            jdbc, jwt, mock(GoogleTokenVerifier::class.java), mock(RealtimeSessionPolicy::class.java),
        )
    }
}
