package com.q4webcamp.features.booking.repository

import com.q4webcamp.features.booking.model.Booking
import com.q4webcamp.features.booking.model.BookingStatus
import com.q4webcamp.features.box.model.BoxSize
import java.time.LocalDate

interface BookingRepository {
    fun findAll(): List<Booking>
    fun findOverlapping(from: LocalDate, to: LocalDate): List<Booking>
    fun findById(id: Int): Booking?
    fun create(
        petId: Int,
        checkInDate: LocalDate,
        checkOutDate: LocalDate,
        ownerComment: String?,
        preferredBoxSize: BoxSize? = null
    ): Booking
    fun updateStatus(
        id: Int,
        expectedStatus: BookingStatus,
        status: BookingStatus,
        boxId: Int?
    ): Booking?
}
