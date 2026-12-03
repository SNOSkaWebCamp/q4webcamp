package com.q4webcamp.features.booking.service

import com.q4webcamp.AppException
import com.q4webcamp.database.DatabaseFactory
import com.q4webcamp.features.auth.model.UserRole
import com.q4webcamp.features.auth.repository.UserRepository
import com.q4webcamp.features.booking.dto.BookingResponse
import com.q4webcamp.features.booking.dto.CreateBookingRequest
import com.q4webcamp.features.booking.dto.UpdateBookingStatusRequest
import com.q4webcamp.features.booking.dto.toResponse
import com.q4webcamp.features.booking.model.Booking
import com.q4webcamp.features.booking.model.BookingStatus
import com.q4webcamp.features.booking.repository.BookingRepository
import com.q4webcamp.features.box.repository.BoxRepository
import com.q4webcamp.features.pet.repository.PetRepository
import com.q4webcamp.features.pet.model.Pet
import com.q4webcamp.features.task.model.DailyTaskType
import com.q4webcamp.features.task.repository.DailyTaskRepository
import io.ktor.http.HttpStatusCode
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException

class BookingService(
    private val bookingRepository: BookingRepository,
    private val petRepository: PetRepository,
    private val boxRepository: BoxRepository,
    private val dailyTaskRepository: DailyTaskRepository,
    private val userRepository: UserRepository? = null
) {
    suspend fun getBookings(userId: Int, role: UserRole, status: BookingStatus?): List<BookingResponse> =
        DatabaseFactory.dbQuery {
            val ownerPetIds = if (role == UserRole.OWNER) {
                petRepository.findByOwnerId(userId).map { it.id }.toSet()
            } else {
                null
            }

            bookingRepository.findAll()
                .asSequence()
                .filter { ownerPetIds == null || it.petId in ownerPetIds }
                .filter { status == null || it.status == status }
                .map { booking -> booking.toResponseWithOwner(role) }
                .toList()
        }

    suspend fun getBooking(id: Int, userId: Int, role: UserRole): BookingResponse = DatabaseFactory.dbQuery {
        val booking = bookingRepository.findById(id)
            ?: throw notFound()
        ensureBookingAccess(booking.petId, userId, role)
        booking.toResponseWithOwner(role)
    }

    suspend fun createBooking(ownerId: Int, request: CreateBookingRequest): BookingResponse {
        val checkIn = parseDate(request.checkInDate, "Дата заезда")
        val checkOut = parseDate(request.checkOutDate, "Дата выезда")
        if (checkIn.isBefore(LocalDate.now())) {
            throw AppException(HttpStatusCode.BadRequest, "INVALID_CHECK_IN_DATE", "Дата заезда не может быть в прошлом")
        }
        if (!checkOut.isAfter(checkIn)) {
            throw AppException(HttpStatusCode.BadRequest, "INVALID_DATE_RANGE", "Дата выезда должна быть позже даты заезда")
        }

        return DatabaseFactory.dbQuery {
            val pet = petRepository.findById(request.petId)
                ?: throw AppException(HttpStatusCode.NotFound, "PET_NOT_FOUND", "Питомец не найден")
            if (pet.ownerId != ownerId) {
                throw AppException(HttpStatusCode.NotFound, "PET_NOT_FOUND", "Питомец не найден")
            }

            bookingRepository.create(
                petId = pet.id,
                checkInDate = checkIn,
                checkOutDate = checkOut,
                ownerComment = request.ownerComment?.trim()?.ifBlank { null }?.also {
                    if (it.length > 2000) {
                        throw AppException(HttpStatusCode.BadRequest, "INVALID_OWNER_COMMENT", "Комментарий не должен превышать 2000 символов")
                    }
                },
                preferredBoxSize = request.preferredBoxSize
            ).toResponse()
        }
    }

    suspend fun updateStatus(
        id: Int,
        userId: Int,
        role: UserRole,
        request: UpdateBookingStatusRequest
    ): BookingResponse = DatabaseFactory.dbQuery {
        val booking = bookingRepository.findById(id)
            ?: throw notFound()
        val pet = ensureBookingAccess(booking.petId, userId, role)
        validateTransition(booking.status, request.status, role)

        if (role == UserRole.OWNER && request.boxId != null) {
            throw AppException(HttpStatusCode.Forbidden, "BOX_ASSIGNMENT_FORBIDDEN", "Хозяин не может назначать бокс")
        }

        val assignedBoxId = if (request.status == BookingStatus.CONFIRMED && booking.status != BookingStatus.CHECKED_IN) {
            val boxId = request.boxId
                ?: throw AppException(HttpStatusCode.BadRequest, "BOX_REQUIRED", "Для подтверждения брони нужно назначить бокс")
            val box = boxRepository.findById(boxId)
                ?: throw AppException(HttpStatusCode.NotFound, "BOX_NOT_FOUND", "Бокс не найден")
            if (!box.isActive) {
                throw AppException(HttpStatusCode.BadRequest, "BOX_INACTIVE", "Нельзя назначить неактивный бокс")
            }
            if (box.boxType.name != pet.type.name) {
                throw AppException(HttpStatusCode.BadRequest, "BOX_TYPE_MISMATCH", "Тип бокса не подходит для этого питомца")
            }
            box.id
        } else if (request.status == BookingStatus.PENDING) {
            null
        } else {
            booking.boxId
        }

        if (request.status == BookingStatus.CHECKED_IN && LocalDate.now().isBefore(booking.checkInDate)) {
            throw AppException(HttpStatusCode.BadRequest, "CHECK_IN_TOO_EARLY", "Заселить питомца можно не раньше даты заезда")
        }

        val updated = bookingRepository.updateStatus(id, booking.status, request.status, assignedBoxId)
            ?: throw AppException(
                HttpStatusCode.Conflict,
                "BOOKING_STATUS_CHANGED",
                "Статус бронирования уже изменился. Обновите данные и повторите запрос"
            )
        if (request.status == BookingStatus.CHECKED_IN) {
            generateDailyTasks(booking, pet)
        }
        updated.toResponseWithOwner(role)
    }

    private fun generateDailyTasks(booking: Booking, pet: Pet) {
        val existingGeneratedTasks = dailyTaskRepository.findByBooking(booking.id)
            .filter { it.isAutoGenerated }
            .map { Triple(it.taskDate, it.type, it.scheduledTime) }
            .toMutableSet()
        var date = maxOf(booking.checkInDate, LocalDate.now())
        val dietRestrictions = pet.dietRestrictions?.trim()?.ifBlank { null }
        val careInstructions = pet.careInstructions?.trim()?.ifBlank { null }
        while (date.isBefore(booking.checkOutDate)) {
            if (pet.feedingTimes.isEmpty()) {
                val taskKey = Triple(date, DailyTaskType.FEEDING, null)
                if (existingGeneratedTasks.add(taskKey)) dailyTaskRepository.create(
                    bookingId = booking.id,
                    title = "Кормление питомца",
                    type = DailyTaskType.FEEDING,
                    taskDate = date,
                    scheduledTime = null,
                    comment = null,
                    isAutoGenerated = true,
                    createdByUserId = null
                )
            } else {
                pet.feedingTimes.forEach { feedingTime ->
                    val scheduledTime = LocalTime.parse(feedingTime)
                    val taskKey = Triple(date, DailyTaskType.FEEDING, scheduledTime)
                    if (existingGeneratedTasks.add(taskKey)) dailyTaskRepository.create(
                        bookingId = booking.id,
                        title = "Кормление питомца",
                        type = DailyTaskType.FEEDING,
                        taskDate = date,
                        scheduledTime = scheduledTime,
                        comment = null,
                        isAutoGenerated = true,
                        createdByUserId = null
                    )
                }
            }
            if (dietRestrictions != null) {
                val taskKey = Triple(date, DailyTaskType.DIET, null)
                if (existingGeneratedTasks.add(taskKey)) dailyTaskRepository.create(
                    bookingId = booking.id,
                    title = "Соблюдать ограничения питания",
                    type = DailyTaskType.DIET,
                    taskDate = date,
                    scheduledTime = null,
                    comment = dietRestrictions,
                    isAutoGenerated = true,
                    createdByUserId = null
                )
            }
            if (careInstructions != null) {
                val taskKey = Triple(date, DailyTaskType.CUSTOM, null)
                if (existingGeneratedTasks.add(taskKey)) dailyTaskRepository.create(
                    bookingId = booking.id,
                    title = "Особый уход по инструкции владельца",
                    type = DailyTaskType.CUSTOM,
                    taskDate = date,
                    scheduledTime = null,
                    comment = careInstructions,
                    isAutoGenerated = true,
                    createdByUserId = null
                )
            }
            date = date.plusDays(1)
        }
    }

    private fun ensureBookingAccess(petId: Int, userId: Int, role: UserRole) =
        petRepository.findById(petId)?.also { pet ->
            if (role == UserRole.OWNER && pet.ownerId != userId) {
                throw notFound()
            }
        } ?: throw notFound()

    private fun Booking.toResponseWithOwner(role: UserRole): BookingResponse {
        val response = toResponse()
        if (role != UserRole.ADMIN) return response
        val owner = petRepository.findById(petId)?.let { pet -> userRepository?.findById(pet.ownerId) }
            ?: return response
        return response.copy(ownerName = owner.fullName, ownerPhone = owner.phone)
    }

    private fun validateTransition(from: BookingStatus, to: BookingStatus, role: UserRole) {
        if (!isAllowedBookingTransition(from, to, role)) {
            throw AppException(HttpStatusCode.Conflict, "INVALID_STATUS_TRANSITION", "Недопустимый переход статуса бронирования")
        }
    }

    private fun parseDate(value: String, label: String): LocalDate = try {
        LocalDate.parse(value)
    } catch (_: DateTimeParseException) {
        throw AppException(HttpStatusCode.BadRequest, "INVALID_DATE", "$label должна быть в формате YYYY-MM-DD")
    }

    private fun notFound() = AppException(
        HttpStatusCode.NotFound,
        "BOOKING_NOT_FOUND",
        "Бронирование не найдено"
    )
}

internal fun isAllowedBookingTransition(from: BookingStatus, to: BookingStatus, role: UserRole): Boolean = when (from) {
    BookingStatus.PENDING -> to == BookingStatus.CANCELLED ||
        (to == BookingStatus.CONFIRMED && role == UserRole.ADMIN)
    BookingStatus.CONFIRMED -> role == UserRole.ADMIN && to in setOf(
        BookingStatus.CHECKED_IN,
        BookingStatus.CANCELLED,
        BookingStatus.PENDING
    )
    BookingStatus.CHECKED_IN -> role == UserRole.ADMIN && to in setOf(
        BookingStatus.CHECKED_OUT,
        BookingStatus.CONFIRMED
    )
    BookingStatus.CHECKED_OUT -> role == UserRole.ADMIN && to in setOf(
        BookingStatus.CHECKED_IN,
        BookingStatus.CANCELLED
    )
    BookingStatus.CANCELLED -> false
}
