package com.melodybubble.server.nearby

import com.melodybubble.server.realtime.RealtimePublisher
import com.melodybubble.server.safety.ActionRateLimiter
import com.melodybubble.server.taste.TasteMatchService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.springframework.jdbc.core.JdbcTemplate
import java.util.UUID

class NearbyRadiusQueryTest {
    @Test
    fun `snapshot and popular music query use the saved radius`() {
        listOf(500, 1000).forEach { radius ->
            val queries = mutableListOf<List<Int>>()
            val jdbc = mock(JdbcTemplate::class.java) { invocation ->
                when (invocation.method.name) {
                    "queryForObject" -> radius
                    "query" -> {
                        val sql = invocation.arguments[0] as String
                        if (sql.contains("ST_DWithin")) queries += invocation.arguments.filterIsInstance<Int>()
                        emptyList<Any>()
                    }
                    else -> null
                }
            }
            val service = NearbyService(
                jdbc, mock(ActionRateLimiter::class.java), mock(RealtimePublisher::class.java),
                mock(TasteMatchService::class.java), 90, 1000,
            )
            val viewer = UUID.randomUUID()
            assertEquals(radius, service.snapshot(viewer).radiusMeters)
            service.popularTracks(viewer)
            assertEquals(listOf(listOf(radius), listOf(radius)), queries)
        }
    }
}
