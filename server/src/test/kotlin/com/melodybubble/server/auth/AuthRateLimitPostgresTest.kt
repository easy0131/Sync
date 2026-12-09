package com.melodybubble.server.auth

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import org.springframework.transaction.annotation.EnableTransactionManagement
import org.springframework.transaction.support.TransactionTemplate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Only a disposable, loopback test database is accepted; never an application database. */
@EnabledIfEnvironmentVariable(named = "AUTH_RATE_LIMIT_TEST_DB_URL", matches = "jdbc:postgresql://127[.]0[.]0[.]1:[0-9]+/auth_rate_limit_test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AuthRateLimitPostgresTest {
    private lateinit var context: AnnotationConfigApplicationContext
    private lateinit var jdbc: JdbcTemplate
    private lateinit var store: AuthRateLimitStore
    private val subject = "a".repeat(64)

    @BeforeAll
    fun start() {
        context = AnnotationConfigApplicationContext(TestDatabase::class.java)
        jdbc = context.getBean(JdbcTemplate::class.java)
        store = context.getBean(AuthRateLimitStore::class.java)
        val exists = jdbc.queryForObject("SELECT to_regclass('auth_request_rate_limits') IS NOT NULL", Boolean::class.java) == true
        if (!exists) ResourceDatabasePopulator(ClassPathResource("db/migration/V38__auth_request_rate_limits.sql")).execute(requireNotNull(jdbc.dataSource))
    }

    @BeforeEach
    fun clearTestCounters() = jdbc.execute("TRUNCATE auth_request_rate_limits")

    @AfterAll
    fun close() = context.close()

    @Test
    fun `concurrent requests consume a single shared database quota atomically`() {
        val workers = Executors.newFixedThreadPool(8)
        val start = CountDownLatch(1)
        try {
            val attempts = (1..40).map {
                workers.submit<Boolean> {
                    start.await()
                    store.consume(AuthRateAction.LOGIN, subject, AuthRatePolicy(7, 60)).allowed
                }
            }
            start.countDown()
            assertThat(attempts.count { it.get(20, TimeUnit.SECONDS) }).isEqualTo(7)
            assertThat(requireNotNull(jdbc.queryForObject("SELECT request_count FROM auth_request_rate_limits", Int::class.java))).isEqualTo(8)
        } finally {
            workers.shutdownNow()
        }
    }

    @Test
    fun `failed surrounding authentication transaction cannot roll back an attempt`() {
        val outer = TransactionTemplate(context.getBean(DataSourceTransactionManager::class.java))
        outer.execute { status ->
            store.consume(AuthRateAction.LOGIN, subject, AuthRatePolicy(1, 60))
            status.setRollbackOnly()
        }
        assertThat(store.consume(AuthRateAction.LOGIN, subject, AuthRatePolicy(1, 60)).allowed).isFalse()
    }

    @Test
    fun `denied requests do not extend the wait and a fresh store cannot bypass the limit`() {
        val policy = AuthRatePolicy(1, 60)
        assertThat(store.consume(AuthRateAction.SIGNUP, subject, policy).allowed).isTrue()
        val resetAt = jdbc.queryForObject("SELECT reset_at FROM auth_request_rate_limits", java.sql.Timestamp::class.java)
        val freshStore = AuthRateLimitStore(JdbcTemplate(requireNotNull(jdbc.dataSource)))
        repeat(3) {
            val decision = freshStore.consume(AuthRateAction.SIGNUP, subject, policy)
            assertThat(decision.allowed).isFalse()
            assertThat(decision.retryAfterSeconds).isBetween(1, 60)
        }
        assertThat(jdbc.queryForObject("SELECT reset_at FROM auth_request_rate_limits", java.sql.Timestamp::class.java)).isEqualTo(resetAt)
    }

    @Test
    fun `expired windows accept new requests without a server restart`() {
        val policy = AuthRatePolicy(1, 60)
        store.consume(AuthRateAction.LOGIN, subject, policy)
        jdbc.update("UPDATE auth_request_rate_limits SET reset_at=statement_timestamp()-interval '1 second'")
        val next = store.consume(AuthRateAction.LOGIN, subject, policy)
        assertThat(next.allowed).isTrue()
        assertThat(next.retryAfterSeconds).isBetween(1, 60)
        assertThat(requireNotNull(jdbc.queryForObject("SELECT request_count FROM auth_request_rate_limits", Int::class.java))).isEqualTo(1)
    }

    @Test
    fun `cleanup removes old counters while preserving current limits`() {
        store.consume(AuthRateAction.LOGIN, subject, AuthRatePolicy(1, 60))
        jdbc.update("UPDATE auth_request_rate_limits SET reset_at=statement_timestamp()-interval '2 days'")
        store.consume(AuthRateAction.LOGIN, "b".repeat(64), AuthRatePolicy(1, 60))
        store.pruneExpired()
        assertThat(jdbc.queryForList("SELECT subject_hash FROM auth_request_rate_limits", String::class.java)).containsExactly("b".repeat(64))
    }

    @Configuration
    @EnableTransactionManagement
    class TestDatabase {
        @Bean fun dataSource() = DriverManagerDataSource(System.getenv("AUTH_RATE_LIMIT_TEST_DB_URL"), "postgres", "local-rate-limit-test-only")
        @Bean fun jdbc(dataSource: DriverManagerDataSource) = JdbcTemplate(dataSource)
        @Bean fun transactionManager(dataSource: DriverManagerDataSource) = DataSourceTransactionManager(dataSource)
        @Bean fun store(jdbc: JdbcTemplate) = AuthRateLimitStore(jdbc)
    }
}
