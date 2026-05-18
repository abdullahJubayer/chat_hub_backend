package com.example.chat.features.chat.dto

import com.example.chat.common.models.ChatDto
import kotlinx.serialization.Serializable

@Serializable
data class CreateChatRequest(
    val type: String,
    val memberIds: List<String>
)

@Serializable
data class CreateChatResponse(
    val chat: ChatDto,
    val memberIds: List<String>
)

@Serializable
data class UserPresenceResponse(
    val userId: String,
    val isOnline: Boolean,
    val lastSeenAt: String? = null
)

