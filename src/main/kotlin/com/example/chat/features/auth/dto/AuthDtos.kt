package com.example.chat.features.auth.dto

import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequest(
    val email: String,
    val fullName: String,
    val password: String
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String
)

@Serializable
data class RefreshTokenRequest(
    val refreshToken: String
)

@Serializable
data class ForgotPasswordRequest(
    val email: String
)

@Serializable
data class ResetPasswordRequest(
    val token: String,
    val newPassword: String
)

@Serializable
data class VerifyEmailRequest(
    val token: String
)

@Serializable
data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String
)

@Serializable
data class UserDto(
    val id: String,
    val email: String,
    val fullName: String,
    val isEmailVerified: Boolean,
    val createdAt: String,
    val updatedAt: String
)

@Serializable
data class AuthResponse(
    val accessToken: String?,
    val refreshToken: String?,
    val user: UserDto,
    val requiresEmailVerification: Boolean = false
)

