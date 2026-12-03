package com.q4webcamp.features.timeline.service

import com.q4webcamp.AppException
import com.q4webcamp.database.DatabaseFactory
import com.q4webcamp.features.booking.repository.BookingRepository
import com.q4webcamp.features.box.repository.BoxRepository
import com.q4webcamp.features.pet.repository.PetRepository
import com.q4webcamp.features.timeline.dto.TimelineResponse
import com.q4webcamp.features.timeline.dto.timelineResponse
import io.ktor.http.HttpStatusCode
import java.time.LocalDate
import java.time.format.DateTimeParseException

class TimelineService(
    private val bookingRepository: BookingRepository,
    private val boxRepository: BoxRepository,
    private val petRepository: PetRepository
) {
    suspend fun getTimeline(fromValue: String?, toValue: String?): TimelineResponse {
        val from = parseDate(fromValue, "from")
        val to = parseDate(toValue, "to")
        if (to.isBefore(from)) {
            throw AppException(
                HttpStatusCode.BadRequest,
                "INVALID_DATE_RANGE",
                "Дата to должна быть не раньше даты from"
            )
        }

        return DatabaseFactory.dbQuery {
            val boxes = boxRepository.findAll(onlyActive = false)
            val bookings = bookingRepository.findOverlapping(from, to)
            val petsById = petRepository.findAll().associateBy { it.id }
            timelineResponse(from, to, boxes, bookings, petsById)
        }
    }

    private fun parseDate(value: String?, parameter: String): LocalDate {
        if (value.isNullOrBlank()) {
            throw AppException(
                HttpStatusCode.BadRequest,
                "MISSING_DATE",
                "Параметр '$parameter' обязателен в формате YYYY-MM-DD"
            )
        }
        return try {
            LocalDate.parse(value)
        } catch (_: DateTimeParseException) {
            throw AppException(
                HttpStatusCode.BadRequest,
                "INVALID_DATE",
                "Параметр '$parameter' должен быть в формате YYYY-MM-DD"
            )
        }
    }
}
