package com.example.chat.features.chat.websocket

import com.example.chat.common.models.MessageDto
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
    val messageId: String,
    val chatId: String
)

// Server to Client Payloads
@Serializable
data class NewMessagePayload(
    val message: MessageDto
)

@Serializable
data class MessageStatusUpdatePayload(
    val messageId: String,
    val userId: String,
    val status: String
)

@Serializable
data class TypingUpdatePayload(
    val chatId: String,
    val userId: String,
    val isTyping: Boolean
)

// Redis PubSub Event envelope
@Serializable
data class RedisPubSubEvent(
    val targetUserIds: List<String>,
    val event: WebSocketEvent
)
