package com.example.chat.features.chat.di

import com.example.chat.features.chat.repository.ChatRepository
import com.example.chat.features.chat.service.ChatService
import com.example.chat.features.chat.service.RedisPresenceService
import com.example.chat.features.chat.websocket.WebSocketHandler
import org.koin.dsl.module

val chatModule = module {
    single { ChatRepository() }
    single {
        RedisPresenceService(onMessageReceived = { message ->
            get<WebSocketHandler>().handleIncomingPubSubMessage(message)
        })
    }
    single { ChatService(get(), get()) }
    single { WebSocketHandler(get()) }
}
