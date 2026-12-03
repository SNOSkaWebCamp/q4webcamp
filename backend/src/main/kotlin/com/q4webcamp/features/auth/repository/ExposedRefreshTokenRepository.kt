package com.q4webcamp.features.auth.repository

import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.OffsetDateTime

class ExposedRefreshTokenRepository : RefreshTokenRepository {
    override fun create(userId: Int, tokenHash: String, expiresAt: OffsetDateTime) {
        RefreshTokensTable.insert { row ->
            row[RefreshTokensTable.userId] = userId
            row[RefreshTokensTable.tokenHash] = tokenHash
            row[RefreshTokensTable.expiresAt] = expiresAt
        }
    }

    override fun rotate(
        tokenHash: String,
        now: OffsetDateTime,
        newTokenHash: String,
        newExpiresAt: OffsetDateTime
    ): Int? {
        val activeToken = RefreshTokensTable.selectAll()
            .where {
                (RefreshTokensTable.tokenHash eq tokenHash) and
                    (RefreshTokensTable.revokedAt.isNull()) and
                    (RefreshTokensTable.expiresAt greater now)
            }
            .singleOrNull() ?: return null
        val tokenId = activeToken[RefreshTokensTable.id]
        val userId = activeToken[RefreshTokensTable.userId]
        val updatedRows = RefreshTokensTable.update({
            (RefreshTokensTable.id eq tokenId) and
                (RefreshTokensTable.revokedAt.isNull()) and
                (RefreshTokensTable.expiresAt greater now)
        }) { row ->
            row[RefreshTokensTable.revokedAt] = now
        }
        if (updatedRows == 0) return null
        create(userId, newTokenHash, newExpiresAt)
        return userId
    }

    override fun revoke(tokenHash: String, now: OffsetDateTime): Boolean =
        RefreshTokensTable.update({
            (RefreshTokensTable.tokenHash eq tokenHash) and RefreshTokensTable.revokedAt.isNull()
        }) { row ->
            row[RefreshTokensTable.revokedAt] = now
        } > 0

    override fun revokeAllForUser(userId: Int, now: OffsetDateTime): Int =
        RefreshTokensTable.update({
            (RefreshTokensTable.userId eq userId) and RefreshTokensTable.revokedAt.isNull()
        }) { row ->
            row[RefreshTokensTable.revokedAt] = now
        }
}
