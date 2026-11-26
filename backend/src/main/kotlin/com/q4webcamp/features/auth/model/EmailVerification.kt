package com.q4webcamp.features.auth.model

import java.time.OffsetDateTime
import java.util.UUID

data class EmailVerification(
    val id: UUID,
    val email: String,
    val codeHash: String,
    val type: VerificationType,
    val payload: String?,
    val attemptsLeft: Int,
    val expiresAt: OffsetDateTime,
    val usedAt: OffsetDateTime?,
    val createdAt: OffsetDateTime
)
