package com.q4webcamp.features.booking.model

import kotlinx.serialization.Serializable
import com.q4webcamp.features.box.model.BoxSize
import java.time.LocalDate
import java.time.OffsetDateTime

@Serializable
enum class BookingStatus {
    PENDING,
    CONFIRMED,
    CHECKED_IN,
    CHECKED_OUT,
    CANCELLED
}

data class Booking(
    val id: Int,
    val petId: Int,
    val boxId: Int?,
    val checkInDate: LocalDate,
    val checkOutDate: LocalDate,
    val status: BookingStatus,
    val createdAt: OffsetDateTime,
    val ownerComment: String? = null,
    val preferredBoxSize: BoxSize? = null
)
