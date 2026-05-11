package com.example.chat.features.chat.controller

import com.example.chat.features.chat.websocket.WebSocketHandler
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import io.ktor.websocket.*
import kotlinx.coroutines.isActive
import java.util.UUID

fun Application.webSocketRoutes(
    webSocketHandler: WebSocketHandler
) {
    routing {
        authenticate("auth-jwt") {
            webSocket("/ws") {
                val principal = call.principal<JWTPrincipal>()
                val userIdStr = principal?.payload?.getClaim("userId")?.asString()
                if (userIdStr == null) {
                    close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Unauthorized"))
                    return@webSocket
                }

                val userId = UUID.fromString(userIdStr)
                webSocketHandler.handleConnection(this, userId)
            }
        }
    }
}
