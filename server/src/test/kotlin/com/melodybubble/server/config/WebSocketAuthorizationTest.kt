package com.melodybubble.server.config

import com.melodybubble.server.auth.JwtService
import com.melodybubble.server.auth.JwtSession
import com.melodybubble.server.lounge.SubLoungeTopicAuthorizer
import com.melodybubble.server.realtime.RealtimeSessionPolicy
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.NullAndEmptySource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.springframework.messaging.Message
import org.springframework.messaging.MessageChannel
import org.springframework.messaging.MessagingException
import org.springframework.messaging.simp.SimpMessageHeaderAccessor
import org.springframework.messaging.simp.SimpMessageType
import org.springframework.messaging.simp.SimpMessagingTemplate
import org.springframework.messaging.simp.broker.SimpleBrokerMessageHandler
import org.springframework.messaging.simp.config.ChannelRegistration
import org.springframework.messaging.simp.stomp.StompCommand
import org.springframework.messaging.simp.stomp.StompHeaderAccessor
import org.springframework.messaging.simp.user.DefaultUserDestinationResolver
import org.springframework.messaging.simp.user.UserDestinationMessageHandler
import org.springframework.messaging.support.ExecutorSubscribableChannel
import org.springframework.messaging.support.MessageBuilder
import org.springframework.web.socket.CloseStatus
import org.springframework.web.socket.messaging.DefaultSimpUserRegistry
import org.springframework.web.socket.messaging.SessionConnectedEvent
import org.springframework.web.socket.messaging.SessionDisconnectEvent
import java.security.Principal
import java.time.Instant
import java.util.UUID

class WebSocketAuthorizationTest {
    private val jwt = mock(JwtService::class.java)
    private val sessions = RealtimeSessionPolicy()
    private val loungeTopics = mock(SubLoungeTopicAuthorizer::class.java)
    private val config = WebSocketConfig(jwt, sessions, loungeTopics, false, "localhost", 61613, "guest", "guest", "/")
    private val channel = mock(MessageChannel::class.java)
    private val inbound = TestChannelRegistration().also(config::configureClientInboundChannel).registered().single()
    private val outbound = TestChannelRegistration().also(config::configureClientOutboundChannel).registered().single()
    private val userId = UUID.randomUUID()
    private val session = JwtSession(userId, "test-token-id", Instant.now().minusSeconds(10), Instant.now().plusSeconds(600))
    private val principal = Principal { userId.toString() }
    private val loungeTopic = "/topic/sub-lounges/12345678-1234-1234-1234-123456789abc"

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = [
        "/topic/location-lounges", "/topic/sub-lounges/12345678-1234-1234-1234-123456789abc",
        "/queue/chat", "/queue/chat-uservictim-session", "/user/victim/queue/chat",
        "/topic/unresolved-user", "/topic/simp-user-registry", "/app/unknown", "/app/location/update/extra",
    ])
    fun `rejects sending to broker destinations and unknown application handlers`(destination: String?) {
        connect()
        assertThrows(MessagingException::class.java) {
            inbound.preSend(frame(StompCommand.SEND, destination), channel)
        }
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = [
        "/queue/chat", "/queue/chat-uservictim-session", "/queue/**", "/topic/**", "/topic/*",
        "/topic/{name}", "/topic/location-lounges/extra", "/topic/unresolved-user", "/topic/simp-user-registry",
        "/user/victim/queue/chat", "/user/queue/*", "/user/queue/**", "/user/queue/chat/extra",
        "/user/queue/chat-uservictim-session", "/user/queue/unknown", "/app/location/update",
        "/topic/sub-lounges/**", "/topic/sub-lounges/not-a-uuid",
    ])
    fun `rejects raw queues wildcard subscriptions and unlisted destinations`(destination: String?) {
        connect()
        assertThrows(MessagingException::class.java) {
            inbound.preSend(frame(StompCommand.SUBSCRIBE, destination), channel)
        }
    }

    @ParameterizedTest
    @ValueSource(strings = ["/app/location/update", "/app/building-lounge/sub-listening"])
    fun `allows authenticated messages to existing application handlers`(destination: String) {
        connect()
        val message = frame(StompCommand.SEND, destination)
        assertThat(inbound.preSend(message, channel)).isSameAs(message)
    }

    @ParameterizedTest
    @ValueSource(strings = [
        "/user/queue/chat", "/user/queue/reactions", "/user/queue/nearby", "/user/queue/notifications",
        "/user/queue/errors", "/user/queue/ack", "/topic/location-lounges",
    ])
    fun `preserves the supported user queues and public lounge subscription`(destination: String) {
        connect()
        val message = frame(StompCommand.SUBSCRIBE, destination)
        assertThat(inbound.preSend(message, channel)).isSameAs(message)
    }

    @Test
    fun `requires active lounge membership to subscribe`() {
        connect()
        assertThrows(MessagingException::class.java) {
            inbound.preSend(frame(StompCommand.SUBSCRIBE, loungeTopic), channel)
        }
        `when`(loungeTopics.canSubscribe(userId, loungeTopic)).thenReturn(true)
        val message = frame(StompCommand.SUBSCRIBE, loungeTopic)
        assertThat(inbound.preSend(message, channel)).isSameAs(message)
    }

    @Test
    fun `cannot use another principal on an authenticated session`() {
        connect()
        assertThrows(MessagingException::class.java) {
            inbound.preSend(frame(StompCommand.SUBSCRIBE, "/user/queue/chat", user = Principal { "another-user" }), channel)
        }
    }

    @Test
    fun `requires a verified connect before application messages or subscriptions`() {
        for (command in listOf(StompCommand.SEND, StompCommand.SUBSCRIBE)) {
            assertThrows(MessagingException::class.java) {
                inbound.preSend(frame(command, "/user/queue/chat"), channel)
            }
        }
        assertThrows(MessagingException::class.java) {
            inbound.preSend(frame(StompCommand.CONNECT, user = null), channel)
        }
    }

    @Test
    fun `rejects expired and revoked sessions on inbound and broker outbound messages`() {
        connect(session.copy(expiresAt = Instant.now().plusSeconds(600)))
        sessions.revoke(session)
        assertThrows(MessagingException::class.java) {
            inbound.preSend(frame(StompCommand.SUBSCRIBE, "/user/queue/chat"), channel)
        }
        assertThat(outbound.preSend(brokerMessage("/queue/chat-usersession-1"), channel)).isNull()

        val expired = session.copy(tokenId = "expired", expiresAt = Instant.now().minusSeconds(1))
        `when`(jwt.parseSession("expired-token")).thenReturn(expired)
        val connect = frame(StompCommand.CONNECT, user = null, authorization = "Bearer expired-token")
        assertThrows(MessagingException::class.java) { inbound.preSend(connect, channel) }
    }

    @Test
    fun `rechecks lounge membership on actual broker message headers`() {
        connect()
        `when`(loungeTopics.canSubscribe(userId, loungeTopic)).thenReturn(true)
        inbound.preSend(frame(StompCommand.SUBSCRIBE, loungeTopic), channel)
        val message = brokerMessage(loungeTopic)
        assertThat(outbound.preSend(message, channel)).isSameAs(message)

        `when`(loungeTopics.canSubscribe(userId, loungeTopic)).thenReturn(false)
        assertThat(outbound.preSend(brokerMessage(loungeTopic), channel)).isNull()
    }

    @Test
    fun `does not deliver broker messages after disconnect or to unknown sessions`() {
        assertThat(outbound.preSend(brokerMessage("/queue/chat-usersession-1"), channel)).isNull()
        connect()
        val message = brokerMessage("/queue/chat-usersession-1")
        assertThat(outbound.preSend(message, channel)).isSameAs(message)
        inbound.preSend(frame(StompCommand.DISCONNECT), channel)
        assertThat(outbound.preSend(message, channel)).isNull()
    }

    @Test
    fun `clears authentication when transport closes without a disconnect frame`() {
        connect()
        config.onSessionDisconnected(SessionDisconnectEvent(this, frame(StompCommand.DISCONNECT), "session-1", CloseStatus.NORMAL))
        assertThat(outbound.preSend(brokerMessage("/queue/chat-usersession-1"), channel)).isNull()
        assertThrows(MessagingException::class.java) {
            inbound.preSend(frame(StompCommand.SUBSCRIBE, "/user/queue/chat"), channel)
        }
        connect()
    }

    @Test
    fun `supports the STOMP connect command with the same authentication checks`() {
        `when`(jwt.parseSession("valid-token")).thenReturn(session)
        val message = frame(StompCommand.STOMP, user = null, authorization = "Bearer valid-token")
        inbound.preSend(message, channel)
        assertThat(SimpMessageHeaderAccessor.getUser(message.headers)?.name).isEqualTo(userId.toString())
        val subscription = frame(StompCommand.SUBSCRIBE, "/user/queue/chat")
        assertThat(inbound.preSend(subscription, channel)).isSameAs(subscription)
    }

    @Test
    fun `rejects changing users on an already authenticated connection`() {
        connect()
        `when`(jwt.parseSession("other-token")).thenReturn(session.copy(userId = UUID.randomUUID(), tokenId = "other"))
        assertThrows(MessagingException::class.java) {
            inbound.preSend(frame(StompCommand.CONNECT, user = null, authorization = "Bearer other-token"), channel)
        }
        val subscription = frame(StompCommand.SUBSCRIBE, "/user/queue/chat")
        assertThat(inbound.preSend(subscription, channel)).isSameAs(subscription)
    }

    @Test
    fun `preserves authenticated unsubscribe and heartbeat frames`() {
        connect()
        val unsubscribe = frame(StompCommand.UNSUBSCRIBE)
        assertThat(inbound.preSend(unsubscribe, channel)).isSameAs(unsubscribe)
        val headers = StompHeaderAccessor.createForHeartbeat().apply {
            sessionId = "session-1"
            user = principal
        }
        val heartbeat = MessageBuilder.createMessage(byteArrayOf(10), headers.messageHeaders)
        assertThat(inbound.preSend(heartbeat, channel)).isSameAs(heartbeat)
    }

    @ParameterizedTest
    @EnumSource(value = StompCommand::class, names = ["MESSAGE", "CONNECTED", "ERROR", "RECEIPT", "BEGIN", "COMMIT", "ABORT", "ACK", "NACK"])
    fun `rejects server-only and unsupported client commands`(command: StompCommand) {
        connect()
        assertThrows(MessagingException::class.java) {
            inbound.preSend(frame(command, "/topic/location-lounges"), channel)
        }
    }

    @Test
    fun `rejects inbound messages without STOMP headers`() {
        connect()
        assertThrows(MessagingException::class.java) {
            inbound.preSend(brokerMessage("/topic/location-lounges"), channel)
        }
    }

    @Test
    fun `real broker keeps two users private messages isolated and blocks direct injection`() {
        val clientInbound = ExecutorSubscribableChannel().apply { addInterceptor(inbound) }
        val clientOutbound = ExecutorSubscribableChannel().apply { addInterceptor(outbound) }
        val brokerChannel = ExecutorSubscribableChannel()
        val registry = DefaultSimpUserRegistry()
        val userDestinations = UserDestinationMessageHandler(clientInbound, brokerChannel, DefaultUserDestinationResolver(registry))
        val broker = SimpleBrokerMessageHandler(clientInbound, clientOutbound, brokerChannel, listOf("/topic", "/queue"))
        val deliveries = mutableListOf<Message<*>>()
        clientOutbound.subscribe { message ->
            if (SimpMessageHeaderAccessor.getMessageType(message.headers) == SimpMessageType.MESSAGE) deliveries += message
        }
        val otherUser = UUID.randomUUID()
        userDestinations.start()
        broker.start()
        try {
            for ((clientSessionId, clientUser) in listOf("session-1" to userId, "session-2" to otherUser)) {
                `when`(jwt.parseSession(clientSessionId)).thenReturn(session.copy(userId = clientUser, tokenId = clientSessionId))
                val connected = frame(StompCommand.CONNECT, user = null, authorization = "Bearer $clientSessionId", clientSessionId = clientSessionId)
                clientInbound.send(connected)
                registry.onApplicationEvent(SessionConnectedEvent(this, connected, SimpMessageHeaderAccessor.getUser(connected.headers)))
                clientInbound.send(frame(StompCommand.SUBSCRIBE, "/user/queue/chat", user = Principal { clientUser.toString() }, clientSessionId = clientSessionId))
            }
            for (destination in listOf("/queue/**", "/queue/chat-usersession-2", "/user/$otherUser/queue/chat")) {
                assertThrows(MessagingException::class.java) {
                    clientInbound.send(frame(StompCommand.SUBSCRIBE, destination))
                }
            }
            assertThrows(MessagingException::class.java) {
                clientInbound.send(frame(StompCommand.SEND, "/user/$otherUser/queue/chat"))
            }
            assertThat(deliveries).isEmpty()
            val server = SimpMessagingTemplate(brokerChannel)
            server.convertAndSendToUser(otherUser.toString(), "/queue/chat", "private-to-second-user")
            assertThat(deliveries).hasSize(1)
            assertThat(SimpMessageHeaderAccessor.getSessionId(deliveries.single().headers)).isEqualTo("session-2")
            assertThat(deliveries.single().payload).isEqualTo("private-to-second-user")
            server.convertAndSendToUser(userId.toString(), "/queue/chat", "private-to-first-user")
            assertThat(deliveries.map { SimpMessageHeaderAccessor.getSessionId(it.headers) }).containsExactly("session-2", "session-1")
        } finally {
            broker.stop()
            userDestinations.stop()
        }
    }

    private fun connect(verifiedSession: JwtSession = session) {
        `when`(jwt.parseSession("valid-token")).thenReturn(verifiedSession)
        val message = frame(StompCommand.CONNECT, user = null, authorization = "Bearer valid-token")
        inbound.preSend(message, channel)
        assertThat(SimpMessageHeaderAccessor.getUser(message.headers)?.name).isEqualTo(userId.toString())
    }

    private fun frame(
        command: StompCommand,
        destination: String? = null,
        user: Principal? = principal,
        authorization: String? = null,
        clientSessionId: String = "session-1",
    ): Message<ByteArray> {
        val headers = StompHeaderAccessor.create(command).apply {
            sessionId = clientSessionId
            this.user = user
            destination?.let { this.destination = it }
            authorization?.let { setNativeHeader("Authorization", it) }
            if (command == StompCommand.SUBSCRIBE || command == StompCommand.UNSUBSCRIBE) subscriptionId = "subscription-1"
            setLeaveMutable(true)
        }
        return MessageBuilder.createMessage(byteArrayOf(), headers.messageHeaders)
    }

    // Spring's simple broker emits SIMP headers, not StompHeaderAccessor instances.
    private fun brokerMessage(destination: String): Message<ByteArray> {
        val headers = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE).apply {
            sessionId = "session-1"
            this.destination = destination
            subscriptionId = "subscription-1"
        }
        return MessageBuilder.createMessage(byteArrayOf(), headers.messageHeaders)
    }

    private class TestChannelRegistration : ChannelRegistration() {
        fun registered() = getInterceptors()
    }
}
