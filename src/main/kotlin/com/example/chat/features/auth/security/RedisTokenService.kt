package com.example.chat.features.auth.security

import com.example.chat.features.auth.exception.AuthException
import com.example.chat.features.auth.exception.UnauthorizedException
import com.example.chat.features.auth.model.AuthUserRecord
import com.example.chat.features.auth.utils.SecureTokenGenerator
import com.example.chat.common.config.RedisFactory
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import redis.clients.jedis.params.SetParams
import java.time.Duration
import java.time.Instant
import java.util.UUID

private enum class TokenPurpose(val redisPrefix: String) {
    REFRESH("auth:refresh"),
    VERIFY_EMAIL("auth:verify-email"),
    RESET_PASSWORD("auth:reset-password")
}

@Serializable
private data class StoredTokenRecord(
    val purpose: String,
    val userId: String,
    val email: String,
    val tokenVersion: Int,
    val secretHash: String,
    val sessionId: String,
    val createdAtEpochSeconds: Long,
    val deviceLabel: String? = null
)

data class RefreshTokenResult(
    val refreshToken: String,
    val sessionId: String,
    val expiresAt: Instant
)

data class OneTimeTokenResult(
    val token: String,
    val expiresAt: Instant
)

data class VerifiedStoredToken(
    val userId: UUID,
    val email: String,
    val tokenVersion: Int,
    val sessionId: String,
    val deviceLabel: String?,
    val purpose: String
)

class RedisTokenService(
    private val settings: AuthSettings,
    private val json: Json = Json { ignoreUnknownKeys = true }
) {
    private val refreshTtlSeconds = Duration.ofDays(settings.refreshTokenExpiryDays).seconds
    private val oneTimeTtlSeconds = Duration.ofMinutes(30).seconds

    private fun tokenKey(purpose: TokenPurpose, tokenId: String) = "${purpose.redisPrefix}:$tokenId"
    private fun userSessionsKey(userId: UUID) = "auth:user-sessions:$userId"

    private fun nowSeconds(): Long = Instant.now().epochSecond

    private fun encode(tokenId: String, secret: String): String = SecureTokenGenerator.encodeToken(tokenId, secret)

    private fun decode(token: String): Pair<String, String> = SecureTokenGenerator.decodeToken(token)

    private fun hash(secret: String): String = SecureTokenGenerator.hash(secret)

    private fun toStoredRecord(
        purpose: TokenPurpose,
        user: AuthUserRecord,
        tokenId: String,
        secretHash: String,
        deviceLabel: String? = null
    ) = StoredTokenRecord(
        purpose = purpose.name,
        userId = user.id.toString(),
        email = user.email,
        tokenVersion = user.tokenVersion,
        secretHash = secretHash,
        sessionId = tokenId,
        createdAtEpochSeconds = nowSeconds(),
        deviceLabel = deviceLabel
    )

    private fun decodeStoredRecord(jsonValue: String): StoredTokenRecord = json.decodeFromString(StoredTokenRecord.serializer(), jsonValue)

    private fun sessionResult(record: StoredTokenRecord, secret: String, ttlSeconds: Long): RefreshTokenResult {
        return RefreshTokenResult(
            refreshToken = encode(record.sessionId, secret),
            sessionId = record.sessionId,
            expiresAt = Instant.ofEpochSecond(record.createdAtEpochSeconds + ttlSeconds)
        )
    }

    fun issueRefreshToken(user: AuthUserRecord, deviceLabel: String? = null): RefreshTokenResult {
        val tokenId = SecureTokenGenerator.newTokenId()
        val secret = SecureTokenGenerator.newSecret()
        val record = toStoredRecord(TokenPurpose.REFRESH, user, tokenId, hash(secret), deviceLabel)
        val key = tokenKey(TokenPurpose.REFRESH, tokenId)
        val payload = json.encodeToString(StoredTokenRecord.serializer(), record)

        RedisFactory.pool.resource.use { jedis ->
            jedis.set(key, payload, SetParams().ex(refreshTtlSeconds))
            jedis.sadd(userSessionsKey(user.id), tokenId)
            jedis.expire(userSessionsKey(user.id), refreshTtlSeconds)
        }

        return sessionResult(record, secret, refreshTtlSeconds)
    }

    fun consumeRefreshToken(rawRefreshToken: String): VerifiedStoredToken {
        val (tokenId, secret) = decode(rawRefreshToken)
        val key = tokenKey(TokenPurpose.REFRESH, tokenId)
        RedisFactory.pool.resource.use { jedis ->
            val payload = jedis.get(key) ?: throw UnauthorizedException("Refresh token is invalid or expired")
            val record = decodeStoredRecord(payload)
            if (record.purpose != TokenPurpose.REFRESH.name || record.secretHash != hash(secret)) {
                val tx = jedis.multi()
                tx.del(key)
                if (record.userId.isNotBlank()) {
                    tx.srem(userSessionsKey(UUID.fromString(record.userId)), tokenId)
                }
                tx.exec()
                throw UnauthorizedException("Refresh token is invalid or expired")
            }
            return VerifiedStoredToken(
                userId = UUID.fromString(record.userId),
                email = record.email,
                tokenVersion = record.tokenVersion,
                sessionId = record.sessionId,
                deviceLabel = record.deviceLabel,
                purpose = record.purpose
            )
        }
    }

    fun rotateRefreshToken(rawRefreshToken: String, currentUser: AuthUserRecord): RefreshTokenResult {
        val (tokenId, secret) = decode(rawRefreshToken)
        val key = tokenKey(TokenPurpose.REFRESH, tokenId)
        val userSessionsKey = userSessionsKey(currentUser.id)

        RedisFactory.pool.resource.use { jedis ->
            jedis.watch(key)
            val payload = jedis.get(key) ?: run {
                jedis.unwatch()
                throw UnauthorizedException("Refresh token is invalid or expired")
            }
            val record = decodeStoredRecord(payload)
            if (record.purpose != TokenPurpose.REFRESH.name || record.userId != currentUser.id.toString()) {
                jedis.unwatch()
                throw UnauthorizedException("Refresh token is invalid or expired")
            }
            if (record.tokenVersion != currentUser.tokenVersion) {
                val tx = jedis.multi()
                tx.del(key)
                tx.srem(userSessionsKey, tokenId)
                tx.exec()
                throw UnauthorizedException("Session is no longer valid")
            }
            if (record.secretHash != hash(secret)) {
                val tx = jedis.multi()
                tx.del(key)
                tx.srem(userSessionsKey, tokenId)
                tx.exec()
                throw UnauthorizedException("Refresh token reuse detected")
            }

            val newSecret = SecureTokenGenerator.newSecret()
            val updatedRecord = record.copy(secretHash = hash(newSecret), tokenVersion = currentUser.tokenVersion, createdAtEpochSeconds = nowSeconds())
            val tx = jedis.multi()
            tx.set(key, json.encodeToString(StoredTokenRecord.serializer(), updatedRecord))
            tx.expire(key, refreshTtlSeconds)
            tx.expire(userSessionsKey, refreshTtlSeconds)
            tx.exec() ?: throw AuthException(io.ktor.http.HttpStatusCode.Conflict, "Could not rotate refresh token")
            return sessionResult(updatedRecord, newSecret, refreshTtlSeconds)
        }
    }

    fun revokeRefreshToken(rawRefreshToken: String) {
        val (tokenId, _) = decode(rawRefreshToken)
        val key = tokenKey(TokenPurpose.REFRESH, tokenId)
        RedisFactory.pool.resource.use { jedis ->
            val payload = jedis.get(key) ?: return
            val record = decodeStoredRecord(payload)
            val tx = jedis.multi()
            tx.del(key)
            if (record.userId.isNotBlank()) {
                tx.srem(userSessionsKey(UUID.fromString(record.userId)), tokenId)
            }
            tx.exec()
        }
    }

    fun revokeAllSessions(userId: UUID) {
        RedisFactory.pool.resource.use { jedis ->
            val sessionsKey = userSessionsKey(userId)
            val sessionIds = jedis.smembers(sessionsKey)
            val tx = jedis.multi()
            sessionIds.forEach { sessionId -> tx.del(tokenKey(TokenPurpose.REFRESH, sessionId)) }
            tx.del(sessionsKey)
            tx.exec()
        }
    }

    fun issueVerificationToken(user: AuthUserRecord): OneTimeTokenResult = issueOneTimeToken(TokenPurpose.VERIFY_EMAIL, user)
    fun issuePasswordResetToken(user: AuthUserRecord): OneTimeTokenResult = issueOneTimeToken(TokenPurpose.RESET_PASSWORD, user)

    private fun issueOneTimeToken(purpose: TokenPurpose, user: AuthUserRecord): OneTimeTokenResult {
        val tokenId = SecureTokenGenerator.newTokenId()
        val secret = SecureTokenGenerator.newSecret()
        val record = toStoredRecord(purpose, user, tokenId, hash(secret))
        val key = tokenKey(purpose, tokenId)
        val payload = json.encodeToString(StoredTokenRecord.serializer(), record)
        RedisFactory.pool.resource.use { jedis ->
            jedis.set(key, payload, SetParams().ex(oneTimeTtlSeconds))
        }
        return OneTimeTokenResult(
            token = encode(tokenId, secret),
            expiresAt = Instant.ofEpochSecond(record.createdAtEpochSeconds + oneTimeTtlSeconds)
        )
    }

    fun consumeVerificationToken(rawToken: String): VerifiedStoredToken = consumeOneTimeToken(TokenPurpose.VERIFY_EMAIL, rawToken)
    fun consumePasswordResetToken(rawToken: String): VerifiedStoredToken = consumeOneTimeToken(TokenPurpose.RESET_PASSWORD, rawToken)

    private fun consumeOneTimeToken(purpose: TokenPurpose, rawToken: String): VerifiedStoredToken {
        val (tokenId, secret) = decode(rawToken)
        val key = tokenKey(purpose, tokenId)
        RedisFactory.pool.resource.use { jedis ->
            jedis.watch(key)
            val payload = jedis.get(key) ?: run {
                jedis.unwatch()
                throw UnauthorizedException("Token is invalid or expired")
            }
            val record = decodeStoredRecord(payload)
            if (record.purpose != purpose.name || record.secretHash != hash(secret)) {
                val tx = jedis.multi()
                tx.del(key)
                tx.exec()
                throw UnauthorizedException("Token is invalid or expired")
            }
            val tx = jedis.multi()
            tx.del(key)
            if (tx.exec() == null) {
                throw UnauthorizedException("Token is invalid or expired")
            }
            return VerifiedStoredToken(
                userId = UUID.fromString(record.userId),
                email = record.email,
                tokenVersion = record.tokenVersion,
                sessionId = record.sessionId,
                deviceLabel = record.deviceLabel,
                purpose = record.purpose
            )
        }
    }
}

