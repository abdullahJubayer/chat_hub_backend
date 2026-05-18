package com.example.chat.features.chat.service

import com.example.chat.common.models.ChatDto
import com.example.chat.features.chat.repository.ChatRepository
import com.example.chat.features.chat.websocket.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import java.util.UUID

class ChatService(
    private val chatRepository: ChatRepository,
    private val redisPresenceService: RedisPresenceService
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun createOrGetChat(type: String, participantIds: List<UUID>): ChatDto {
        val chatId = if (type == "PRIVATE") {
            participantIds.sorted().joinToString("_")
        } else {
            UUID.randomUUID().toString()
        }

        chatRepository.upsertChat(chatId, type, participantIds)
        return ChatDto(id = chatId, type = type, title = null, otherUserId = null,lastMessage = null)
    }

    suspend fun handleClientMessage(userId: UUID, event: WebSocketEvent) {
        when (event.type) {
            "SEND_MESSAGE" -> {
                val payload = json.decodeFromJsonElement<SendMessagePayload>(event.payload)
                val chatId = payload.chatId

                // For direct chats, create only on the first message.
                if (chatId.contains("_") && !chatRepository.chatExists(chatId)) {
                    val userIds = chatId.split("_").map { UUID.fromString(it) }
                    chatRepository.upsertChat(chatId, "PRIVATE", userIds)
                } else {
                    if (!chatRepository.chatExists(chatId)) return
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
                    payload = json.encodeToJsonElement(savedMessage)
                )

                publishToMembers(members, outEvent)
            }

            "TYPING_START" -> {
                val payload = json.decodeFromJsonElement<TypingStartPayload>(event.payload)
                val chatId = payload.chatId

                if (chatId.contains("_")) {
                    try {
                        val userIds = chatId.split("_").map { UUID.fromString(it) }
                        chatRepository.upsertChat(chatId, "PRIVATE", userIds)
                    } catch (_: Exception) {
                        return
                    }
                }

                val members = chatRepository.getChatMembers(chatId).map { it.toString() }

                val outEvent = WebSocketEvent(
                    type = "TYPING_UPDATE",
                    payload = json.encodeToJsonElement(TypingUpdatePayload(payload.chatId, userId.toString(), true))
                )

                publishToMembers(members, outEvent)
            }

            "TYPING_STOP" -> {
                val payload = json.decodeFromJsonElement<TypingStopPayload>(event.payload)
                val chatId = payload.chatId

                if (chatId.contains("_")) {
                    try {
                        val userIds = chatId.split("_").map { UUID.fromString(it) }
                        chatRepository.upsertChat(chatId, "PRIVATE", userIds)
                    } catch (_: Exception) {
                        return
                    }
                }

                val members = chatRepository.getChatMembers(chatId).map { it.toString() }

                val outEvent = WebSocketEvent(
                    type = "TYPING_UPDATE",
                    payload = json.encodeToJsonElement(TypingUpdatePayload(payload.chatId, userId.toString(), false))
                )

                publishToMembers(members, outEvent)
            }

            "MESSAGE_SEEN" -> {
                val payload = json.decodeFromJsonElement<MessageSeenPayload>(event.payload)
                val messageId = UUID.fromString(payload.messageId)
                val chatId = payload.chatId

                // Store per-user read receipt (works for 1:1 and group)
                chatRepository.markMessageSeen(messageId, userId)

                val members = chatRepository.getChatMembers(chatId).map { it.toString() }

                val outEvent = WebSocketEvent(
                    type = "MESSAGE_STATUS_UPDATE",
                    payload = json.encodeToJsonElement(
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

    suspend fun notifyUserOnline(userId: UUID) {
        redisPresenceService.setUserOnline(userId)

        val chatIds = chatRepository.getChatsForUser(userId).map { it.id }
        if (chatIds.isEmpty()) return

        val targetUserIds = chatIds
            .flatMap { chatId -> chatRepository.getChatMembers(chatId) }
            .filter { it != userId }
            .map { it.toString() }
            .distinct()

        if (targetUserIds.isEmpty()) return

        val event = WebSocketEvent(
            type = "PRESENCE_UPDATE",
            payload = json.encodeToJsonElement(PresenceUpdatePayload(userId.toString(), true, null))
        )

        publishToMembers(targetUserIds, event)
    }

    suspend fun notifyUserOffline(userId: UUID) {
        redisPresenceService.setUserOffline(userId)
        val lastSeenAt = redisPresenceService.getUserLastSeenAt(userId)

        val chatIds = chatRepository.getChatsForUser(userId).map { it.id }
        if (chatIds.isEmpty()) return

        val targetUserIds = chatIds
            .flatMap { chatId -> chatRepository.getChatMembers(chatId) }
            .filter { it != userId }
            .map { it.toString() }
            .distinct()

        if (targetUserIds.isEmpty()) return

        val event = WebSocketEvent(
            type = "PRESENCE_UPDATE",
            payload = json.encodeToJsonElement(PresenceUpdatePayload(userId.toString(), false, lastSeenAt))
        )

        publishToMembers(targetUserIds, event)
    }

    fun isUserOnline(userId: UUID): Boolean = redisPresenceService.isUserOnline(userId)

    fun getUserLastSeenAt(userId: UUID): String? = redisPresenceService.getUserLastSeenAt(userId)
}
