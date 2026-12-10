package com.melodybubble.server.nearby

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.web.server.ResponseStatusException
import java.security.Principal
import java.util.UUID

class DiscoveryRadiusSettingsTest {
    private val userId = UUID.randomUUID()
    private val principal = Principal { userId.toString() }
    private var savedRadius = 500
    private var writes = 0
    private val jdbc = mock(JdbcTemplate::class.java) { invocation ->
        when (invocation.method.name) {
            "update" -> {
                val sql = invocation.arguments[0] as String
                assertTrue(sql.startsWith("update user_privacy_settings set discovery_radius_meters=?"))
                assertFalse(sql.contains("discoverability_scope="))
                assertFalse(sql.contains("music_visibility="))
                savedRadius = invocation.arguments[1] as Int
                assertEquals(userId, invocation.arguments[2])
                writes++
                1
            }
            "query" -> listOf(PresenceSettings("MUTUALS", "HIDDEN", savedRadius, false))
            else -> null
        }
    }
    private val nearby = mock(NearbyService::class.java).also {
        `when`(it.effectiveMaxRadiusMeters).thenReturn(1000)
    }
    private val controller = PresenceSettingsController(jdbc, nearby)

    @Test
    fun `expanding and restoring radius preserve all sharing preferences`() {
        assertEquals(PresenceSettings("MUTUALS", "HIDDEN", 1000, false), controller.updateRadius(principal, DiscoveryRadiusUpdate(1000)))
        assertEquals(PresenceSettings("MUTUALS", "HIDDEN", 500, false), controller.updateRadius(principal, DiscoveryRadiusUpdate(500)))
        assertEquals(2, writes)
    }

    @Test
    fun `invalid radius is rejected before any write`() {
        listOf(0, 20, 501, 1001, 5000).forEach { radius ->
            val error = assertThrows(ResponseStatusException::class.java) {
                controller.updateRadius(principal, DiscoveryRadiusUpdate(radius))
            }
            assertEquals(400, error.statusCode.value())
        }
        assertEquals(0, writes)
        assertEquals(500, savedRadius)
    }
}
