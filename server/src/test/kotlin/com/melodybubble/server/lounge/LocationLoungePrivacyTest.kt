package com.melodybubble.server.lounge

import com.melodybubble.server.realtime.RealtimeEnvelope
import com.melodybubble.server.realtime.RealtimeEventTypes
import com.melodybubble.server.realtime.RealtimePublisher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockito.Mockito.mock
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.messaging.Message
import org.springframework.messaging.MessageChannel
import org.springframework.messaging.simp.SimpMessageHeaderAccessor
import org.springframework.messaging.simp.SimpMessagingTemplate
import org.springframework.web.server.ResponseStatusException
import java.time.Instant
import java.util.UUID

class LocationLoungePrivacyTest {
    private val data = LoungeData()
    private val broadcasts = mutableListOf<Message<*>>()
    private val channel = object : MessageChannel {
        override fun send(message: Message<*>): Boolean = broadcasts.add(message)
        override fun send(message: Message<*>, timeout: Long): Boolean = send(message)
    }
    private val service = LocationLoungeService(data.jdbc, RealtimePublisher(SimpMessagingTemplate(channel)))

    @Test
    fun `creating a card returns its contents only to the authorized requester`() {
        val response = service.addCard(data.userId, data.roomId, CreateLoungeCardRequest(
            data.card.clientCardId.toString(), data.card.trackTitle, data.card.artistName, data.card.message,
        ))
        assertThat(response).isEqualTo(data.card)
        assertRefreshSignal(RealtimeEventTypes.RECOMMENDATION_CARD_CREATED)
    }

    @Test
    fun `sending a chat message never broadcasts its body or sender`() {
        val response = service.sendMessage(data.userId, data.roomId, SendLoungeChatMessageRequest(UUID.randomUUID(), data.message.content))
        assertThat(response).isEqualTo(data.message)
        assertRefreshSignal(RealtimeEventTypes.CHAT_MESSAGE_CREATED)
    }

    @Test
    fun `room creation does not broadcast the owner title or personalized permissions`() {
        val response = service.createChatRoom(data.userId, data.loungeId, CreateLoungeChatRoomRequest(data.room.title))
        assertThat(response).isEqualTo(data.room)
        assertRefreshSignal(RealtimeEventTypes.CHAT_ROOM_CREATED)
    }

    @Test
    fun `joining a room does not expose the participant identity`() {
        service.joinChatRoom(data.userId, data.roomId)
        assertRefreshSignal(RealtimeEventTypes.CHAT_ROOM_MEMBER_JOINED)
    }

    @Test
    fun `leaving a room does not expose the participant identity`() {
        service.leaveChatRoom(data.userId, data.roomId)
        assertRefreshSignal(RealtimeEventTypes.CHAT_ROOM_MEMBER_LEFT)
    }

    @Test
    fun `deleting a card does not disclose room or card identifiers`() {
        service.deleteCard(data.userId, data.card.id)
        assertRefreshSignal(RealtimeEventTypes.RECOMMENDATION_CARD_DELETED)
    }

    @ParameterizedTest
    @CsvSource("false,true", "true,false")
    fun `restoring a room cannot bypass location or membership checks`(inside: Boolean, joined: Boolean) {
        data.inside = inside
        data.joined = joined
        val error = assertThrows(ResponseStatusException::class.java) { service.activeChatRoom(data.userId) }
        assertThat(error.statusCode).isEqualTo(HttpStatus.FORBIDDEN)
        assertThat(data.privateReads).isZero()
    }

    @Test
    fun `an authorized member can restore and fetch the full private contents`() {
        assertThat(service.activeChatRoom(data.userId)).isEqualTo(ActiveLocationLoungeRoom(data.room, listOf(data.card)))
        assertThat(service.cards(data.userId, data.roomId)).containsExactly(data.card)
        assertThat(service.messages(data.userId, data.roomId)).containsExactly(data.message)
        assertThat(broadcasts).isEmpty()
    }

    @Test
    fun `no active room returns no private data`() {
        data.hasActiveRoom = false
        assertThat(service.activeChatRoom(data.userId)).isNull()
        assertThat(data.privateReads).isZero()
    }

    @ParameterizedTest
    @CsvSource("false,true", "true,false")
    fun `refresh requests cannot read cards or messages without access`(inside: Boolean, joined: Boolean) {
        data.inside = inside
        data.joined = joined
        val cardsError = assertThrows(ResponseStatusException::class.java) { service.cards(data.userId, data.roomId) }
        val messagesError = assertThrows(ResponseStatusException::class.java) { service.messages(data.userId, data.roomId) }
        assertThat(cardsError.statusCode).isEqualTo(HttpStatus.FORBIDDEN)
        assertThat(messagesError.statusCode).isEqualTo(HttpStatus.FORBIDDEN)
        assertThat(data.privateReads).isZero()
        assertThat(broadcasts).isEmpty()
    }

    private fun assertRefreshSignal(type: String) {
        assertThat(broadcasts).hasSize(1)
        val message = broadcasts.single()
        assertThat(SimpMessageHeaderAccessor.getDestination(message.headers)).isEqualTo(LocationLoungeService.LOUNGE_TOPIC)
        val event = message.payload as RealtimeEnvelope<*>
        assertThat(event.type).isEqualTo(type)
        // This public wire contract allows no room, user, recommendation, or message data.
        assertThat(event.payload).isEqualTo(mapOf("refreshRequired" to true))
    }
}

/** Supplies database results; authorization is exercised in the real service. */
private class LoungeData {
    val userId: UUID = UUID.randomUUID()
    val loungeId: UUID = UUID.randomUUID()
    val roomId: UUID = UUID.randomUUID()
    val room = LoungeChatRoomSummary(roomId, loungeId, userId, "Private room title", true, Instant.now(), Instant.now(), "ACTIVE", 2, true)
    val card = LoungeRecommendationCard(UUID.randomUUID(), roomId, UUID.randomUUID(), "Private alias", "Private track", "Private artist", "Private recommendation", 3, true, true, Instant.now(), "private-profile")
    val message = LoungeChatMessage(UUID.randomUUID(), roomId, userId, "Private chat body", Instant.now())
    var inside = true
    var joined = true
    var hasActiveRoom = true
    var privateReads = 0

    val jdbc: JdbcTemplate = mock(JdbcTemplate::class.java) { call ->
        val sql = (call.arguments.firstOrNull() as? String).orEmpty().lowercase().replace(Regex("\\s+"), " ")
        when (call.method.name) {
            "update" -> 1
            "queryForObject" -> when {
                sql.contains("from location_lounges lounge") -> inside
                sql.startsWith("select exists(select 1 from location_lounge_chat_members") -> joined
                sql.startsWith("select count(*)") -> 0
                sql.startsWith("select status='active'") -> true
                else -> error("Unexpected scalar query: $sql")
            }
            "query" -> when {
                sql.startsWith("select lounge_id from location_lounge_chat_rooms") -> listOf(loungeId)
                sql.contains("from location_lounge_chat_members member") -> if (hasActiveRoom) listOf(roomId to loungeId) else emptyList()
                sql.contains("from location_lounge_chat_rooms room") -> listOf(room)
                sql.startsWith("insert into location_lounge_chat_rooms") -> listOf(roomId)
                sql.startsWith("select id from location_lounges") -> listOf(loungeId)
                sql.startsWith("select chat_room_id,sender_id from location_lounge_recommendation_cards") -> listOf(roomId to userId)
                sql.contains("from location_lounge_recommendation_cards card") -> {
                    privateReads++
                    listOf(card)
                }
                sql.contains("location_lounge_chat_messages") -> {
                    privateReads++
                    listOf(message)
                }
                else -> error("Unexpected row query: $sql")
            }
            else -> error("Unexpected database operation: ${call.method.name}")
        }
    }
}
