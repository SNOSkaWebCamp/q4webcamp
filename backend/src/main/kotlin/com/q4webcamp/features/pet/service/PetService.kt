package com.q4webcamp.features.pet.service

import com.q4webcamp.AppException
import com.q4webcamp.database.DatabaseFactory
import com.q4webcamp.features.auth.model.UserRole
import com.q4webcamp.features.pet.dto.CreatePetRequest
import com.q4webcamp.features.pet.dto.PetResponse
import com.q4webcamp.features.pet.dto.toResponse
import com.q4webcamp.features.pet.repository.PetRepository
import io.ktor.http.*

class PetService(
    private val petRepository: PetRepository
) {
    suspend fun getPets(currentUserId: Int, currentUserRole: UserRole): List<PetResponse> = DatabaseFactory.dbQuery {
        val pets = if (currentUserRole == UserRole.ADMIN) {
            petRepository.findAll()
        } else {
            petRepository.findByOwnerId(currentUserId)
        }
        pets.map { it.toResponse() }
    }

    suspend fun getPetById(petId: Int, currentUserId: Int, currentUserRole: UserRole): PetResponse = DatabaseFactory.dbQuery {
        val pet = petRepository.findById(petId)
            ?: throw AppException(HttpStatusCode.NotFound, "PET_NOT_FOUND", "Питомец с id=$petId не найден")

        // Скрываем существование чужого питомца от посторонних (возвращаем 404 вместо 403)
        if (currentUserRole != UserRole.ADMIN && pet.ownerId != currentUserId) {
            throw AppException(HttpStatusCode.NotFound, "PET_NOT_FOUND", "Питомец с id=$petId не найден")
        }

        pet.toResponse()
    }

    suspend fun createPet(ownerId: Int, request: CreatePetRequest): PetResponse {
        val cleanName = request.name.trim()

        if (cleanName.isBlank()) {
            throw AppException(HttpStatusCode.BadRequest, "INVALID_NAME", "Кличка питомца не может быть пустой")
        }

        if (cleanName.length > 50) {
            throw AppException(HttpStatusCode.BadRequest, "INVALID_NAME_LENGTH", "Кличка питомца не должна превышать 50 символов")
        }

        request.breed?.trim()?.let {
            if (it.length > 50) {
                throw AppException(HttpStatusCode.BadRequest, "INVALID_BREED_LENGTH", "Название породы не должно превышать 50 символов")
            }
        }

        request.dietRestrictions?.trim()?.let {
            if (it.length > 2000) {
                throw AppException(HttpStatusCode.BadRequest, "INVALID_DIET_LENGTH", "Ограничения диеты не должны превышать 2000 символов")
            }
        }

        return DatabaseFactory.dbQuery {
            val newPet = petRepository.create(
                ownerId = ownerId,
                name = cleanName,
                type = request.type,
                breed = request.breed,
                dietRestrictions = request.dietRestrictions
            )
            newPet.toResponse()
        }
    }
}
