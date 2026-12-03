package com.q4webcamp.features.auth.repository

import java.time.OffsetDateTime

interface RefreshTokenRepository {
    fun create(userId: Int, tokenHash: String, expiresAt: OffsetDateTime)
    fun rotate(
        tokenHash: String,
        now: OffsetDateTime,
        newTokenHash: String,
        newExpiresAt: OffsetDateTime
    ): Int?
    fun revoke(tokenHash: String, now: OffsetDateTime): Boolean
    fun revokeAllForUser(userId: Int, now: OffsetDateTime): Int
}
