package com.example.chat.features.chat.controller

import com.example.chat.features.chat.repository.ChatRepository
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import java.util.UUID

fun Application.chatRoutes(
    chatRepository: ChatRepository
) {
    routing {

        authenticate("auth-jwt") {
            get("/chats") {
                val principal = call.principal<JWTPrincipal>()
                val userId = UUID.fromString(principal!!.payload.getClaim("userId").asString())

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
