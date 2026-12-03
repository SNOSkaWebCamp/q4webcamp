package com.q4webcamp.features.pet.service

import com.q4webcamp.AppException
import com.q4webcamp.database.DatabaseFactory
import com.q4webcamp.features.auth.model.UserRole
import com.q4webcamp.features.pet.dto.CreatePetRequest
import com.q4webcamp.features.pet.dto.PetResponse
import com.q4webcamp.features.pet.dto.toResponse
import com.q4webcamp.features.pet.repository.PetRepository
import io.ktor.http.*
import java.time.LocalTime
import java.time.LocalDate
import java.time.format.DateTimeParseException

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
        val birthDate = request.birthDate?.takeIf { it.isNotBlank() }?.let { value ->
            val parsed = try {
                LocalDate.parse(value)
            } catch (_: DateTimeParseException) {
                throw AppException(HttpStatusCode.BadRequest, "INVALID_BIRTH_DATE", "Дата рождения должна быть в формате YYYY-MM-DD")
            }
            if (parsed.isAfter(LocalDate.now())) {
                throw AppException(HttpStatusCode.BadRequest, "INVALID_BIRTH_DATE", "Дата рождения не может быть в будущем")
            }
            parsed
        }

        request.dietRestrictions?.trim()?.let {
            if (it.length > 2000) {
                throw AppException(HttpStatusCode.BadRequest, "INVALID_DIET_LENGTH", "Ограничения диеты не должны превышать 2000 символов")
            }
        }
        request.careInstructions?.trim()?.let {
            if (it.length > 2000) {
                throw AppException(HttpStatusCode.BadRequest, "INVALID_CARE_INSTRUCTIONS_LENGTH", "Инструкции по уходу не должны превышать 2000 символов")
            }
        }
        if (request.feedingTimes.size > 12) {
            throw AppException(HttpStatusCode.BadRequest, "TOO_MANY_FEEDING_TIMES", "Можно указать не больше 12 кормлений в день")
        }

        val feedingTimes = request.feedingTimes.map { value ->
            if (!value.matches(Regex("\\d{2}:\\d{2}"))) {
                throw AppException(HttpStatusCode.BadRequest, "INVALID_FEEDING_TIME", "Время кормления должно быть в формате HH:mm")
            }
            try {
                LocalTime.parse(value).toString().take(5)
            } catch (_: DateTimeParseException) {
                throw AppException(HttpStatusCode.BadRequest, "INVALID_FEEDING_TIME", "Указано некорректное время кормления")
            }
        }.distinct().sorted()

        return DatabaseFactory.dbQuery {
            val newPet = petRepository.create(
                ownerId = ownerId,
                name = cleanName,
                type = request.type,
                breed = request.breed,
                dietRestrictions = request.dietRestrictions,
                careInstructions = request.careInstructions,
                feedingTimes = feedingTimes,
                birthDate = birthDate
            )
            newPet.toResponse()
        }
    }
}
