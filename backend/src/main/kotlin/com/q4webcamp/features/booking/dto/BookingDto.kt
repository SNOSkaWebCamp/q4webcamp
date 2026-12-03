package com.q4webcamp.features.booking.dto

import com.q4webcamp.features.booking.model.Booking
import com.q4webcamp.features.booking.model.BookingStatus
import com.q4webcamp.features.box.model.BoxSize
import kotlinx.serialization.Serializable

@Serializable
data class CreateBookingRequest(
    val petId: Int,
    val checkInDate: String,
    val checkOutDate: String,
    val ownerComment: String? = null,
    val preferredBoxSize: BoxSize? = null
)

@Serializable
data class UpdateBookingStatusRequest(
    val status: BookingStatus,
    val boxId: Int? = null
)

@Serializable
data class BookingResponse(
    val id: Int,
    val petId: Int,
    val boxId: Int?,
    val checkInDate: String,
    val checkOutDate: String,
    val status: BookingStatus,
    val createdAt: String,
    val ownerComment: String? = null,
    val ownerName: String? = null,
    val ownerPhone: String? = null,
    val preferredBoxSize: BoxSize? = null
)

fun Booking.toResponse() = BookingResponse(
    id = id,
    petId = petId,
    boxId = boxId,
    checkInDate = checkInDate.toString(),
    checkOutDate = checkOutDate.toString(),
    status = status,
    createdAt = createdAt.toString(),
    ownerComment = ownerComment,
    preferredBoxSize = preferredBoxSize
)
