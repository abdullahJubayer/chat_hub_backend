package com.example.chat.features.auth.service

import com.example.chat.features.auth.dto.*
import com.example.chat.features.auth.exception.ConflictException
import com.example.chat.features.auth.exception.ForbiddenException
import com.example.chat.features.auth.exception.NotFoundException
import com.example.chat.features.auth.exception.UnauthorizedException
import com.example.chat.features.auth.model.AuthUserRecord
import com.example.chat.features.auth.repository.AuthRepository
import com.example.chat.features.auth.security.AuthSettings
import com.example.chat.features.auth.security.JwtService
import com.example.chat.features.auth.security.PasswordHasher
import com.example.chat.features.auth.security.RedisTokenService
import com.example.chat.features.auth.utils.requireNotBlank
import com.example.chat.features.auth.utils.validateEmail
import com.example.chat.features.auth.utils.validatePasswordStrength
import java.util.UUID

class AuthService(
    private val authRepository: AuthRepository,
    private val passwordHasher: PasswordHasher,
    private val jwtService: JwtService,
    private val redisTokenService: RedisTokenService,
    private val emailSender: AuthEmailSender,
    private val settings: AuthSettings
) {
    private fun buildAuthResponse(user: AuthUserRecord, refreshToken: String, requiresVerification: Boolean = false): AuthResponse {
        return AuthResponse(
            accessToken = jwtService.createAccessToken(user),
            refreshToken = refreshToken,
            user = user.toDto(),
            requiresEmailVerification = requiresVerification
        )
    }

    suspend fun register(request: RegisterRequest): AuthResponse {
        val email = validateEmail(request.email)
        val fullName = requireNotBlank(request.fullName, "Full name")
        val password = request.password
        validatePasswordStrength(password)

        authRepository.findByEmail(email)?.let {
            throw ConflictException("An account with this email already exists")
        }

        val passwordHash = passwordHasher.hash(password)
        val user = authRepository.createUser(email = email, passwordHash = passwordHash, fullName = fullName)

        return if (settings.requireEmailVerification) {
            val verificationToken = redisTokenService.issueVerificationToken(user)
            emailSender.sendVerificationEmail(user.email, user.fullName, verificationToken.token)
            AuthResponse(
                accessToken = null,
                refreshToken = null,
                user = user.toDto(),
                requiresEmailVerification = true
            )
        } else {
            val refreshToken = redisTokenService.issueRefreshToken(user)
            buildAuthResponse(user, refreshToken.refreshToken)
        }
    }

    suspend fun login(request: LoginRequest, deviceLabel: String? = null): AuthResponse {
        val email = validateEmail(request.email)
        val password = request.password

        val user = authRepository.findByEmail(email) ?: throw UnauthorizedException("Invalid email or password")
        if (settings.requireEmailVerification && !user.isEmailVerified) {
            throw ForbiddenException("Please verify your email before logging in")
        }
        if (!passwordHasher.verify(password, user.passwordHash)) {
            throw UnauthorizedException("Invalid email or password")
        }

        val refreshToken = redisTokenService.issueRefreshToken(user, deviceLabel)
        return buildAuthResponse(user, refreshToken.refreshToken)
    }

    suspend fun refresh(request: RefreshTokenRequest): AuthResponse {
        val currentSession = redisTokenService.consumeRefreshToken(request.refreshToken)
        val user = authRepository.findById(currentSession.userId) ?: throw NotFoundException("User not found")
        if (settings.requireEmailVerification && !user.isEmailVerified) {
            throw ForbiddenException("Please verify your email before refreshing tokens")
        }
        if (user.tokenVersion != currentSession.tokenVersion) {
            redisTokenService.revokeAllSessions(user.id)
            throw UnauthorizedException("Session is no longer valid")
        }

        val rotated = redisTokenService.rotateRefreshToken(request.refreshToken, user)
        return buildAuthResponse(user, rotated.refreshToken)
    }

    fun logout(request: RefreshTokenRequest) {
        runCatching { redisTokenService.revokeRefreshToken(request.refreshToken) }
    }

    suspend fun forgotPassword(request: ForgotPasswordRequest) {
        val email = validateEmail(request.email)
        val user = authRepository.findByEmail(email)
        if (user != null) {
            val resetToken = redisTokenService.issuePasswordResetToken(user)
            emailSender.sendPasswordResetEmail(user.email, user.fullName, resetToken.token)
        }
    }

    suspend fun resetPassword(request: ResetPasswordRequest) {
        validatePasswordStrength(request.newPassword)
        val verifiedToken = redisTokenService.consumePasswordResetToken(request.token)
        val user = authRepository.findById(verifiedToken.userId) ?: throw NotFoundException("User not found")
        if (user.tokenVersion != verifiedToken.tokenVersion) {
            throw UnauthorizedException("Reset token is no longer valid")
        }

        val newHash = passwordHasher.hash(request.newPassword)
        val updatedUser = authRepository.updatePasswordAndIncrementVersion(user.id, newHash)
        redisTokenService.revokeAllSessions(updatedUser.id)
    }

    suspend fun verifyEmail(request: VerifyEmailRequest) {
        val verifiedToken = redisTokenService.consumeVerificationToken(request.token)
        val user = authRepository.findById(verifiedToken.userId) ?: throw NotFoundException("User not found")
        if (user.tokenVersion != verifiedToken.tokenVersion) {
            throw UnauthorizedException("Verification token is no longer valid")
        }
        authRepository.verifyEmail(user.id)
    }

    suspend fun changePassword(userId: UUID, request: ChangePasswordRequest) {
        validatePasswordStrength(request.newPassword)
        val user = authRepository.findById(userId) ?: throw NotFoundException("User not found")
        if (!passwordHasher.verify(request.currentPassword, user.passwordHash)) {
            throw UnauthorizedException("Current password is incorrect")
        }
        val newHash = passwordHasher.hash(request.newPassword)
        val updatedUser = authRepository.updatePasswordAndIncrementVersion(user.id, newHash)
        redisTokenService.revokeAllSessions(updatedUser.id)
    }

    suspend fun me(userId: UUID): UserDto {
        val user = authRepository.findById(userId) ?: throw NotFoundException("User not found")
        return user.toDto()
    }

    suspend fun getAllUsers(): List<UserDto> {
        return authRepository.getAll().map { it.toDto() }
    }
}

