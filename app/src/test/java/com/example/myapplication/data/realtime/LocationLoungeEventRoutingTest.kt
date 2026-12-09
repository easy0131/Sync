package com.example.myapplication.data.realtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationLoungeEventRoutingTest {
    private val router = RealtimeEventRouter()

    @Test
    fun publicLoungeSignalsRequestRefreshWithoutBecomingPrivateChatEvents() {
        for (type in listOf(
            "CHAT_ROOM_CREATED", "CHAT_MESSAGE_CREATED", "CHAT_ROOM_UPDATED", "CHAT_ROOM_MEMBER_JOINED",
            "RECOMMENDATION_CARD_CREATED", "RECOMMENDATION_CARD_DELETED", "LOUNGE_RADIUS_CHANGED",
        )) {
            val event = router.route(RealtimeDestinations.LOCATION_LOUNGES, envelope(type, """{"refreshRequired":true}"""))
            assertTrue("$type must stay on the public lounge refresh path", event is RealtimeEvent.LocationLoungeUpdated)
            assertEquals(type, event.type)
            val payload = (event as RealtimeEvent.LocationLoungeUpdated).envelope.payload.asJsonObject
            assertEquals(setOf("refreshRequired"), payload.keySet())
        }
    }

    @Test
    fun privateChatMessagesKeepTheirTypedContents() {
        val event = router.route(RealtimeDestinations.CHAT, envelope("CHAT_MESSAGE_CREATED", """{
            "messageId":"private-message","roomId":"private-room","content":"Only for this user"
        }""".trimIndent()))
        assertTrue(event is RealtimeEvent.ChatMessageCreated)
        val payload = (event as RealtimeEvent.ChatMessageCreated).envelope.payload
        assertEquals("private-room", payload.roomId)
        assertEquals("Only for this user", payload.content)
    }

    @Test
    fun membershipProtectedSubLoungeEventsKeepTheirFeatureRoute() {
        val destination = RealtimeDestinations.subLounge("11111111-1111-4111-8111-111111111111")
        val event = router.route(destination, envelope("RECOMMENDATION_CARD_CREATED", """{"id":"private-card"}"""))
        assertTrue(event is RealtimeEvent.SubLoungeUpdated)
        assertEquals(destination, event.destination)
    }

    @Test
    fun publicDestinationStillRequiresAValidEnvelope() {
        val event = router.route(RealtimeDestinations.LOCATION_LOUNGES, """{"type":"CHAT_ROOM_CREATED"}""")
        assertTrue(event is RealtimeEvent.ParsingError)
    }

    private fun envelope(type: String, payload: String) = """{
        "eventId":"event-1","type":"$type","version":1,
        "timestamp":"2026-12-09T09:00:00Z","payload":$payload
    }""".trimIndent()
}
