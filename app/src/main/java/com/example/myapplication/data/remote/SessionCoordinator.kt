package com.example.myapplication.data.remote

import com.example.myapplication.data.local.SessionStore
import com.example.myapplication.data.local.StoredSession
import retrofit2.HttpException
import java.io.IOException

internal data class SessionTicket(val generation: Long, val session: StoredSession)
internal class SessionExpiredException : IOException("Session no longer has a refresh credential")

/** Serializes refreshes without holding the state lock during network calls or blocking logout. */
internal class SessionCoordinator(
    private val store: SessionStore,
    private val onRefreshed: (String) -> Unit = {},
    private val onCleared: (expired: Boolean) -> Unit = {},
    private val discardSession: (StoredSession) -> Unit = {},
) {
    private val stateLock = Any()
    private val refreshLock = Any()
    private var generation = 0L
    private var lastResponse: TokenResponse? = null
    private val knownAccessTokens = linkedSetOf<String>().apply { store.load()?.let { add(it.accessToken) } }

    fun version(): Long = synchronized(stateLock) { generation }
    fun current(): StoredSession? = synchronized(stateLock) { store.load() }
    fun ticket(): SessionTicket? = synchronized(stateLock) { store.load()?.let { SessionTicket(generation, it) } }

    fun ticketFor(accessToken: String): SessionTicket? = synchronized(stateLock) {
        if (accessToken !in knownAccessTokens) return@synchronized null
        store.load()?.let { SessionTicket(generation, it) }
    }

    fun install(expectedVersion: Long, response: TokenResponse): Boolean {
        require(!response.accessToken.isNullOrBlank()) { "Missing access token" }
        val accepted = synchronized(stateLock) {
            if (generation != expectedVersion) return@synchronized false
            store.save(response.accessToken, response.refreshToken)
            generation++
            lastResponse = response
            knownAccessTokens.clear()
            remember(response.accessToken)
            true
        }
        if (!accepted) discardSession(StoredSession(response.accessToken, response.refreshToken))
        return accepted
    }

    fun clear(expired: Boolean = false): StoredSession? = synchronized(stateLock) {
        val previous = store.load()
        generation++ // Also invalidate a sign-in still in flight when storage is already empty.
        store.clear()
        lastResponse = null
        knownAccessTokens.clear()
        onCleared(expired)
        previous
    }

    fun refresh(
        ticket: SessionTicket,
        discard: (StoredSession) -> Unit = discardSession,
        fetch: (String) -> TokenResponse,
    ): TokenResponse? {
        return synchronized(refreshLock) {
            val current = synchronized(stateLock) {
                if (generation != ticket.generation) return null
                val stored = store.load() ?: return null
                if (stored != ticket.session) return lastResponse?.takeIf { it.accessToken == stored.accessToken }
                stored
            }
            val response = try {
                val refreshToken = current.refreshToken ?: throw SessionExpiredException()
                fetch(refreshToken).also {
                    if (it.accessToken.isNullOrBlank() || it.refreshToken.isNullOrBlank()) {
                        throw IOException("Invalid session refresh response")
                    }
                }
            } catch (error: Exception) {
                synchronized(stateLock) {
                    if (generation != ticket.generation || store.load() != current) return null
                    if (error is SessionExpiredException || (error is HttpException && error.code() in setOf(401, 403))) {
                        clear(expired = true)
                    }
                }
                throw error
            }
            val accepted = synchronized(stateLock) {
                if (generation != ticket.generation || store.load() != current) return@synchronized false
                store.save(response.accessToken, response.refreshToken)
                lastResponse = response
                remember(response.accessToken)
                // Synchronous listeners are ordered with clear(); queued UI work must still check current().
                onRefreshed(response.accessToken)
                true
            }
            if (!accepted) {
                discard(StoredSession(response.accessToken, response.refreshToken))
                return null
            }
            response
        }
    }

    private fun remember(token: String) {
        knownAccessTokens += token
        // Only short-lived requests from this login may adopt a newer token; never another account's.
        while (knownAccessTokens.size > 16) knownAccessTokens.remove(knownAccessTokens.first())
    }
}
