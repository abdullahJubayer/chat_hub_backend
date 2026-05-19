package com.example.chat.features.chat.websocket

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class WebSocketEvent(
    val type: String,
    val payload: JsonElement
)

// Client to Server Payloads
@Serializable
data class SendMessagePayload(
    val chatId: String,
    val content: String,
    val type: String // TEXT, IMAGE, FILE
)

@Serializable
data class TypingStartPayload(
    val chatId: String
)

@Serializable
data class TypingStopPayload(
    val chatId: String
)

@Serializable
data class MessageSeenPayload(
    val messageIds: List<String>,
    val chatId: String
)

@Serializable
data class MessageStatusUpdatePayload(
    val messageId: String,
    val userId: String,
    val status: String
)

@Serializable
data class MessageStatusBatchUpdatePayload(
    val chatId: String,
    val userId: String,
    val messageIds: List<String>,
    val status: String
)

@Serializable
data class TypingUpdatePayload(
    val chatId: String,
    val userId: String,
    val isTyping: Boolean
)

@Serializable
data class PresenceUpdatePayload(
    val userId: String,
    val isOnline: Boolean,
    val lastSeenAt: String? = null
)

// Redis PubSub Event envelope
@Serializable
data class RedisPubSubEvent(
    val targetUserIds: List<String>,
    val event: WebSocketEvent
)
