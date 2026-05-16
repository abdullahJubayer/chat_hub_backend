package com.example.chat.features.auth.utils

import kotlinx.serialization.Serializable

@Serializable
data class ApiResponse<T>(
    val success: Boolean,
    val message: String,
    val data: T? = null
) {
    companion object {
        fun success(message: String): ApiResponse<Unit> =
            ApiResponse(true, message, null)

        fun <T> success(message: String, data: T? = null): ApiResponse<T> =
            ApiResponse(true, message, data)
        
        fun failed(message: String): ApiResponse<List<String>> =
            ApiResponse(false, message, emptyList())

        fun failed(message: String, error: String): ApiResponse<List<String>> =
            ApiResponse(false, message, listOf(error))

        fun failed(message: String, errors: List<String>): ApiResponse<List<String>> =
            ApiResponse(false, message, errors)

        fun error(message: String): ApiResponse<List<String>> =
            failed(message)

        fun error(message: String, error: String): ApiResponse<List<String>> =
            failed(message, error)

        fun error(message: String, errors: List<String>): ApiResponse<List<String>> =
            failed(message, errors)
    }
}

@Serializable
data class MessageResponse(val message: String)


fun normalizeEmail(email: String): String = email.trim().lowercase()

fun validateEmail(email: String): String {
    val trimmed = normalizeEmail(email)
    if (!trimmed.matches(Regex("^[A-Za-z0-9+_.-]+@(.+)$"))) {
        throw IllegalArgumentException("Invalid email format")
    }
    return trimmed
}

fun requireNotBlank(value: String?, fieldName: String): String {
    if (value.isNullOrBlank()) {
        throw IllegalArgumentException("$fieldName cannot be blank")
    }
    return value.trim()
}

fun validatePasswordStrength(password: String) {
    if (password.length < 8) {
        throw IllegalArgumentException("Password must be at least 8 characters long")
    }
}
