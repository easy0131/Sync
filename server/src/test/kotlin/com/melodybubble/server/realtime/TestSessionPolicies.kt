package com.melodybubble.server.realtime

import com.melodybubble.server.auth.AccessTokenRevocationStore
import com.melodybubble.server.auth.JwtSession
import org.mockito.Mockito.mock
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Broker unit-test fixture only. Production always requires the PostgreSQL store. */
fun isolatedSessionPolicy(): RealtimeSessionPolicy {
    val revoked = ConcurrentHashMap.newKeySet<Pair<UUID, String>>()
    val store = mock(AccessTokenRevocationStore::class.java) { call ->
        val session = call.arguments.first() as JwtSession
        val key = session.userId to session.tokenId
        when (call.method.name) {
            "isAllowed" -> key !in revoked
            "revoke" -> { revoked += key; null }
            else -> error("Unexpected revocation store call: ${call.method.name}")
        }
    }
    return RealtimeSessionPolicy(store)
}
