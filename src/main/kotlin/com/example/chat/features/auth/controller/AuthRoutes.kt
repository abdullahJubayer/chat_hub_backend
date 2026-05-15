package com.example.chat.features.auth.controller

import com.example.chat.features.auth.dto.*
import com.example.chat.features.auth.exception.UnauthorizedException
import com.example.chat.features.auth.service.AuthService
import com.example.chat.features.auth.utils.ApiResponse
import com.example.chat.features.auth.utils.MessageResponse
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.principal
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.post
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import java.util.UUID

fun Application.authRoutes(authService: AuthService) {
    routing {
        post("/auth/register") {
            val request = call.receive<RegisterRequest>()
            val result = authService.register(request)
            val status = if (result.requiresEmailVerification) HttpStatusCode.Created else HttpStatusCode.OK
            val message = if (result.requiresEmailVerification) {
                "Registration successful. Please verify your email to activate the account."
            } else {
                "Registration successful."
            }
            call.respond(status, ApiResponse.success(message, result))
        }

        post("/auth/login") {
            val request = call.receive<LoginRequest>()
            val deviceLabel = call.request.headers["User-Agent"]?.take(255)
            val result = authService.login(request, deviceLabel)
            call.respond(HttpStatusCode.OK, ApiResponse.success("Login successful.", result))
        }

        post("/auth/refresh") {
            val request = call.receive<RefreshTokenRequest>()
            val result = authService.refresh(request)
            call.respond(HttpStatusCode.OK, ApiResponse.success("Token refreshed successfully.", result))
        }

        post("/auth/logout") {
            val request = call.receive<RefreshTokenRequest>()
            authService.logout(request)
            call.respond(HttpStatusCode.OK, ApiResponse.success<MessageResponse>("Logout successful."))
        }

        post("/auth/forgot-password") {
            val request = call.receive<ForgotPasswordRequest>()
            authService.forgotPassword(request)
            call.respond(HttpStatusCode.OK, ApiResponse.success<MessageResponse>("If the account exists, a password reset email has been sent."))
        }

        post("/auth/reset-password") {
            val request = call.receive<ResetPasswordRequest>()
            authService.resetPassword(request)
            call.respond(HttpStatusCode.OK, ApiResponse.success<MessageResponse>("Password reset successful."))
        }

        post("/auth/verify-email") {
            val request = call.receive<VerifyEmailRequest>()
            authService.verifyEmail(request)
            call.respond(HttpStatusCode.OK, ApiResponse.success<MessageResponse>("Email verified successfully."))
        }

        authenticate("auth-jwt") {
            post("/auth/change-password") {
                val request = call.receive<ChangePasswordRequest>()
                val principal = call.principal<JWTPrincipal>()
                val userId = UUID.fromString(principal?.payload?.getClaim("userId")?.asString() ?: throw UnauthorizedException("Missing userId claim"))
                authService.changePassword(userId, request)
                call.respond(HttpStatusCode.OK, ApiResponse.success<MessageResponse>("Password changed successfully."))
            }

            get("/auth/me") {
                val principal = call.principal<JWTPrincipal>()
                val userId = UUID.fromString(principal?.payload?.getClaim("userId")?.asString() ?: throw UnauthorizedException("Missing userId claim"))
                val user = authService.me(userId)
                call.respond(HttpStatusCode.OK, ApiResponse.success("Current user loaded.", user))
            }

            get("/auth/users") {
                val users = authService.getAllUsers()
                call.respond(HttpStatusCode.OK, ApiResponse.success("All users retrieved.", users))
            }
        }
    }
}

