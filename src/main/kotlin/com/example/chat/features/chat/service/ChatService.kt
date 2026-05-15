package com.example.chat.features.chat.service

import com.example.chat.features.chat.repository.ChatRepository
import com.example.chat.features.chat.websocket.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class ChatService(
    private val chatRepository: ChatRepository,
    private val redisPresenceService: RedisPresenceService
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun handleClientMessage(userId: UUID, event: WebSocketEvent) {
        when (event.type) {
            "SEND_MESSAGE" -> {
                val payload = json.decodeFromString<SendMessagePayload>(event.payload)
                val chatId = UUID.fromString(payload.chatId)
                
                // Ensure chat exists
                if (!chatRepository.chatExists(chatId)) {
                    return
                }

                // Save to DB
                val savedMessage = chatRepository.saveMessage(
                    chatId = chatId,
                    senderId = userId,
                    content = payload.content,
                    type = payload.type
                )
                
                // Notify chat members
                val members = chatRepository.getChatMembers(chatId).map { it.toString() }
                
                val outEvent = WebSocketEvent(
                    type = "NEW_MESSAGE",
                    payload = json.encodeToString(NewMessagePayload(savedMessage))
                )
                
                publishToMembers(members, outEvent)
            }
            "TYPING_START" -> {
                val payload = json.decodeFromString<TypingStartPayload>(event.payload)
                val chatId = UUID.fromString(payload.chatId)
                val members = chatRepository.getChatMembers(chatId).map { it.toString() }
                
                val outEvent = WebSocketEvent(
                    type = "TYPING_UPDATE",
                    payload = json.encodeToString(TypingUpdatePayload(payload.chatId, userId.toString(), true))
                )
                
                publishToMembers(members, outEvent)
            }
            "TYPING_STOP" -> {
                val payload = json.decodeFromString<TypingStopPayload>(event.payload)
                val chatId = UUID.fromString(payload.chatId)
                val members = chatRepository.getChatMembers(chatId).map { it.toString() }
                
                val outEvent = WebSocketEvent(
                    type = "TYPING_UPDATE",
                    payload = json.encodeToString(TypingUpdatePayload(payload.chatId, userId.toString(), false))
                )
                
                publishToMembers(members, outEvent)
            }
            "MESSAGE_SEEN" -> {
                val payload = json.decodeFromString<MessageSeenPayload>(event.payload)
                val messageId = UUID.fromString(payload.messageId)
                val chatId = UUID.fromString(payload.chatId)
                
                // Store per-user read receipt (works for 1:1 and group)
                chatRepository.markMessageSeen(messageId, userId)

                val members = chatRepository.getChatMembers(chatId).map { it.toString() }

                val outEvent = WebSocketEvent(
                    type = "MESSAGE_STATUS_UPDATE",
                    payload = json.encodeToString(
                        MessageStatusUpdatePayload(payload.messageId, userId.toString(), "SEEN")
                    )
                )
                
                publishToMembers(members, outEvent)
            }
        }
    }
    
    private fun publishToMembers(targetUserIds: List<String>, event: WebSocketEvent) {
        val pubSubEvent = RedisPubSubEvent(targetUserIds, event)
        redisPresenceService.publishEvent(json.encodeToString(pubSubEvent))
    }
    
    fun notifyUserOnline(userId: UUID) {
        redisPresenceService.setUserOnline(userId)
        // In a real app, you'd notify their contacts. Here we just broadcast a general event or leave it in Redis.
    }
    
    fun notifyUserOffline(userId: UUID) {
        redisPresenceService.setUserOffline(userId)
    }
}
