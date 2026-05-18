package com.example.chat.common.models

import kotlinx.serialization.Serializable
import org.jetbrains.exposed.dao.id.IdTable
import org.jetbrains.exposed.dao.id.EntityID
import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.Column
import org.jetbrains.exposed.sql.ReferenceOption
import org.jetbrains.exposed.sql.javatime.datetime

object Users : UUIDTable("users") {
    val email = varchar("email", 255).uniqueIndex()
    val passwordHash = varchar("password_hash", 255)
    val fullName = varchar("full_name", 255)
    val isEmailVerified = bool("is_email_verified").default(false)
    val tokenVersion = integer("token_version").default(0)
    val createdAt = datetime("created_at")
    val updatedAt = datetime("updated_at")
}

object Chats : IdTable<String>("chats") {
    override val id: Column<EntityID<String>> = varchar("id", 255).entityId()
    val type = varchar("type", 50) // PRIVATE or GROUP
    override val primaryKey = PrimaryKey(id)
}

object ChatMembers : UUIDTable("chat_members") {
    val chat = reference("chat_id", Chats, onDelete = ReferenceOption.CASCADE)
    val user = reference("user_id", Users, onDelete = ReferenceOption.CASCADE)

    init {
        uniqueIndex(chat, user)
    }
}

object Messages : UUIDTable("messages") {
    val chat = reference("chat_id", Chats, onDelete = ReferenceOption.CASCADE)
    val sender = reference("sender_id", Users, onDelete = ReferenceOption.CASCADE)
    val content = text("content")
    val type = varchar("type", 50) // TEXT, IMAGE, FILE
    val status = varchar("status", 50) // SENT, DELIVERED, SEEN
    val createdAt = datetime("created_at")

    init {
        index(false, chat, createdAt)
    }
}

// Per-user read receipts for both 1:1 and group chats
object MessageReads : org.jetbrains.exposed.sql.Table("message_reads") {
    val message = reference("message_id", Messages, onDelete = ReferenceOption.CASCADE)
    val user = reference("user_id", Users, onDelete = ReferenceOption.CASCADE)
    val seenAt = datetime("seen_at")

    init {
        uniqueIndex(message, user)
    }
}

@Serializable
data class ChatDto(
    val id: String,
    val type: String,
    val title: String?,
    val lastMessage: MessageDto?,
    val otherUserId: String?,
)

@Serializable
data class MessageDto(
    val id: String,
    val chatId: String,
    val senderId: String,
    val content: String,
    val type: String,
    val status: String,
    val createdAt: String,
    val seen: Boolean = false
)
