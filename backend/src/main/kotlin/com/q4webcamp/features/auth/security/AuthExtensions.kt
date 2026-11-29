package com.q4webcamp.features.auth.security

import com.q4webcamp.AppException
import com.q4webcamp.features.auth.model.UserRole
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*

fun ApplicationCall.requireRole(vararg allowedRoles: UserRole): JWTPrincipal {
    val principal = this.principal<JWTPrincipal>()
        ?: throw AppException(HttpStatusCode.Unauthorized, "UNAUTHORIZED", "Требуется авторизация")

    val roleStr = principal.payload.getClaim("role")?.asString()
    val role = roleStr?.let { runCatching { UserRole.valueOf(it) }.getOrNull() }

    if (role == null || role !in allowedRoles) {
        throw AppException(HttpStatusCode.Forbidden, "FORBIDDEN", "Недостаточно прав для выполнения операции")
    }

    return principal
}

fun ApplicationCall.getUserId(): Int {
    val principal = this.principal<JWTPrincipal>()
        ?: throw AppException(HttpStatusCode.Unauthorized, "UNAUTHORIZED", "Требуется авторизация")
    return principal.payload.getClaim("userId")?.asInt()
        ?: throw AppException(HttpStatusCode.Unauthorized, "UNAUTHORIZED", "Идентификатор пользователя не найден в токене")
}

fun ApplicationCall.getUserRole(): UserRole {
    val principal = this.principal<JWTPrincipal>()
        ?: throw AppException(HttpStatusCode.Unauthorized, "UNAUTHORIZED", "Требуется авторизация")

    val roleStr = principal.payload.getClaim("role")?.asString()
        ?: throw AppException(HttpStatusCode.Unauthorized, "UNAUTHORIZED", "Роль пользователя не найдена в токене")

    return runCatching { UserRole.valueOf(roleStr) }.getOrNull()
        ?: throw AppException(HttpStatusCode.Unauthorized, "UNAUTHORIZED", "Некорректная роль пользователя")
}
