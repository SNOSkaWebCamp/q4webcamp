package com.q4webcamp.features.box.routing

import com.q4webcamp.features.auth.model.UserRole
import com.q4webcamp.features.auth.security.requireRole
import com.q4webcamp.features.box.dto.CreateBoxRequest
import com.q4webcamp.features.box.service.BoxService
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.boxRoutes(boxService: BoxService) {
    authenticate("auth-jwt") {
        route("/api/v1/boxes") {

            // Просмотр списка боксов:
            // Пользователь OWNER видит только активные (isActive = true).
            // Пользователь ADMIN может передать ?onlyActive=false, чтобы увидеть все боксы.
            get {
                val principal = call.requireRole(UserRole.ADMIN, UserRole.OWNER)
                val roleStr = principal.payload.getClaim("role")?.asString()
                val onlyActive = if (roleStr == "ADMIN") {
                    call.request.queryParameters["onlyActive"]?.toBooleanStrictOrNull() ?: true
                } else {
                    true
                }

                val boxes = boxService.getAllBoxes(onlyActive = onlyActive)
                call.respond(HttpStatusCode.OK, boxes)
            }

            // Получение одного бокса по ID
            get("/{id}") {
                call.requireRole(UserRole.ADMIN, UserRole.OWNER)
                val id = call.parameters["id"]?.toIntOrNull()
                    ?: throw com.q4webcamp.AppException(HttpStatusCode.BadRequest, "INVALID_ID", "Некорректный ID бокса")

                val box = boxService.getBoxById(id)
                call.respond(HttpStatusCode.OK, box)
            }

            // Создание бокса (только для роли ADMIN)
            post {
                call.requireRole(UserRole.ADMIN)
                val request = call.receive<CreateBoxRequest>()
                val response = boxService.createBox(request)
                call.respond(HttpStatusCode.Created, response)
            }
        }
    }
}
