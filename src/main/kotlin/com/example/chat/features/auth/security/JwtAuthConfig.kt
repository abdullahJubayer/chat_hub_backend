package com.example.chat.features.auth.security

import com.example.chat.features.auth.repository.AuthRepository
import io.ktor.server.auth.AuthenticationConfig
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import java.util.UUID

fun AuthenticationConfig.configureJwtAuthentication(
    jwtService: JwtService,
    authRepository: AuthRepository,
    settings: AuthSettings
) {
    jwt("auth-jwt") {
        realm = settings.realm
        verifier(jwtService.verifier())
        validate { credential ->
            val userId = credential.payload.getClaim("userId").asString() ?: return@validate null
            val email = credential.payload.getClaim("email").asString() ?: return@validate null
            val tokenVersion = credential.payload.getClaim("tokenVersion").asInt() ?: return@validate null
            val type = credential.payload.getClaim("type").asString() ?: return@validate null
            if (type != "access") return@validate null

            val user = authRepository.findByIdBlocking(UUID.fromString(userId)) ?: return@validate null
            if (user.email != email) return@validate null
            if (user.tokenVersion != tokenVersion) return@validate null
            if (settings.requireEmailVerification && !user.isEmailVerified) return@validate null

            JWTPrincipal(credential.payload)
        }
    }
}

