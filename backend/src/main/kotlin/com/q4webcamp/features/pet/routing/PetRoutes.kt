package com.q4webcamp.features.pet.routing

import com.q4webcamp.AppException
import com.q4webcamp.features.auth.model.UserRole
import com.q4webcamp.features.auth.security.getUserId
import com.q4webcamp.features.auth.security.getUserRole
import com.q4webcamp.features.auth.security.requireRole
import com.q4webcamp.features.pet.dto.CreatePetRequest
import com.q4webcamp.features.pet.service.PetService
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.petRoutes(petService: PetService) {
    authenticate("auth-jwt") {
        route("/api/v1/pets") {

            // Список питомцев (для OWNER - только свои, для ADMIN - все)
            get {
                call.requireRole(UserRole.ADMIN, UserRole.OWNER)
                val userId = call.getUserId()
                val userRole = call.getUserRole()

                val pets = petService.getPets(userId, userRole)
                call.respond(HttpStatusCode.OK, pets)
            }

            // Получение питомца по ID (при попытке открыть чужого отдаёт 404)
            get("/{id}") {
                call.requireRole(UserRole.ADMIN, UserRole.OWNER)
                val id = call.parameters["id"]?.toIntOrNull()
                    ?: throw AppException(HttpStatusCode.BadRequest, "INVALID_ID", "Некорректный ID питомца")

                val userId = call.getUserId()
                val userRole = call.getUserRole()

                val pet = petService.getPetById(id, userId, userRole)
                call.respond(HttpStatusCode.OK, pet)
            }

            // Добавление питомца (СТРОГО роль OWNER)
            post {
                call.requireRole(UserRole.OWNER)
                val ownerId = call.getUserId()
                val request = call.receive<CreatePetRequest>()

                val pet = petService.createPet(ownerId = ownerId, request = request)
                call.respond(HttpStatusCode.Created, pet)
            }
        }
    }
}
