package com.q4webcamp.features.auth.dto

import com.q4webcamp.features.auth.model.User
import kotlinx.serialization.Serializable

@Serializable
data class RegisterStartRequest(
    val email: String,
    val password: String,
    val fullName: String,
    val phone: String
)

@Serializable
data class RegisterConfirmRequest(
    val email: String,
    val code: String
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String
)

@Serializable
data class PasswordResetStartRequest(val email: String)

@Serializable
data class PasswordResetVerifyRequest(val email: String, val code: String)

@Serializable
data class PasswordResetConfirmRequest(val email: String, val code: String, val password: String)

@Serializable
data class UserResponse(
    val id: Int,
    val email: String,
    val role: String,
    val fullName: String,
    val phone: String,
    val emailVerifiedAt: String? = null
)

@Serializable
data class AuthResponse(
    val token: String,
    val refreshToken: String,
    val user: UserResponse
)

@Serializable
data class RefreshTokenRequest(val refreshToken: String)

@Serializable
data class MessageResponse(
    val message: String
)

fun User.toResponse(): UserResponse = UserResponse(
    id = this.id,
    email = this.email,
    role = this.role.name,
    fullName = this.fullName,
    phone = this.phone,
    emailVerifiedAt = this.emailVerifiedAt?.toString()
)
