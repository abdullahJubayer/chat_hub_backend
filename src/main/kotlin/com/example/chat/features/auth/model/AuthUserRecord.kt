package com.example.chat.features.auth.model

import com.example.chat.features.auth.dto.UserDto
import java.time.LocalDateTime
import java.util.UUID

data class AuthUserRecord(
    val id: UUID,
    val email: String,
    val passwordHash: String,
    val fullName: String,
    val isEmailVerified: Boolean,
    val tokenVersion: Int,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime
) {
    fun toDto() = UserDto(
        id = id.toString(),
        email = email,
        fullName = fullName,
        isEmailVerified = isEmailVerified,
        createdAt = createdAt.toString(),
        updatedAt = updatedAt.toString()
    )
}

