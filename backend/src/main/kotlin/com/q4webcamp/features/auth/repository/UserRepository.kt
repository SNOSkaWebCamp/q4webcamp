package com.q4webcamp.features.auth.repository

import com.q4webcamp.features.auth.model.User
import com.q4webcamp.features.auth.model.UserRole

interface UserRepository {
    fun findByEmail(email: String): User?
    fun findById(id: Int): User?
    fun create(
        email: String,
        passwordHash: String,
        role: UserRole,
        fullName: String,
        phone: String
    ): User
}
