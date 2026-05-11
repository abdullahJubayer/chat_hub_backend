package com.example.chat.features.auth.security

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import com.example.chat.features.auth.model.AuthUserRecord
import java.time.Instant
import java.util.Date

class JwtService(
    private val settings: AuthSettings
) {
    private val algorithm = Algorithm.HMAC256(settings.accessTokenSecret)

    fun verifier(): JWTVerifier = JWT
        .require(algorithm)
        .withIssuer(settings.issuer)
        .withAudience(settings.audience)
        .withClaim("type", "access")
        .build()

    fun createAccessToken(user: AuthUserRecord): String {
        val now = Instant.now()
        val expiry = now.plusSeconds(settings.accessTokenExpiryMinutes * 60)
        return JWT.create()
            .withIssuer(settings.issuer)
            .withAudience(settings.audience)
            .withIssuedAt(Date.from(now))
            .withExpiresAt(Date.from(expiry))
            .withSubject(user.id.toString())
            .withClaim("type", "access")
            .withClaim("userId", user.id.toString())
            .withClaim("email", user.email)
            .withClaim("tokenVersion", user.tokenVersion)
            .sign(algorithm)
    }
}

