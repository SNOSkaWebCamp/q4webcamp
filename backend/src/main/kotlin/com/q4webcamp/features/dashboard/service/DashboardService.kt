package com.q4webcamp.features.dashboard.service

import com.q4webcamp.AppException
import com.q4webcamp.database.DatabaseFactory
import com.q4webcamp.features.auth.repository.UserRepository
import com.q4webcamp.features.booking.model.BookingStatus
import com.q4webcamp.features.booking.repository.BookingRepository
import com.q4webcamp.features.box.repository.BoxRepository
import com.q4webcamp.features.dashboard.dto.DashboardGuestResponse
import com.q4webcamp.features.dashboard.dto.DashboardResponse
import com.q4webcamp.features.dashboard.dto.DashboardSummary
import com.q4webcamp.features.pet.repository.PetRepository
import com.q4webcamp.features.task.model.DailyTaskStatus
import com.q4webcamp.features.task.model.DailyTaskType
import com.q4webcamp.features.task.repository.DailyTaskRepository
import io.ktor.http.HttpStatusCode
import java.time.LocalDate
import java.time.format.DateTimeParseException

class DashboardService(
    private val bookingRepository: BookingRepository,
    private val petRepository: PetRepository,
    private val boxRepository: BoxRepository,
    private val userRepository: UserRepository,
    private val taskRepository: DailyTaskRepository
) {
    suspend fun getGuests(dateValue: String?): DashboardResponse {
        val date = if (dateValue.isNullOrBlank()) LocalDate.now() else try {
            LocalDate.parse(dateValue)
        } catch (_: DateTimeParseException) {
            throw AppException(HttpStatusCode.BadRequest, "INVALID_DATE", "Дата должна быть в формате YYYY-MM-DD")
        }

        return DatabaseFactory.dbQuery {
            val petsById = petRepository.findAll().associateBy { it.id }
            val boxesById = boxRepository.findAll(onlyActive = false).associateBy { it.id }
            val eligibleBookings = bookingRepository.findAll().filter { booking ->
                val isCheckedInForDate = booking.status == BookingStatus.CHECKED_IN &&
                    !date.isBefore(booking.checkInDate) && date.isBefore(booking.checkOutDate)
                val arrivesToday = booking.status == BookingStatus.CONFIRMED && booking.checkInDate == date
                val checksOutToday = booking.status in setOf(BookingStatus.CHECKED_IN, BookingStatus.CHECKED_OUT) && booking.checkOutDate == date
                isCheckedInForDate || arrivesToday || checksOutToday
            }
            val ownerIds = eligibleBookings.mapNotNull { petsById[it.petId]?.ownerId }.toSet()
            val ownersById = userRepository.findByIds(ownerIds).associateBy { it.id }
            val tasksForDate = taskRepository.findByDate(date)
            val tasksByBooking = tasksForDate.groupBy { it.bookingId }

            val guests = eligibleBookings.mapNotNull { booking ->
                val pet = petsById[booking.petId] ?: return@mapNotNull null
                val owner = ownersById[pet.ownerId] ?: return@mapNotNull null
                val box = booking.boxId?.let(boxesById::get)
                val tasks = tasksByBooking[booking.id].orEmpty()
                DashboardGuestResponse(
                    bookingId = booking.id,
                    petId = pet.id,
                    petName = pet.name,
                    petType = pet.type,
                    breed = pet.breed,
                    boxId = box?.id,
                    boxName = box?.name,
                    boxSize = box?.size?.name,
                    bookingStatus = booking.status,
                    checkInDate = booking.checkInDate.toString(),
                    checkOutDate = booking.checkOutDate.toString(),
                    ownerName = owner.fullName,
                    ownerPhone = owner.phone,
                    ownerComment = booking.ownerComment,
                    dietRestrictions = pet.dietRestrictions,
                    careInstructions = pet.careInstructions,
                    taskCount = tasks.size,
                    completedTaskCount = tasks.count { it.status == DailyTaskStatus.COMPLETED }
                )
            }
            val medicalPetIds = tasksForDate
                .filter { it.type == DailyTaskType.MEDICATION || it.type == DailyTaskType.HEALTH_CHECK }
                .mapNotNull { task -> eligibleBookings.firstOrNull { it.id == task.bookingId }?.petId }
                .toSet()
            val underCareIds = guests
                .filter { !it.careInstructions.isNullOrBlank() || it.petId in medicalPetIds }
                .map { it.petId }
                .toSet()

            DashboardResponse(
                date = date.toString(),
                summary = DashboardSummary(
                    total = guests.size,
                    arrivals = guests.count { it.checkInDate == date.toString() },
                    departures = guests.count { it.checkOutDate == date.toString() },
                    underCare = underCareIds.size
                ),
                guests = guests
            )
        }
    }
}
