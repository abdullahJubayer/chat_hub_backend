package com.example.chat.features.chat.websocket

import com.example.chat.features.chat.service.ChatService
import io.ktor.server.websocket.*
import io.ktor.websocket.*
import kotlinx.coroutines.channels.consumeEach
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.UUID

class WebSocketHandler(
    private val chatService: ChatService
) {
    private val json = Json { ignoreUnknownKeys = true }
    
    // Map of userId to their active WebSocketSession on this instance.
    // Reconnect replaces the previous session for the same user.
    private val sessions =
        ConcurrentHashMap<String, DefaultWebSocketServerSession>()
    // Dedicated scope for background work (sending messages etc.). Using a SupervisorJob
    // prevents a single failing send from cancelling other coroutines.
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun handleIncomingPubSubMessage(message: String) {
        try {
            val pubSubEvent = json.decodeFromString<RedisPubSubEvent>(message)
            val eventJson = json.encodeToString(pubSubEvent.event)
            
            pubSubEvent.targetUserIds.forEach { userId ->
                sessions[userId]?.let { session ->
                    scope.launch {
                        try {
                            // Attempt to send; if the session is already closed this will throw
                            session.send(Frame.Text(eventJson))
                        } catch (e: Exception) {
                            // Log and continue; don't let one failing session cancel others
                            e.printStackTrace()
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun handleConnection(session: DefaultWebSocketServerSession, userId: UUID) {
        val userIdStr = userId.toString()

        // Replace any previous session for this user. Only notify online on a true transition.
        val previousSession = sessions.put(userIdStr, session)
        if (previousSession == null) {
            try {
                chatService.notifyUserOnline(userId)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        } else if (previousSession !== session) {
            try {
                previousSession.close(
                    CloseReason(
                        CloseReason.Codes.NORMAL,
                        "Replaced by a newer connection"
                    )
                )
            } catch (_: Exception) {
                // Ignore close failures; old connection will eventually terminate.
            }
        }
        
        try {
            session.incoming.consumeEach { frame ->
                if (frame is Frame.Text) {
                    val text = frame.readText()
                    try {
                        val event = json.decodeFromString<WebSocketEvent>(text)
                        chatService.handleClientMessage(userId, event)
                    } catch (_: Exception) {
                        session.send(Frame.Text("{\"error\":\"Invalid message format\"}"))
                    }
                }
            }
        } finally {
            // Remove only if this session is still the mapped active session for the user.
            val removedActive = sessions.remove(userIdStr, session)
            if (removedActive) {
                try {
                    chatService.notifyUserOffline(userId)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
}
