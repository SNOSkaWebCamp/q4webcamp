package com.q4webcamp.features.auth.repository

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.javatime.CurrentTimestampWithTimeZone
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import org.jetbrains.exposed.v1.json.jsonb

object EmailVerificationsTable : Table("email_verifications") {
    val id = javaUUID("id")
    val email = varchar("email", 255)
    val codeHash = varchar("code_hash", 255)
    val type = varchar("type", 50)
    val payload = jsonb<String>(
        "payload",
        { it },
        { it }
    ).nullable()
    val attemptsLeft = integer("attempts_left").default(5)
    val expiresAt = timestampWithTimeZone("expires_at")
    val usedAt = timestampWithTimeZone("used_at").nullable()
    val createdAt = timestampWithTimeZone("created_at")
        .defaultExpression(CurrentTimestampWithTimeZone)

    override val primaryKey = PrimaryKey(id)
}
