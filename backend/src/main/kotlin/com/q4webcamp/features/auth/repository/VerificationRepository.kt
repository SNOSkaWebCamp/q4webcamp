package com.q4webcamp.features.auth.repository

import com.q4webcamp.features.auth.model.EmailVerification
import com.q4webcamp.features.auth.model.VerificationType
import java.time.OffsetDateTime
import java.util.UUID

interface VerificationRepository {
    fun create(
        email: String,
        codeHash: String,
        type: VerificationType,
        payload: String?,
        expiresAt: OffsetDateTime
    ): EmailVerification

    fun findById(id: UUID): EmailVerification?

    fun findActive(email: String, type: VerificationType): EmailVerification?

    fun decrementAttempts(id: UUID): Int

    fun markUsed(id: UUID): Boolean
}
