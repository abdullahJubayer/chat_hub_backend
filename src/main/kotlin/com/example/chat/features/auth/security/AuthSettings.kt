package com.example.chat.features.auth.security

import io.ktor.server.config.ApplicationConfig

data class AuthSettings(
    val accessTokenSecret: String,
    val issuer: String,
    val audience: String,
    val realm: String,
    val publicBaseUrl: String,
    val requireEmailVerification: Boolean,
    val accessTokenExpiryMinutes: Long = 30,
    val refreshTokenExpiryDays: Long = 30,
    val passwordHashCost: Int = 12
) {
    companion object {
        fun from(config: ApplicationConfig): AuthSettings {
            fun read(name: String, envName: String, default: String? = null): String {
                val configValue = config.propertyOrNull(name)?.getString()?.takeIf { it.isNotBlank() }
                val envValue = System.getenv(envName)?.takeIf { it.isNotBlank() }
                return configValue ?: envValue ?: default ?: error("Missing required auth setting: $name / $envName")
            }

            fun readBoolean(name: String, envName: String, default: Boolean): Boolean {
                val configValue = config.propertyOrNull(name)?.getString()?.takeIf { it.isNotBlank() }?.toBooleanStrictOrNull()
                val envValue = System.getenv(envName)?.takeIf { it.isNotBlank() }?.toBooleanStrictOrNull()
                return configValue ?: envValue ?: default
            }

            return AuthSettings(
                accessTokenSecret = read("auth.jwt.secret", "JWT_SECRET", "change-me-in-production"),
                issuer = read("auth.jwt.issuer", "JWT_ISSUER", "chat-backend"),
                audience = read("auth.jwt.audience", "JWT_AUDIENCE", "chat-frontend"),
                realm = read("auth.jwt.realm", "JWT_REALM", "Chat API"),
                publicBaseUrl = read("auth.public-base-url", "PUBLIC_BASE_URL", "http://192.168.143.6:8080"),
                requireEmailVerification = readBoolean("auth.require-email-verification", "AUTH_REQUIRE_EMAIL_VERIFICATION", false)
            )
        }
    }
}

