package com.q4webcamp.features.auth.repository

import com.q4webcamp.features.auth.model.EmailVerification
import com.q4webcamp.features.auth.model.VerificationType
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.minus
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.OffsetDateTime
import java.util.UUID

class ExposedVerificationRepository : VerificationRepository {

    override fun create(
        email: String,
        codeHash: String,
        type: VerificationType,
        payload: String?,
        expiresAt: OffsetDateTime
    ): EmailVerification {
        val cleanEmail = email.trim().lowercase()
        val generatedId = UUID.randomUUID()

        EmailVerificationsTable.insert { row ->
            row[id] = generatedId
            row[EmailVerificationsTable.email] = cleanEmail
            row[EmailVerificationsTable.codeHash] = codeHash
            row[EmailVerificationsTable.type] = type.name
            row[EmailVerificationsTable.payload] = payload
            row[attemptsLeft] = 5
            row[EmailVerificationsTable.expiresAt] = expiresAt
        }

        return findById(generatedId)
            ?: throw IllegalStateException("Не удалось найти созданную запись верификации: $generatedId")
    }

    override fun findById(id: UUID): EmailVerification? {
        return EmailVerificationsTable
            .selectAll()
            .where { EmailVerificationsTable.id eq id }
            .singleOrNull()
            ?.let { toEmailVerification(it) }
    }

    override fun findActive(email: String, type: VerificationType): EmailVerification? {
        val cleanEmail = email.trim().lowercase()
        val now = OffsetDateTime.now()

        return EmailVerificationsTable
            .selectAll()
            .where {
                (EmailVerificationsTable.email.lowerCase() eq cleanEmail) and
                (EmailVerificationsTable.type eq type.name) and
                EmailVerificationsTable.usedAt.isNull() and
                (EmailVerificationsTable.expiresAt greater now) and
                (EmailVerificationsTable.attemptsLeft greater 0)
            }
            .orderBy(EmailVerificationsTable.createdAt to SortOrder.DESC)
            .limit(1)
            .singleOrNull()
            ?.let { toEmailVerification(it) }
    }

    override fun decrementAttempts(id: UUID): Int {
        val now = OffsetDateTime.now()
        val updatedRows = EmailVerificationsTable.update({
            (EmailVerificationsTable.id eq id) and
            (EmailVerificationsTable.attemptsLeft greater 0) and
            EmailVerificationsTable.usedAt.isNull() and
            (EmailVerificationsTable.expiresAt greater now)
        }) { row ->
            row.update(EmailVerificationsTable.attemptsLeft, EmailVerificationsTable.attemptsLeft - 1)
        }

        return if (updatedRows > 0) {
            findById(id)?.attemptsLeft ?: 0
        } else {
            0
        }
    }

    override fun markUsed(id: UUID): Boolean {
        val now = OffsetDateTime.now()
        val updatedRows = EmailVerificationsTable.update({
            (EmailVerificationsTable.id eq id) and
            EmailVerificationsTable.usedAt.isNull() and
            (EmailVerificationsTable.expiresAt greater now) and
            (EmailVerificationsTable.attemptsLeft greater 0)
        }) { row ->
            row[usedAt] = now
        }
        return updatedRows > 0
    }

    private fun toEmailVerification(row: ResultRow): EmailVerification {
        return EmailVerification(
            id = row[EmailVerificationsTable.id],
            email = row[EmailVerificationsTable.email],
            codeHash = row[EmailVerificationsTable.codeHash],
            type = VerificationType.valueOf(row[EmailVerificationsTable.type]),
            payload = row[EmailVerificationsTable.payload],
            attemptsLeft = row[EmailVerificationsTable.attemptsLeft],
            expiresAt = row[EmailVerificationsTable.expiresAt],
            usedAt = row[EmailVerificationsTable.usedAt],
            createdAt = row[EmailVerificationsTable.createdAt]
        )
    }
}
