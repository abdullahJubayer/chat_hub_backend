package com.example.chat.features.chat.controller

import com.example.chat.features.auth.exception.UnauthorizedException
import com.example.chat.features.auth.repository.AuthRepository
import com.example.chat.features.auth.utils.ApiResponse
import com.example.chat.features.chat.repository.ChatRepository
import com.example.chat.features.chat.service.ChatService
import com.example.chat.features.chat.dto.CreateChatRequest
import com.example.chat.features.chat.dto.CreateChatResponse
import com.example.chat.features.chat.dto.UserPresenceResponse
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
    chatRepository: ChatRepository,
    chatService: ChatService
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

                val chatDto = chatService.createOrGetChat(chatType, participantIds)
                val response = CreateChatResponse(
                    chat = chatDto,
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
                call.respond(HttpStatusCode.OK, ApiResponse.success("Chats loaded successfully.", chats))
            }

            get("/messages/{chatId}") {
                val principal = call.principal<JWTPrincipal>()
                    ?: throw UnauthorizedException("Missing JWT principal")

                val chatId = call.parameters["chatId"]
                    ?: return@get call.respond(
                        HttpStatusCode.BadRequest,
                        ApiResponse.failed("Bad request", "chatId is required")
                    )

                val userId = UUID.fromString(
                    principal.payload.getClaim("userId").asString()
                        ?: throw UnauthorizedException("Missing userId claim")
                )

                val messages = chatRepository.getMessagesForChat(chatId, userId)
                call.respond(HttpStatusCode.OK, ApiResponse.success("Messages loaded successfully.", messages))
            }

            get("/presence/{userId}") {
                val targetUserId = call.parameters["userId"]
                    ?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                    ?: return@get call.respond(
                        HttpStatusCode.BadRequest,
                        ApiResponse.failed("Bad request", "Valid userId is required")
                    )

                val isOnline = chatService.isUserOnline(targetUserId)
                val response = UserPresenceResponse(
                    userId = targetUserId.toString(),
                    isOnline = isOnline,
                    lastSeenAt = if (isOnline) null else chatService.getUserLastSeenAt(targetUserId)
                )

                call.respond(HttpStatusCode.OK, ApiResponse.success("Presence loaded successfully.", response))
            }

            post("/upload") {
                // Dummy upload implementation
                // Would handle multipart form data and return a URL
                call.respond(
                    HttpStatusCode.OK,
                    ApiResponse.success(
                        "Upload completed successfully.",
                        mapOf("url" to "https://example.com/media/dummy.jpg")
                    )
                )
            }
        }
    }
}
