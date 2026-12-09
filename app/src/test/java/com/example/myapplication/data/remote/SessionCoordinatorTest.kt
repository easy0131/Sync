package com.example.myapplication.data.remote

import com.example.myapplication.data.local.SessionStore
import com.example.myapplication.data.local.StoredSession
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.HttpException
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class SessionCoordinatorTest {
    private val original = StoredSession("old-access", "old-refresh")
    private val renewed = response("renewed")

    @Test
    fun logoutTakesTheLatestPairAndInvalidatesFurtherRefreshes() {
        val store = MemoryStore(original)
        val published = mutableListOf<String>()
        val state = SessionCoordinator(store, onRefreshed = published::add)
        val ticket = state.ticket()!!
        assertEquals(renewed, state.refresh(ticket) { renewed })
        assertEquals(StoredSession(renewed.accessToken, renewed.refreshToken), state.clear())
        assertNull(store.load())
        assertEquals(listOf(renewed.accessToken), published)
        assertNull(state.refresh(ticket) { fail("A logged out request must not refresh"); renewed })
    }

    @Test(timeout = 10_000)
    fun logoutDoesNotWaitForNetworkAndALateResponseCannotRestoreTheSession() {
        val store = MemoryStore(original)
        val discarded = mutableListOf<StoredSession>()
        val published = mutableListOf<String>()
        val state = SessionCoordinator(store, onRefreshed = published::add, discardSession = discarded::add)
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val worker = Executors.newSingleThreadExecutor()
        try {
            val ticket = state.ticket()!!
            val result = worker.submit<TokenResponse?> {
                state.refresh(ticket) { entered.countDown(); await(release); renewed }
            }
            await(entered)
            assertEquals(original, state.clear())
            assertNull(store.load())
            release.countDown()
            assertNull(result.get(5, TimeUnit.SECONDS))
            assertNull(store.load())
            assertTrue(published.isEmpty())
            assertEquals(listOf(StoredSession(renewed.accessToken, renewed.refreshToken)), discarded)
        } finally { release.countDown(); worker.shutdownNow() }
    }

    @Test(timeout = 10_000)
    fun startupRestoreAndConcurrent401ResponsesShareOneRotation() {
        val store = MemoryStore(original)
        val state = SessionCoordinator(store)
        val ticket = state.ticket()!!
        val count = AtomicInteger()
        val start = CountDownLatch(1)
        val workers = Executors.newFixedThreadPool(8)
        try {
            val results = (1..12).map {
                workers.submit<TokenResponse?> {
                    await(start)
                    state.refresh(ticket) { token ->
                        assertEquals(original.refreshToken, token)
                        count.incrementAndGet()
                        renewed
                    }
                }
            }
            start.countDown()
            results.forEach { assertEquals(renewed, it.get(5, TimeUnit.SECONDS)) }
            assertEquals(1, count.get())
            assertEquals(StoredSession(renewed.accessToken, renewed.refreshToken), store.load())
        } finally { start.countDown(); workers.shutdownNow() }
    }

    @Test(timeout = 10_000)
    fun anOldSuccessfulRefreshCannotOverwriteANewAccount() = withAccountSwitch(renewed) { state, store, discarded ->
        assertEquals("new-account-access", store.load()?.accessToken)
        assertEquals(listOf(StoredSession(renewed.accessToken, renewed.refreshToken)), discarded)
        assertNull(state.ticketFor(original.accessToken))
    }

    @Test(timeout = 10_000)
    fun anOld401CannotClearANewAccount() = withAccountSwitch(error(401)) { _, store, discarded ->
        assertEquals("new-account-access", store.load()?.accessToken)
        assertTrue(discarded.isEmpty())
    }

    @Test
    fun aLoginResponseArrivingAfterLogoutIsDiscarded() {
        val store = MemoryStore(null)
        val discarded = mutableListOf<StoredSession>()
        val state = SessionCoordinator(store, discardSession = discarded::add)
        val loginVersion = state.version()
        state.clear()
        assertFalse(state.install(loginVersion, renewed))
        assertNull(store.load())
        assertEquals(listOf(StoredSession(renewed.accessToken, renewed.refreshToken)), discarded)
    }

    @Test
    fun temporaryHttpAndNetworkFailuresPreserveCredentials() {
        for (failure in listOf(error(429), error(500), error(503), IOException("offline"))) {
            val store = MemoryStore(original)
            val cleared = mutableListOf<Boolean>()
            val state = SessionCoordinator(store, onCleared = cleared::add)
            assertThrows(failure.javaClass) { state.refresh(state.ticket()!!) { throw failure } }
            assertEquals(original, store.load())
            assertTrue(cleared.isEmpty())
            assertEquals(renewed, state.refresh(state.ticket()!!) { renewed })
        }
    }

    @Test
    fun rejectedCredentialsExpireOnceAndQueuedAttemptsCannotReuseThem() {
        for (code in listOf(401, 403)) {
            val store = MemoryStore(original)
            val cleared = mutableListOf<Boolean>()
            val state = SessionCoordinator(store, onCleared = cleared::add)
            val ticket = state.ticket()!!
            assertThrows(HttpException::class.java) { state.refresh(ticket) { throw error(code) } }
            assertNull(store.load())
            assertEquals(listOf(true), cleared)
            assertNull(state.refresh(ticket) { fail("Already expired"); renewed })
        }
    }

    @Test
    fun anAccessOnlySessionRequiresSignInAfterA401WithoutMakingARefreshRequest() {
        val store = MemoryStore(StoredSession("legacy", null))
        val state = SessionCoordinator(store)
        assertThrows(SessionExpiredException::class.java) {
            state.refresh(state.ticket()!!) { fail("No refresh credential"); renewed }
        }
        assertNull(store.load())
    }

    @Test
    fun malformedRefreshResponsesNeverReplaceTheStoredPair() {
        for (bad in listOf(renewed.copy(accessToken = ""), renewed.copy(refreshToken = null), renewed.copy(refreshToken = ""))) {
            val store = MemoryStore(original)
            val state = SessionCoordinator(store)
            assertThrows(IOException::class.java) { state.refresh(state.ticket()!!) { bad } }
            assertEquals(original, store.load())
        }
    }

    @Test
    fun oldTokensCanAdoptRotationsOnlyWithinTheSameLogin() {
        val state = SessionCoordinator(MemoryStore(original))
        state.refresh(state.ticket()!!) { renewed }
        assertEquals(renewed.accessToken, state.ticketFor(original.accessToken)?.session?.accessToken)
        assertNull(state.ticketFor("unrelated-token"))
        assertTrue(state.install(state.version(), response("new-account")))
        assertNull(state.ticketFor(original.accessToken))
        assertNull(state.ticketFor(renewed.accessToken))
        assertEquals("new-account-access", state.ticketFor("new-account-access")?.session?.accessToken)
    }

    private fun withAccountSwitch(outcome: Any, check: (SessionCoordinator, MemoryStore, List<StoredSession>) -> Unit) {
        val store = MemoryStore(original)
        val discarded = mutableListOf<StoredSession>()
        val state = SessionCoordinator(store, discardSession = discarded::add)
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val worker = Executors.newSingleThreadExecutor()
        try {
            val ticket = state.ticket()!!
            val result = worker.submit<TokenResponse?> {
                state.refresh(ticket) {
                    entered.countDown()
                    await(release)
                    if (outcome is Exception) throw outcome
                    outcome as TokenResponse
                }
            }
            await(entered)
            state.clear()
            assertTrue(state.install(state.version(), response("new-account")))
            release.countDown()
            assertNull(result.get(5, TimeUnit.SECONDS))
            check(state, store, discarded)
        } finally { release.countDown(); worker.shutdownNow() }
    }

    private fun response(prefix: String) = TokenResponse("$prefix-access", "$prefix-refresh", expiresInSeconds = 3_600, onboardingComplete = true)
    private fun error(code: Int) = HttpException(retrofit2.Response.error<Any>(code, "{}".toResponseBody()))
    private fun await(latch: CountDownLatch) { check(latch.await(5, TimeUnit.SECONDS)) }

    private class MemoryStore(initial: StoredSession?) : SessionStore {
        @Volatile private var session = initial
        override fun load() = session
        override fun save(accessToken: String, refreshToken: String?) { session = StoredSession(accessToken, refreshToken) }
        override fun clear() { session = null }
    }
}
