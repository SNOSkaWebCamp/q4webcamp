package com.q4webcamp.features.auth.model

import java.time.OffsetDateTime

data class User(
    val id: Int,
    val email: String,
    val passwordHash: String,
    val role: UserRole,
    val fullName: String,
    val phone: String,
    val isActive: Boolean,
    val emailVerifiedAt: OffsetDateTime? = null,
    val createdAt: OffsetDateTime
)
