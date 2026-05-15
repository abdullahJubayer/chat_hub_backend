package com.example.chat

import com.example.chat.features.auth.controller.authRoutes
import com.example.chat.features.auth.di.authModule
import com.example.chat.features.auth.utils.ErrorResponse
import com.example.chat.features.auth.exception.AuthException
import com.example.chat.features.auth.repository.AuthRepository
import com.example.chat.features.auth.security.AuthSettings
import com.example.chat.features.auth.security.JwtService
import com.example.chat.features.auth.security.configureJwtAuthentication
import com.example.chat.common.config.DatabaseFactory
import com.example.chat.common.config.RedisFactory
import com.example.chat.features.chat.controller.chatRoutes
import com.example.chat.features.chat.controller.webSocketRoutes
import com.example.chat.features.chat.di.chatModule
import com.example.chat.common.models.*
import com.example.chat.features.chat.repository.ChatRepository
import com.example.chat.features.chat.websocket.WebSocketHandler
import io.ktor.serialization.kotlinx.json.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.Authentication
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.plugins.swagger.*
import io.ktor.server.response.respondText
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import io.ktor.http.ContentType
import io.ktor.server.websocket.*
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.transactions.transaction
import org.koin.ktor.plugin.Koin
import kotlinx.serialization.json.Json

fun Application.module() {
    val apiJson = Json { ignoreUnknownKeys = true }

    DatabaseFactory.init()
    RedisFactory.init()

    // Ensure we close resources (DB pool, Redis pool) when the application is stopping
    monitor.subscribe(ApplicationStopping) {
        try {
            DatabaseFactory.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        try {
            RedisFactory.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    transaction {
        SchemaUtils.createMissingTablesAndColumns(Users, Chats, ChatMembers, Messages, MessageReads)
    }

    install(Koin) {
        modules(chatModule, authModule(this@module))
    }

    install(ContentNegotiation) {
        json()
    }

    install(StatusPages) {
        exception<AuthException> { call, cause ->
            call.respondText(
                text = apiJson.encodeToString(ErrorResponse.serializer(), ErrorResponse(message = cause.message)),
                contentType = ContentType.Application.Json,
                status = cause.statusCode
            )
        }
        exception<IllegalArgumentException> { call, cause ->
            call.respondText(
                text = apiJson.encodeToString(ErrorResponse.serializer(), ErrorResponse(message = cause.message ?: "Bad request")),
                contentType = ContentType.Application.Json,
                status = HttpStatusCode.BadRequest
            )
        }
        exception<Throwable> { call, cause ->
            call.respondText(
                text = apiJson.encodeToString(ErrorResponse.serializer(), ErrorResponse(message = "Internal server error")),
                contentType = ContentType.Application.Json,
                status = HttpStatusCode.InternalServerError
            )
        }
    }

    install(WebSockets) {
        pingPeriod = kotlin.time.Duration.parse("15s")
        timeout = kotlin.time.Duration.parse("15s")
        maxFrameSize = Long.MAX_VALUE
        masking = false
    }

    install(Authentication) {
        val authSettings = org.koin.java.KoinJavaComponent.getKoin().get<AuthSettings>()
        val jwtService = org.koin.java.KoinJavaComponent.getKoin().get<JwtService>()
        val authRepository = org.koin.java.KoinJavaComponent.getKoin().get<AuthRepository>()
        configureJwtAuthentication(jwtService, authRepository, authSettings)
    }

    routing {
        get("/") {
            call.respondText("OK")
        }
        get("/v1/api-docs") {
            try {
                val input = javaClass.classLoader.getResourceAsStream("documentation.yaml")
                    ?: throw IllegalStateException("documentation.yaml resource not found")
                val yamlText = input.bufferedReader().use { it.readText() }

                // Parse YAML and write as JSON
                val yamlMapper = ObjectMapper(YAMLFactory())
                val tree = yamlMapper.readTree(yamlText)
                val jsonMapper = ObjectMapper()
                val json = jsonMapper.writeValueAsString(tree)

                call.respondText(json, ContentType.Application.Json)
            } catch (e: Exception) {
                // Fallback: serve raw YAML with YAML content type if conversion fails
                val raw = javaClass.classLoader.getResource("documentation.yaml")?.readText()
                    ?: ""
                call.respondText(raw, ContentType.parse("application/x-yaml"))
            }
        }

        swaggerUI(path = "swagger", swaggerFile = "documentation.yaml")
    }

    val authRepository = org.koin.java.KoinJavaComponent.getKoin().get<AuthRepository>()
    val chatRepository = org.koin.java.KoinJavaComponent.getKoin().get<ChatRepository>()
    val webSocketHandler = org.koin.java.KoinJavaComponent.getKoin().get<WebSocketHandler>()
    val authService = org.koin.java.KoinJavaComponent.getKoin().get<com.example.chat.features.auth.service.AuthService>()

    authRoutes(authService)
    chatRoutes(authRepository, chatRepository)
    webSocketRoutes(webSocketHandler)
}
