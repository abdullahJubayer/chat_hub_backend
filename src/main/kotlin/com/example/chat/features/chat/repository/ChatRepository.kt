package com.example.chat.features.chat.repository

import com.example.chat.common.models.*
import kotlinx.coroutines.Dispatchers
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction
import java.time.LocalDateTime
import java.util.UUID

class ChatRepository {
    suspend fun <T> dbQuery(block: suspend () -> T): T =
        newSuspendedTransaction(Dispatchers.IO) { block() }

    suspend fun upsertChat(chatId: String, type: String, userIds: List<UUID>) = dbQuery {
        Chats.insertIgnore {
            it[id] = chatId
            it[Chats.type] = type
        }

        ChatMembers.batchInsert(userIds, shouldReturnGeneratedValues = false) { userId ->
            this[ChatMembers.chat] = chatId
            this[ChatMembers.user] = userId
        }
    }

    suspend fun getChatsForUser(userId: UUID): List<ChatDto> = dbQuery {
        val userChats = (Chats innerJoin ChatMembers)
            .selectAll().where { ChatMembers.user eq userId }
            .map {
                it[Chats.id].value to it[Chats.type]
            }

        userChats.map { (chatId, chatType) ->
            var title: String? = null
            var otherUserId: UUID? = null
            if (chatType == "PRIVATE") {
                otherUserId = ChatMembers
                    .selectAll().where { (ChatMembers.chat eq chatId) and (ChatMembers.user neq userId) }
                    .map { it[ChatMembers.user].value }
                    .firstOrNull()

                if (otherUserId != null) {
                    title = Users.selectAll().where { Users.id eq otherUserId }
                        .map { it[Users.fullName] }
                        .firstOrNull()
                }
            }

            val lastMessageRow = Messages.selectAll().where { Messages.chat eq chatId }
                .orderBy(Messages.createdAt to SortOrder.DESC)
                .limit(1)
                .singleOrNull()

            val lastMessage = lastMessageRow?.let {
                MessageDto(
                    id = it[Messages.id].value.toString(),
                    chatId = it[Messages.chat].value,
                    senderId = it[Messages.sender].value.toString(),
                    content = it[Messages.content],
                    type = it[Messages.type],
                    status = it[Messages.status],
                    createdAt = it[Messages.createdAt].toString()
                )
            }

            ChatDto(
                id = chatId,
                type = chatType,
                title = title,
                otherUserId = otherUserId?.toString(),
                lastMessage = lastMessage
            )
        }
    }

    suspend fun chatExists(chatId: String): Boolean = dbQuery {
        Chats.selectAll().where { Chats.id eq chatId }.empty().not()
    }

    suspend fun saveMessage(
        chatId: String,
        senderId: UUID,
        content: String,
        type: String
    ): MessageDto = dbQuery {
        val messageId = Messages.insertAndGetId {
            it[Messages.chat] = chatId
            it[Messages.sender] = senderId
            it[Messages.content] = content
            it[Messages.type] = type
            it[Messages.status] = "SENT"
            it[Messages.createdAt] = LocalDateTime.now()
        }.value

        val row = Messages.selectAll().where { Messages.id eq messageId }.single()
        MessageDto(
            id = row[Messages.id].value.toString(),
            chatId = row[Messages.chat].value,
            senderId = row[Messages.sender].value.toString(),
            content = row[Messages.content],
            type = row[Messages.type],
            status = row[Messages.status],
            createdAt = row[Messages.createdAt].toString()
        )
    }

    suspend fun updateMessageStatus(messageId: UUID, newStatus: String): Unit = dbQuery {
        Messages.update({ Messages.id eq messageId }) {
            it[Messages.status] = newStatus
        }
    }

    suspend fun getMessagesForChat(
        chatId: String,
        currentUserId: UUID
    ): List<MessageDto> = dbQuery {
        Messages.selectAll()
            .where { Messages.chat eq chatId }
            .orderBy(Messages.createdAt to SortOrder.ASC)
            .map { messageRow ->
                val messageId = messageRow[Messages.id].value
                val seenUsers = MessageReads
                    .selectAll()
                    .where { MessageReads.message eq messageId }
                    .map { it[MessageReads.user].value }

                MessageDto(
                    id = messageId.toString(),
                    chatId = messageRow[Messages.chat].value,
                    senderId = messageRow[Messages.sender].value.toString(),
                    content = messageRow[Messages.content],
                    type = messageRow[Messages.type],
                    status = messageRow[Messages.status],
                    createdAt = messageRow[Messages.createdAt].toString(),
                    seen = seenUsers.contains(currentUserId),
                )
            }
    }

    suspend fun getChatMembers(chatId: String): List<UUID> = dbQuery {
        ChatMembers.selectAll().where { ChatMembers.chat eq chatId }
            .map { it[ChatMembers.user].value }
    }

    // Record per-user read receipt; safe for both 1:1 and group chats
    suspend fun markMessageSeen(messageId: UUID, userId: UUID): Unit = dbQuery {
        MessageReads.insertIgnore {
            it[MessageReads.message] = messageId
            it[MessageReads.user] = userId
            it[MessageReads.seenAt] = LocalDateTime.now()
        }
    }

    // Optional helper to fetch who read a message
    suspend fun getMessageReaders(messageId: UUID): List<UUID> = dbQuery {
        MessageReads.selectAll().where { MessageReads.message eq messageId }
            .map { it[MessageReads.user].value }
    }
}
