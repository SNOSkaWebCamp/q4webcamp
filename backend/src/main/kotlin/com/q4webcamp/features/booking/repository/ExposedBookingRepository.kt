package com.q4webcamp.features.booking.repository

import com.q4webcamp.features.booking.model.Booking
import com.q4webcamp.features.booking.model.BookingStatus
import com.q4webcamp.features.box.model.BoxSize
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.LocalDate

class ExposedBookingRepository : BookingRepository {
    override fun findAll(): List<Booking> = BookingsTable
        .selectAll()
        .map(::toBooking)

    override fun findOverlapping(from: LocalDate, to: LocalDate): List<Booking> = BookingsTable
        .selectAll()
        .where {
            (BookingsTable.checkInDate lessEq to) and
                (BookingsTable.checkOutDate greater from) and
                (BookingsTable.status neq BookingStatus.CANCELLED.name)
        }
        .map(::toBooking)

    override fun findById(id: Int): Booking? = BookingsTable
        .selectAll()
        .where { BookingsTable.id eq id }
        .singleOrNull()
        ?.let(::toBooking)

    override fun create(
        petId: Int,
        checkInDate: LocalDate,
        checkOutDate: LocalDate,
        ownerComment: String?,
        preferredBoxSize: BoxSize?
    ): Booking {
        val generatedId = BookingsTable.insert { row ->
            row[BookingsTable.petId] = petId
            row[BookingsTable.checkInDate] = checkInDate
            row[BookingsTable.checkOutDate] = checkOutDate
            row[BookingsTable.ownerComment] = ownerComment
            row[BookingsTable.preferredBoxSize] = preferredBoxSize?.name
        }[BookingsTable.id]

        return findById(generatedId)
            ?: throw IllegalStateException("Не удалось найти созданную бронь с id=$generatedId")
    }

    override fun updateStatus(
        id: Int,
        expectedStatus: BookingStatus,
        status: BookingStatus,
        boxId: Int?
    ): Booking? {
        val updatedRows = BookingsTable.update({
            (BookingsTable.id eq id) and (BookingsTable.status eq expectedStatus.name)
        }) { row ->
            row[BookingsTable.status] = status.name
            row[BookingsTable.boxId] = boxId
        }
        return if (updatedRows == 0) null else findById(id)
    }

    private fun toBooking(row: ResultRow) = Booking(
        id = row[BookingsTable.id],
        petId = row[BookingsTable.petId],
        boxId = row[BookingsTable.boxId],
        checkInDate = row[BookingsTable.checkInDate],
        checkOutDate = row[BookingsTable.checkOutDate],
        status = BookingStatus.valueOf(row[BookingsTable.status]),
        createdAt = row[BookingsTable.createdAt],
        ownerComment = row[BookingsTable.ownerComment],
        preferredBoxSize = row[BookingsTable.preferredBoxSize]?.let(BoxSize::valueOf)
    )
}
