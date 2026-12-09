package com.melodybubble.server.config

import com.melodybubble.server.auth.JwtService
import com.melodybubble.server.auth.JwtSession
import com.melodybubble.server.lounge.SubLoungeTopicAuthorizer
import com.melodybubble.server.realtime.RealtimeQueues
import com.melodybubble.server.realtime.RealtimeSessionPolicy
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.event.EventListener
import org.springframework.dao.DataAccessException
import org.springframework.messaging.Message
import org.springframework.messaging.MessageChannel
import org.springframework.messaging.MessagingException
import org.springframework.messaging.simp.SimpMessageHeaderAccessor
import org.springframework.messaging.simp.SimpMessageType
import org.springframework.messaging.simp.config.ChannelRegistration
import org.springframework.messaging.simp.config.MessageBrokerRegistry
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker
import org.springframework.web.socket.config.annotation.StompEndpointRegistry
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer
import org.springframework.messaging.support.ChannelInterceptor
import org.springframework.messaging.simp.stomp.StompCommand
import org.springframework.messaging.simp.stomp.StompHeaderAccessor
import org.springframework.messaging.support.MessageHeaderAccessor
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler
import org.springframework.web.socket.messaging.SessionDisconnectEvent
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@Configuration
@EnableWebSocketMessageBroker
class WebSocketConfig(
    private val jwtService: JwtService,
    private val realtimeSessions: RealtimeSessionPolicy,
    private val subLoungeTopics: SubLoungeTopicAuthorizer,
    @param:Value("\${app.realtime.broker-relay.enabled:false}") private val brokerRelayEnabled: Boolean,
    @param:Value("\${app.realtime.broker-relay.host:localhost}") private val brokerRelayHost: String,
    @param:Value("\${app.realtime.broker-relay.port:61613}") private val brokerRelayPort: Int,
    @param:Value("\${app.realtime.broker-relay.login:guest}") private val brokerRelayLogin: String,
    @param:Value("\${app.realtime.broker-relay.passcode:guest}") private val brokerRelayPasscode: String,
    @param:Value("\${app.realtime.broker-relay.virtual-host:/}") private val brokerRelayVirtualHost: String,
) : WebSocketMessageBrokerConfigurer {
    private val authenticatedSessions = ConcurrentHashMap<String, JwtSession>()
    override fun configureMessageBroker(registry: MessageBrokerRegistry) {
        if (brokerRelayEnabled) {
            registry.enableStompBrokerRelay("/topic", "/queue")
                .setRelayHost(brokerRelayHost)
                .setRelayPort(brokerRelayPort)
                .setClientLogin(brokerRelayLogin)
                .setClientPasscode(brokerRelayPasscode)
                .setSystemLogin(brokerRelayLogin)
                .setSystemPasscode(brokerRelayPasscode)
                .setSystemHeartbeatSendInterval(10_000)
                .setSystemHeartbeatReceiveInterval(10_000)
                .setVirtualHost(brokerRelayVirtualHost)
                // Resolve /user destinations across application instances, not just the local registry.
                .setUserDestinationBroadcast("/topic/unresolved-user")
                .setUserRegistryBroadcast("/topic/simp-user-registry")
        } else {
            registry.enableSimpleBroker("/topic", "/queue")
                .setHeartbeatValue(longArrayOf(10_000, 10_000))
                .setTaskScheduler(stompHeartbeatScheduler())
        }
        registry.setApplicationDestinationPrefixes("/app")
        registry.setUserDestinationPrefix("/user")
    }

    @Bean
    fun stompHeartbeatScheduler() = ThreadPoolTaskScheduler().apply {
        poolSize = 1
        setThreadNamePrefix("stomp-heartbeat-")
        setRemoveOnCancelPolicy(true)
    }

    override fun registerStompEndpoints(registry: StompEndpointRegistry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns("*")
    }

    override fun configureClientInboundChannel(registration: ChannelRegistration) {
        registration.interceptors(object : ChannelInterceptor {
            override fun preSend(message: Message<*>, channel: MessageChannel): Message<*> {
                val accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor::class.java)
                    ?: throw MessagingException("STOMP headers required")
                val command = accessor.command
                if (command == StompCommand.CONNECT || command == StompCommand.STOMP) {
                    val authorization = accessor.getFirstNativeHeader("Authorization")
                        ?: accessor.getFirstNativeHeader("authorization")
                    val token = authorization?.trim()?.split(Regex("\\s+"), limit = 2)
                        ?.takeIf { it.size == 2 && it[0].equals("Bearer", ignoreCase = true) }
                        ?.get(1)
                    val jwtSession = token?.let(jwtService::parseSession)
                        ?.takeIf(::isSessionAllowed)
                        ?: throw MessagingException("Missing or invalid STOMP Authorization header")
                    val sessionId = accessor.sessionId ?: throw MessagingException("STOMP session required")
                    if (authenticatedSessions.putIfAbsent(sessionId, jwtSession) != null) {
                        throw MessagingException("STOMP session is already authenticated")
                    }
                    accessor.user = UsernamePasswordAuthenticationToken(
                        jwtSession.userId.toString(),
                        null,
                        emptyList(),
                    )
                    return message
                }
                if (command == StompCommand.DISCONNECT) {
                    accessor.sessionId?.let(authenticatedSessions::remove)
                    return message
                }
                val session = accessor.sessionId?.let(authenticatedSessions::get)
                if (session == null || accessor.user?.name != session.userId.toString() || !isSessionAllowed(session)) {
                    throw MessagingException("Authenticated, unexpired STOMP session required")
                }
                val destination = accessor.destination
                when (command) {
                    StompCommand.SEND -> if (destination == null || destination !in APPLICATION_DESTINATIONS) {
                        throw MessagingException("Sending to this STOMP destination is forbidden")
                    }
                    StompCommand.SUBSCRIBE -> if (!canSubscribe(session.userId, destination)) {
                        throw MessagingException("Subscription to this STOMP destination is forbidden")
                    }
                    StompCommand.UNSUBSCRIBE -> Unit
                    null -> if (accessor.messageType != SimpMessageType.HEARTBEAT) {
                        throw MessagingException("Unsupported STOMP message")
                    }
                    else -> throw MessagingException("Unsupported STOMP command")
                }
                return message
            }
        })
    }

    override fun configureClientOutboundChannel(registration: ChannelRegistration) {
        registration.interceptors(object : ChannelInterceptor {
            override fun preSend(message: Message<*>, channel: MessageChannel): Message<*>? {
                // The simple broker emits SIMP headers; checking only STOMP accessors skips these messages.
                if (SimpMessageHeaderAccessor.getMessageType(message.headers) != SimpMessageType.MESSAGE) return message
                val session = SimpMessageHeaderAccessor.getSessionId(message.headers)
                    ?.let(authenticatedSessions::get) ?: return null
                val allowed = try {
                    realtimeSessions.isAllowed(session)
                } catch (_: DataAccessException) {
                    // Do not deliver data when shared authorization state cannot be checked.
                    false
                }
                if (!allowed) return null
                val destination = SimpMessageHeaderAccessor.getDestination(message.headers)
                if (destination?.startsWith("/topic/sub-lounges/") == true &&
                    !subLoungeTopics.canSubscribe(session.userId, destination)
                ) {
                    return null
                }
                return message
            }
        })
    }

    @EventListener
    fun onSessionDisconnected(event: SessionDisconnectEvent) {
        authenticatedSessions.remove(event.sessionId)
    }

    private fun isSessionAllowed(session: JwtSession): Boolean = try {
        realtimeSessions.isAllowed(session)
    } catch (_: DataAccessException) {
        throw MessagingException("Session verification temporarily unavailable")
    }

    private fun canSubscribe(userId: UUID, destination: String?): Boolean =
        destination != null && (destination in SUBSCRIPTION_DESTINATIONS ||
            (SUB_LOUNGE_TOPIC.matches(destination) && subLoungeTopics.canSubscribe(userId, destination)))

    companion object {
        // Exact paths prevent wildcard subscriptions and access to resolved queues belonging to other users.
        private val SUBSCRIPTION_DESTINATIONS = setOf(
            "/user${RealtimeQueues.CHAT}", "/user${RealtimeQueues.REACTIONS}", "/user${RealtimeQueues.NEARBY}",
            "/user${RealtimeQueues.NOTIFICATIONS}", "/user${RealtimeQueues.ERRORS}", "/user${RealtimeQueues.ACK}",
            "/topic/location-lounges",
        )
        private val APPLICATION_DESTINATIONS = setOf("/app/location/update", "/app/building-lounge/sub-listening")
        private val SUB_LOUNGE_TOPIC = Regex("/topic/sub-lounges/[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")
    }
}
