package com.example.myapplication.data.remote

import com.example.myapplication.BuildConfig

data class ApiEnvironment(
    val apiBaseUrl: String = BuildConfig.API_BASE_URL.trim(),
    val stompWsUrl: String = BuildConfig.STOMP_WS_URL.trim()
) {
    val isConfigured: Boolean
        get() = apiBaseUrl.startsWith("https://") && stompWsUrl.startsWith("wss://")
}

/**
 * Single source of truth for the server contract described in the planning draft.
 * Nearby details are addressed through expiring handles; a user UUID, coordinates,
 * exact distance, and direction are intentionally absent from client-facing models.
 */
object MelodyApiContract {
    object Rest {
        const val LOGIN = "/api/v1/auth/login"
        const val REFRESH = "/api/v1/auth/refresh"
        const val ME = "/api/v1/me"
        const val PRIVACY = "/api/v1/me/privacy"
        const val PUBLIC_PROFILE = "/api/v1/profiles/{profileHandle}"
        const val NEARBY_SNAPSHOT = "/api/v1/nearby/snapshot"
        const val NEARBY_DETAIL = "/api/v1/nearby/{nearbyHandle}"
        const val NEARBY_REACTION = "/api/v1/nearby/{nearbyHandle}/reactions"
        const val RECEIVED_NEARBY_REACTIONS = "/api/v1/nearby/reactions"
        const val POPULAR_TRACKS = "/api/v1/nearby/popular-tracks"
        const val CHAT_ROOMS = "/api/v1/chat/rooms"
        const val CHAT_HISTORY = "/api/v1/chat/rooms/{roomId}/messages"
        const val CHAT_READ = "/api/v1/chat/rooms/{roomId}/read"
        const val NOTIFICATIONS = "/api/v1/notifications"
    }

    object Send {
        const val PRESENCE_START = "/app/presence/start"
        const val PRESENCE_STOP = "/app/presence/stop"
        const val PRESENCE_HEARTBEAT = "/app/presence/heartbeat"
        const val LOCATION_UPDATE = "/app/location/update"
        const val MUSIC_UPDATE = "/app/music/update"
        const val REACTION = "/app/reaction/send"
        const val CHAT = "/app/chat/send"
        const val CHAT_READ = "/app/chat/read"
    }

    object Subscribe {
        const val NEARBY = "/user/queue/nearby"
        const val CHAT = "/user/queue/chat"
        const val NOTIFICATIONS = "/user/queue/notifications"
        const val REACTIONS = "/user/queue/reactions"
        const val ACK = "/user/queue/ack"
        const val ERRORS = "/user/queue/errors"

    }

    object EventType {
        const val CHAT_ROOM_CREATED = "CHAT_ROOM_CREATED"
        const val CHAT_MESSAGE_CREATED = "CHAT_MESSAGE_CREATED"
        const val CHAT_MESSAGE_READ = "CHAT_MESSAGE_READ"
        const val CHAT_ROOM_UPDATED = "CHAT_ROOM_UPDATED"
        const val NEARBY_REACTION_CREATED = "NEARBY_REACTION_CREATED"
        const val NEARBY_MUSIC_UPDATED = "NEARBY_MUSIC_UPDATED"
        const val POPULAR_TRACKS_UPDATED = "POPULAR_TRACKS_UPDATED"
        const val NOTIFICATION_CREATED = "NOTIFICATION_CREATED"
    }
}

data class EventEnvelope<T>(
    val eventId: String,
    val type: String,
    val version: Int,
    val timestamp: String,
    val payload: T
)
