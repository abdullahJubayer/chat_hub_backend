package com.example.chat.features.auth.repository

import com.example.chat.features.auth.exception.NotFoundException
import com.example.chat.features.auth.exception.ConflictException
import com.example.chat.features.auth.model.AuthUserRecord
import com.example.chat.features.auth.utils.normalizeEmail
import com.example.chat.common.models.Users
import kotlinx.coroutines.Dispatchers
import org.jetbrains.exposed.exceptions.ExposedSQLException
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.LocalDateTime
import java.util.UUID

class AuthRepository {
    suspend fun <T> dbQuery(block: suspend () -> T): T =
        newSuspendedTransaction(Dispatchers.IO) { block() }

    private fun findByIdInCurrentTransaction(userId: UUID): AuthUserRecord? {
        return Users.selectAll()
            .where { Users.id eq userId }
            .singleOrNull()
            ?.let(::rowToRecord)
    }

    private fun rowToRecord(row: ResultRow): AuthUserRecord = AuthUserRecord(
        id = row[Users.id].value,
        email = row[Users.email],
        passwordHash = row[Users.passwordHash],
        fullName = row[Users.fullName],
        isEmailVerified = row[Users.isEmailVerified],
        tokenVersion = row[Users.tokenVersion],
        createdAt = row[Users.createdAt],
        updatedAt = row[Users.updatedAt]
    )

    private fun ExposedSQLException.isUsersEmailUniqueViolation(): Boolean {
        val details = (message ?: "").lowercase()
        return sqlState == "23505" && (details.contains("users_email") || details.contains("email"))
    }

    suspend fun createUser(
        email: String,
        passwordHash: String,
        fullName: String
    ): AuthUserRecord = dbQuery {
        val now = LocalDateTime.now()
        val userId = try {
            Users.insertAndGetId {
                it[Users.email] = normalizeEmail(email)
                it[Users.passwordHash] = passwordHash
                it[Users.fullName] = fullName.trim()
                it[Users.isEmailVerified] = false
                it[Users.tokenVersion] = 0
                it[Users.createdAt] = now
                it[Users.updatedAt] = now
            }.value
        } catch (e: ExposedSQLException) {
            if (e.isUsersEmailUniqueViolation()) {
                throw ConflictException("An account with this email already exists")
            }
            throw e
        }
        findByIdInCurrentTransaction(userId) ?: throw IllegalStateException("User was created but could not be loaded")
    }

    suspend fun findByEmail(email: String): AuthUserRecord? = dbQuery {
        Users.selectAll()
            .where { Users.email eq normalizeEmail(email) }
            .singleOrNull()
            ?.let(::rowToRecord)
    }

    suspend fun findById(userId: UUID): AuthUserRecord? = dbQuery {
        findByIdInCurrentTransaction(userId)
    }

    fun findByIdBlocking(userId: UUID): AuthUserRecord? = transaction {
        Users.selectAll()
            .where { Users.id eq userId }
            .singleOrNull()
            ?.let(::rowToRecord)
    }

    suspend fun verifyEmail(userId: UUID): AuthUserRecord = dbQuery {
        val now = LocalDateTime.now()
        val updated = Users.update({ Users.id eq userId }) {
            it[isEmailVerified] = true
            it[updatedAt] = now
        }
        if (updated == 0) throw NotFoundException("User not found")
        findByIdInCurrentTransaction(userId) ?: throw NotFoundException("User not found")
    }

    suspend fun updatePasswordAndIncrementVersion(userId: UUID, newPasswordHash: String): AuthUserRecord = dbQuery {
        val current = findByIdInCurrentTransaction(userId) ?: throw NotFoundException("User not found")
        val now = LocalDateTime.now()
        val updated = Users.update({ Users.id eq userId }) {
            it[passwordHash] = newPasswordHash
            it[tokenVersion] = current.tokenVersion + 1
            it[updatedAt] = now
        }
        if (updated == 0) throw NotFoundException("User not found")
        findByIdInCurrentTransaction(userId) ?: throw NotFoundException("User not found")
    }

    suspend fun incrementTokenVersion(userId: UUID): AuthUserRecord = dbQuery {
        val current = findByIdInCurrentTransaction(userId) ?: throw NotFoundException("User not found")
        val now = LocalDateTime.now()
        val updated = Users.update({ Users.id eq userId }) {
            it[tokenVersion] = current.tokenVersion + 1
            it[updatedAt] = now
        }
        if (updated == 0) throw NotFoundException("User not found")
        findByIdInCurrentTransaction(userId) ?: throw NotFoundException("User not found")
    }

    suspend fun updateUpdatedAt(userId: UUID): AuthUserRecord = dbQuery {
        val now = LocalDateTime.now()
        val updated = Users.update({ Users.id eq userId }) {
            it[updatedAt] = now
        }
        if (updated == 0) throw NotFoundException("User not found")
        findByIdInCurrentTransaction(userId) ?: throw NotFoundException("User not found")
    }

    suspend fun getAll(): List<AuthUserRecord> = dbQuery {
        Users.selectAll()
            .map(::rowToRecord)
    }

    suspend fun allUsersExist(userIds: List<UUID>): Boolean = dbQuery {
        val unique = userIds.distinct()

        Users
            .selectAll()
            .where { Users.id inList unique }
            .count() == unique.size.toLong()
    }

}

