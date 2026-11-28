package com.q4webcamp.features.box.service

import com.q4webcamp.AppException
import com.q4webcamp.database.DatabaseFactory
import com.q4webcamp.features.box.dto.BoxResponse
import com.q4webcamp.features.box.dto.CreateBoxRequest
import com.q4webcamp.features.box.dto.toResponse
import com.q4webcamp.features.box.repository.BoxRepository
import io.ktor.http.*

class BoxService(
    private val boxRepository: BoxRepository
) {
    suspend fun getAllBoxes(onlyActive: Boolean = true): List<BoxResponse> = DatabaseFactory.dbQuery {
        boxRepository.findAll(onlyActive).map { it.toResponse() }
    }

    suspend fun getBoxById(id: Int): BoxResponse = DatabaseFactory.dbQuery {
        boxRepository.findById(id)?.toResponse()
            ?: throw AppException(HttpStatusCode.NotFound, "BOX_NOT_FOUND", "Бокс с id=$id не найден")
    }

    suspend fun createBox(request: CreateBoxRequest): BoxResponse {
        val cleanName = request.name.trim()

        if (cleanName.isBlank()) {
            throw AppException(HttpStatusCode.BadRequest, "INVALID_NAME", "Название бокса не может быть пустым")
        }

        if (cleanName.length > 50) {
            throw AppException(HttpStatusCode.BadRequest, "INVALID_NAME_LENGTH", "Название бокса не должно превышать 50 символов")
        }

        return DatabaseFactory.dbQuery {
            if (boxRepository.findByName(cleanName) != null) {
                throw AppException(
                    HttpStatusCode.Conflict,
                    "BOX_ALREADY_EXISTS",
                    "Бокс с названием '$cleanName' уже существует"
                )
            }

            val newBox = boxRepository.create(
                name = cleanName,
                size = request.size,
                boxType = request.boxType
            )
            newBox.toResponse()
        }
    }
}
