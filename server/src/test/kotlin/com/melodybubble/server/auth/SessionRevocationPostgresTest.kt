package com.melodybubble.server.auth

import com.melodybubble.server.config.SecurityConfig
import com.melodybubble.server.config.WebSocketConfig
import com.melodybubble.server.lounge.SubLoungeTopicAuthorizer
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
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.core.env.MapPropertySource
import org.springframework.core.io.ClassPathResource
import org.springframework.dao.DataAccessResourceFailureException
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import org.springframework.messaging.Message
import org.springframework.messaging.MessageChannel
import org.springframework.messaging.MessagingException
import org.springframework.messaging.simp.SimpMessageHeaderAccessor
import org.springframework.messaging.simp.SimpMessageType
import org.springframework.messaging.simp.config.ChannelRegistration
import org.springframework.messaging.simp.stomp.StompCommand
import org.springframework.messaging.simp.stomp.StompHeaderAccessor
import org.springframework.messaging.support.MessageBuilder
import org.springframework.mock.web.MockServletContext
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.annotation.EnableTransactionManagement
import org.springframework.transaction.support.TransactionTemplate
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.servlet.config.annotation.EnableWebMvc
import java.security.MessageDigest
import java.security.Principal
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** Real PostgreSQL, transaction proxies, REST security chain and STOMP interceptors. */
@EnabledIfEnvironmentVariable(named = "AUTH_RATE_LIMIT_TEST_DB_URL", matches = "jdbc:postgresql://127[.]0[.]0[.]1:[0-9]+/auth_rate_limit_test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SessionRevocationPostgresTest {
    private lateinit var first: AnnotationConfigWebApplicationContext
    private lateinit var second: AnnotationConfigWebApplicationContext
    private lateinit var jdbc: JdbcTemplate
    private lateinit var jwt: JwtService
    private lateinit var store: AccessTokenRevocationStore
    private lateinit var policy: RealtimeSessionPolicy
    private lateinit var auth: AuthService
    private lateinit var mvc: MockMvc
    private lateinit var otherMvc: MockMvc
    private val userId = UUID.randomUUID()
    private val channel = mock(MessageChannel::class.java)

    @BeforeAll
    fun start() {
        first = newContext()
        second = newContext()
        jdbc = first.getBean(JdbcTemplate::class.java)
        jwt = first.getBean(JwtService::class.java)
        store = first.getBean(AccessTokenRevocationStore::class.java)
        policy = first.getBean(RealtimeSessionPolicy::class.java)
        auth = first.getBean(AuthService::class.java)
        mvc = mvc(first)
        otherMvc = mvc(second)
        jdbc.execute("CREATE TABLE IF NOT EXISTS users (id uuid PRIMARY KEY)")
        ResourceDatabasePopulator(ClassPathResource("db/migration/V5__auth_onboarding.sql"))
            .execute(requireNotNull(jdbc.dataSource))
        if (jdbc.queryForObject("SELECT to_regclass('revoked_access_tokens') IS NULL", Boolean::class.java) == true) {
            ResourceDatabasePopulator(ClassPathResource("db/migration/V39__persistent_access_token_revocations.sql"))
                .execute(requireNotNull(jdbc.dataSource))
        }
    }

    @BeforeEach
    fun resetTestSessions() {
        reset(store)
        jdbc.execute("TRUNCATE refresh_tokens, users, revoked_access_tokens")
        jdbc.update("INSERT INTO users(id) VALUES (?)", userId)
    }

    @AfterAll
    fun close() {
        second.close()
        first.close()
    }

    @Test
    fun `HTTP logout blocks the access and refresh tokens on another instance and after restart`() {
        val token = jwt.issue(userId)
        val refresh = seedRefreshToken()
        assertThat(status(mvc, token)).isEqualTo(200)
        assertThat(status(otherMvc, token)).isEqualTo(200)

        logoutOverHttp(token, refresh)

        assertThat(status(mvc, token)).isEqualTo(401)
        assertThat(status(otherMvc, token)).isEqualTo(401)
        second.close()
        second = newContext()
        otherMvc = mvc(second)
        assertThat(status(otherMvc, token)).isEqualTo(401)
        val error = assertThrows<ResponseStatusException> {
            second.getBean(AuthService::class.java).refresh(RefreshRequest(refresh))
        }
        assertThat(error.statusCode).isEqualTo(HttpStatus.UNAUTHORIZED)
        val storedHash = jdbc.queryForObject("SELECT token_hash FROM revoked_access_tokens", String::class.java)
        assertThat(storedHash).matches("[0-9a-f]{64}").isNotEqualTo(token).isNotEqualTo(jwt.parseSession(token)!!.tokenId)
    }

    @Test
    fun `logout on one instance stops an existing STOMP connection on another instance`() {
        val token = jwt.issue(userId)
        val socket = socket(second)
        connect(socket, token)
        val outgoing = brokerMessage()
        assertThat(socket.outbound.preSend(outgoing, channel)).isSameAs(outgoing)

        logoutOverHttp(token, seedRefreshToken())

        assertThrows<MessagingException> { socket.inbound.preSend(frame(StompCommand.SEND, "/app/location/update"), channel) }
        assertThrows<MessagingException> { socket.inbound.preSend(frame(StompCommand.SUBSCRIBE, "/user/queue/chat"), channel) }
        assertThat(socket.outbound.preSend(outgoing, channel)).isNull()
        assertThrows<MessagingException> { connect(socket(second), token) }
    }

    @Test
    fun `logout preserves separate device sessions and other accounts`() {
        val token = jwt.issue(userId)
        val otherDevice = jwt.issue(userId)
        val otherUser = UUID.randomUUID()
        jdbc.update("INSERT INTO users(id) VALUES (?)", otherUser)
        val otherAccount = jwt.issue(otherUser)
        val otherRefresh = seedRefreshToken()

        logoutOverHttp(token, seedRefreshToken())

        assertThat(status(otherMvc, token)).isEqualTo(401)
        assertThat(status(otherMvc, otherDevice)).isEqualTo(200)
        assertThat(status(otherMvc, otherAccount)).isEqualTo(200)
        assertThat(jwt.parse(auth.refresh(RefreshRequest(otherRefresh)).accessToken)).isEqualTo(userId)
    }

    @Test
    fun `account deletion denies existing REST and STOMP credentials on every instance`() {
        val token = jwt.issue(userId)
        val socket = socket(second)
        connect(socket, token)
        auth.deleteAccount(userId)

        assertThat(status(mvc, token)).isEqualTo(401)
        assertThat(status(otherMvc, token)).isEqualTo(401)
        assertThat(socket.outbound.preSend(brokerMessage(), channel)).isNull()
        assertThrows<MessagingException> { socket.inbound.preSend(frame(StompCommand.SEND, "/app/location/update"), channel) }
    }

    @Test
    fun `rollback restores both access and refresh token validity without a stale local denial`() {
        val token = jwt.issue(userId)
        val session = jwt.parseSession(token)!!
        val refresh = seedRefreshToken()
        TransactionTemplate(first.getBean(DataSourceTransactionManager::class.java)).execute { transaction ->
            auth.logout(userId, LogoutRequest(refresh), session)
            assertThat(policy.isAllowed(session)).isFalse()
            transaction.setRollbackOnly()
        }

        assertThat(status(mvc, token)).isEqualTo(200)
        assertThat(status(otherMvc, token)).isEqualTo(200)
        assertThat(requireNotNull(jdbc.queryForObject("SELECT count(*) FROM revoked_access_tokens", Int::class.java))).isZero()
        assertThat(jwt.parse(auth.refresh(RefreshRequest(refresh)).accessToken)).isEqualTo(userId)
    }

    @Test
    fun `a revocation write failure rolls back refresh logout and can be retried`() {
        val token = jwt.issue(userId)
        val session = jwt.parseSession(token)!!
        val refresh = seedRefreshToken()
        doThrow(DataAccessResourceFailureException("Simulated database write failure")).`when`(store).revoke(session)

        assertThrows<DataAccessResourceFailureException> { auth.logout(userId, LogoutRequest(refresh), session) }

        assertThat(requireNotNull(jdbc.queryForObject("SELECT revoked_at IS NULL FROM refresh_tokens", Boolean::class.java))).isTrue()
        assertThat(status(otherMvc, token)).isEqualTo(200)
        reset(store)
        logoutOverHttp(token, refresh)
        assertThat(status(otherMvc, token)).isEqualTo(401)
    }

    @Test
    fun `database lookup failure returns HTTP 503 and blocks STOMP without authenticating or delivering data`() {
        val token = jwt.issue(userId)
        val session = jwt.parseSession(token)!!
        val socket = socket(first)
        connect(socket, token)
        assertThat(status(mvc, token)).isEqualTo(200)
        doThrow(DataAccessResourceFailureException("Simulated database lookup failure")).`when`(store).isAllowed(session)

        val response = mvc.perform(get("/api/v1/session-check").header("Authorization", "Bearer $token")).andReturn().response
        assertThat(response.status).isEqualTo(503)
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store")
        assertThat(response.getHeader("Retry-After")).isEqualTo("5")
        assertThat(response.contentAsString).isEmpty()
        assertThrows<MessagingException> { connect(socket(first), token) }
        assertThrows<MessagingException> { socket.inbound.preSend(frame(StompCommand.SEND, "/app/location/update"), channel) }
        assertThat(socket.outbound.preSend(brokerMessage(), channel)).isNull()

        reset(store)
        assertThat(status(mvc, token)).isEqualTo(200)
        assertThat(socket.outbound.preSend(brokerMessage(), channel)).isNotNull()
    }

    @Test
    fun `cleanup removes old revocations without restoring expired or still revoked access`() {
        val active = jwt.parseSession(jwt.issue(userId))!!
        val old = active.copy(tokenId = "old", expiresAt = Instant.now().minusSeconds(2 * 86_400L))
        val recent = active.copy(tokenId = "recent", expiresAt = Instant.now().minusSeconds(1))
        listOf(active, old, recent).forEach(policy::revoke)

        store.pruneExpired()

        assertThat(requireNotNull(jdbc.queryForObject("SELECT count(*) FROM revoked_access_tokens", Int::class.java))).isEqualTo(2)
        assertThat(policy.isAllowed(active)).isFalse()
        assertThat(policy.isAllowed(old, old.expiresAt.minusSeconds(10))).isFalse()
        assertThat(policy.isAllowed(recent)).isFalse()
        assertThat(policy.isAllowed(jwt.parseSession(jwt.issue(userId))!!)).isTrue()
    }

    @Test
    fun `database clock rejects an expired token even if the application clock is behind`() {
        val expired = JwtSession(userId, "expired", Instant.now().minusSeconds(60), Instant.now().minusSeconds(1))
        assertThat(policy.isAllowed(expired, Instant.now().minusSeconds(10))).isFalse()
    }

    @Test
    fun `repeated revocation preserves the longest expiry and does not affect another account with the same identifier`() {
        val session = jwt.parseSession(jwt.issue(userId))!!
        policy.revoke(session)
        second.getBean(RealtimeSessionPolicy::class.java).revoke(session.copy(expiresAt = session.expiresAt.minusSeconds(30)))
        assertThat(requireNotNull(jdbc.queryForObject("SELECT count(*) FROM revoked_access_tokens", Int::class.java))).isEqualTo(1)
        assertThat(jdbc.queryForObject("SELECT expires_at FROM revoked_access_tokens", Timestamp::class.java)!!.toInstant())
            .isEqualTo(session.expiresAt)
        val otherUser = UUID.randomUUID()
        jdbc.update("INSERT INTO users(id) VALUES (?)", otherUser)
        assertThat(policy.isAllowed(session.copy(userId = otherUser))).isTrue()
        assertThat(policy.isAllowed(session)).isFalse()
    }

    private fun seedRefreshToken(): String {
        val raw = UUID.randomUUID().toString()
        val hash = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray()).joinToString("") { "%02x".format(it) }
        jdbc.update(
            "INSERT INTO refresh_tokens(id,user_id,token_hash,expires_at) VALUES (?,?,?,?)",
            UUID.randomUUID(), userId, hash, Timestamp.from(Instant.now().plusSeconds(600)),
        )
        return raw
    }

    private fun logoutOverHttp(token: String, refresh: String) {
        val response = mvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer $token")
            .contentType(MediaType.APPLICATION_JSON).content("""{"refreshToken":"$refresh"}""")).andReturn().response
        assertThat(response.status).isEqualTo(200)
    }

    private fun status(client: MockMvc, token: String) = client.perform(
        get("/api/v1/session-check").header("Authorization", "Bearer $token"),
    ).andReturn().response.status

    private fun newContext() = AnnotationConfigWebApplicationContext().apply {
        servletContext = MockServletContext()
        environment.propertySources.addFirst(MapPropertySource("test-secrets", mapOf(
            "app.ops.username" to "test-ops", "app.ops.password" to "local-session-test-ops-password",
        )))
        register(TestDatabase::class.java)
        refresh()
    }

    private fun mvc(context: AnnotationConfigWebApplicationContext) = MockMvcBuilders.webAppContextSetup(context)
        .apply<DefaultMockMvcBuilder>(springSecurity()).build()

    private fun socket(context: AnnotationConfigWebApplicationContext): SocketChecks {
        val config = WebSocketConfig(context.getBean(JwtService::class.java), context.getBean(RealtimeSessionPolicy::class.java),
            mock(SubLoungeTopicAuthorizer::class.java), false, "localhost", 61613, "guest", "guest", "/")
        return SocketChecks(TestChannels().also(config::configureClientInboundChannel).registered().single(),
            TestChannels().also(config::configureClientOutboundChannel).registered().single())
    }

    private fun connect(socket: SocketChecks, token: String) {
        socket.inbound.preSend(frame(StompCommand.CONNECT, authorization = "Bearer $token"), channel)
    }

    private fun frame(command: StompCommand, destination: String? = null, authorization: String? = null): Message<ByteArray> {
        val headers = StompHeaderAccessor.create(command).apply {
            sessionId = "db-session"
            if (command != StompCommand.CONNECT) user = Principal { userId.toString() }
            destination?.let { this.destination = it }
            authorization?.let { setNativeHeader("Authorization", it) }
            setLeaveMutable(true)
        }
        return MessageBuilder.createMessage(byteArrayOf(), headers.messageHeaders)
    }

    private fun brokerMessage(): Message<ByteArray> = MessageBuilder.createMessage(byteArrayOf(1),
        SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE).apply {
            sessionId = "db-session"
            destination = "/queue/chat-userdb-session"
        }.messageHeaders)

    private data class SocketChecks(val inbound: org.springframework.messaging.support.ChannelInterceptor,
        val outbound: org.springframework.messaging.support.ChannelInterceptor)

    private class TestChannels : ChannelRegistration() { fun registered() = getInterceptors() }

    @RestController
    class TestEndpoint {
        @GetMapping("/api/v1/session-check") fun check(principal: Principal) = principal.name
    }

    @Configuration
    @EnableTransactionManagement
    @EnableWebSecurity
    @EnableWebMvc
    @Import(SecurityConfig::class, AuthController::class, TestEndpoint::class)
    class TestDatabase {
        @Bean fun dataSource() = DriverManagerDataSource(System.getenv("AUTH_RATE_LIMIT_TEST_DB_URL"), "postgres", "local-rate-limit-test-only")
        @Bean fun jdbc(dataSource: DriverManagerDataSource) = JdbcTemplate(dataSource)
        @Bean fun transactionManager(dataSource: DriverManagerDataSource) = DataSourceTransactionManager(dataSource)
        @Bean fun jwt() = JwtService("local-revocation-test-key-at-least-32-bytes", 60)
        @Bean fun revocations(jdbc: JdbcTemplate) = spy(AccessTokenRevocationStore(jdbc))
        @Bean fun policy(store: AccessTokenRevocationStore) = RealtimeSessionPolicy(store)
        @Bean fun rateLimiter() = mock(AuthRateLimiter::class.java)
        @Bean fun clientAddresses() = mock(AuthClientAddressResolver::class.java)
        @Bean fun auth(jdbc: JdbcTemplate, jwt: JwtService, policy: RealtimeSessionPolicy) =
            AuthService(jdbc, jwt, mock(GoogleTokenVerifier::class.java), policy)
    }
}
