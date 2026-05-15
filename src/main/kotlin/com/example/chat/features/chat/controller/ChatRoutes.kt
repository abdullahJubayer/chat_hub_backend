package com.example.chat.features.chat.controller

import com.example.chat.common.models.ChatDto
import com.example.chat.features.auth.exception.UnauthorizedException
import com.example.chat.features.auth.repository.AuthRepository
import com.example.chat.features.auth.utils.ApiResponse
import com.example.chat.features.chat.repository.ChatRepository
import com.example.chat.features.chat.dto.CreateChatRequest
import com.example.chat.features.chat.dto.CreateChatResponse
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.request.receive
import io.ktor.server.response.*
import io.ktor.server.routing.*
import java.util.UUID

fun Application.chatRoutes(
    authRepository: AuthRepository,
    chatRepository: ChatRepository
) {
    routing {

        authenticate("auth-jwt") {
            post("/chats") {
                val principal = call.principal<JWTPrincipal>()
                    ?: throw UnauthorizedException("Missing JWT principal")
                val currentUserId = UUID.fromString(
                    principal.payload.getClaim("userId").asString()
                        ?: throw UnauthorizedException("Missing userId claim")
                )
                val request = call.receive<CreateChatRequest>()

                val chatType = request.type.trim().uppercase()
                if (chatType !in setOf("PRIVATE", "GROUP")) {
                    throw IllegalArgumentException("type must be PRIVATE or GROUP")
                }

                val participantIds = (request.memberIds + currentUserId.toString())
                    .distinct()
                    .map { UUID.fromString(it) }

                if (participantIds.size < 2) {
                    throw IllegalArgumentException("memberIds must include at least one other user")
                }

                if (!authRepository.allUsersExist(participantIds)) {
                    throw IllegalArgumentException("One or more memberIds are invalid")
                }

                val chatId = chatRepository.createChat(chatType, participantIds)
                val response = CreateChatResponse(
                    chat = ChatDto(id = chatId.toString(), type = chatType),
                    memberIds = participantIds.map { it.toString() }
                )

                call.respond(HttpStatusCode.Created, ApiResponse.success("Chat created successfully.", response))
            }

            get("/chats") {
                val principal = call.principal<JWTPrincipal>()
                    ?: throw UnauthorizedException("Missing JWT principal")
                val userId = UUID.fromString(
                    principal.payload.getClaim("userId").asString()
                        ?: throw UnauthorizedException("Missing userId claim")
                )

                val chats = chatRepository.getChatsForUser(userId)
                call.respond(chats)
            }

            get("/messages/{chatId}") {
                val chatIdStr = call.parameters["chatId"] ?: return@get call.respond(HttpStatusCode.BadRequest)
                val chatId = try { UUID.fromString(chatIdStr) } catch (e: Exception) { return@get call.respond(HttpStatusCode.BadRequest) }

                val messages = chatRepository.getMessagesForChat(chatId)
                call.respond(messages)
            }

            post("/upload") {
                // Dummy upload implementation
                // Would handle multipart form data and return a URL
                call.respond(mapOf("url" to "https://example.com/media/dummy.jpg"))
            }
        }
    }
}
