package com.melodybubble.server.config

import com.melodybubble.server.auth.JwtService
import com.melodybubble.server.auth.JwtSession
import com.melodybubble.server.realtime.RealtimeSessionPolicy
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.springframework.messaging.Message
import org.springframework.messaging.MessageChannel
import org.springframework.messaging.MessagingException
import org.springframework.messaging.simp.config.ChannelRegistration
import org.springframework.messaging.simp.stomp.StompCommand
import org.springframework.messaging.simp.stomp.StompHeaderAccessor
import org.springframework.messaging.support.MessageBuilder
import java.security.Principal
import java.time.Instant
import java.util.UUID

class WebSocketSubscriptionTest {
    private val jwt = mock(JwtService::class.java)
    private val channel = mock(MessageChannel::class.java)
    private val config = WebSocketConfig(jwt, RealtimeSessionPolicy(), false, "localhost", 61613, "guest", "guest", "/")
    private val registration = InspectableRegistration().also(config::configureClientInboundChannel)
    private val interceptor = registration.configuredInterceptors().single()

    @Test
    fun `authenticated clients retain their personal queue subscriptions`() {
        val principal = connect()
        listOf("chat", "nearby", "notifications", "reactions", "errors").forEach { queue ->
            val message = subscription("/user/queue/$queue", principal)
            assertThat(interceptor.preSend(message, channel)).isSameAs(message)
        }
    }

    @Test
    fun `authenticated clients cannot subscribe to retired or internal topics`() {
        val principal = connect()
        listOf("/topic", "/topic/location-lounges", "/topic/sub-lounges/old-room", "/topic/unresolved-user", "/topic/simp-user-registry").forEach { destination ->
            assertThatThrownBy { interceptor.preSend(subscription(destination, principal), channel) }
                .isInstanceOf(MessagingException::class.java)
                .hasMessageContaining("Client topic subscriptions are not supported")
        }
    }

    private fun connect(): Principal {
        val now = Instant.now()
        `when`(jwt.parseSession("test-token")).thenReturn(
            JwtSession(UUID.randomUUID(), "test-session", now.minusSeconds(1), now.plusSeconds(60)),
        )
        val headers = StompHeaderAccessor.create(StompCommand.CONNECT).apply {
            sessionId = "connection-1"
            setNativeHeader("Authorization", "Bearer test-token")
            setLeaveMutable(true)
        }
        interceptor.preSend(MessageBuilder.createMessage(ByteArray(0), headers.messageHeaders), channel)
        return requireNotNull(headers.user)
    }

    private fun subscription(destination: String, principal: Principal): Message<ByteArray> {
        val headers = StompHeaderAccessor.create(StompCommand.SUBSCRIBE).apply {
            sessionId = "connection-1"
            user = principal
            this.destination = destination
            subscriptionId = "subscription-1"
            setLeaveMutable(true)
        }
        return MessageBuilder.createMessage(ByteArray(0), headers.messageHeaders)
    }

    private class InspectableRegistration : ChannelRegistration() {
        fun configuredInterceptors() = interceptors
    }
}
