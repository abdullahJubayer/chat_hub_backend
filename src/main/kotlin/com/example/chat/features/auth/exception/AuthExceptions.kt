package com.example.chat.features.auth.exception

import io.ktor.http.HttpStatusCode

open class AuthException(
    val statusCode: HttpStatusCode,
    override val message: String
) : RuntimeException(message)

class ValidationException(message: String) : AuthException(HttpStatusCode.BadRequest, message)
class ConflictException(message: String) : AuthException(HttpStatusCode.Conflict, message)
class UnauthorizedException(message: String) : AuthException(HttpStatusCode.Unauthorized, message)
class ForbiddenException(message: String) : AuthException(HttpStatusCode.Forbidden, message)
class NotFoundException(message: String) : AuthException(HttpStatusCode.NotFound, message)


