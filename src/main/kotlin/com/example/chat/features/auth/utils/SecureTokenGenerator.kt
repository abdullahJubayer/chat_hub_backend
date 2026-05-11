package com.example.chat.features.auth.utils

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.*

object SecureTokenGenerator {
    private val random = SecureRandom()
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder = Base64.getUrlDecoder()

    fun generateToken(bytes: Int = 32): String {
        val randomBytes = ByteArray(bytes)
        random.nextBytes(randomBytes)
        return encoder.encodeToString(randomBytes)
    }

    fun newTokenId(): String = UUID.randomUUID().toString()

    fun newSecret(): String = generateToken(32)

    fun hash(secret: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hashBytes = digest.digest(secret.toByteArray())
        return encoder.encodeToString(hashBytes)
    }

    fun encodeToken(tokenId: String, secret: String): String {
        return "$tokenId.$secret"
    }

    fun decodeToken(token: String): Pair<String, String> {
        val parts = token.split(".")
        if (parts.size != 2) throw IllegalArgumentException("Invalid token format")
        return Pair(parts[0], parts[1])
    }
}
