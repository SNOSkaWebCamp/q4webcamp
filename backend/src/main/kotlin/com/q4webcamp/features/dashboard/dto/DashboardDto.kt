package com.q4webcamp.features.dashboard.dto

import com.q4webcamp.features.booking.model.BookingStatus
import com.q4webcamp.features.pet.model.PetType
import kotlinx.serialization.Serializable

@Serializable
data class DashboardResponse(
    val date: String,
    val summary: DashboardSummary,
    val guests: List<DashboardGuestResponse>
)

@Serializable
data class DashboardSummary(
    val total: Int,
    val arrivals: Int,
    val departures: Int,
    val underCare: Int
)

@Serializable
data class DashboardGuestResponse(
    val bookingId: Int,
    val petId: Int,
    val petName: String,
    val petType: PetType,
    val breed: String?,
    val boxId: Int?,
    val boxName: String?,
    val boxSize: String?,
    val bookingStatus: BookingStatus,
    val checkInDate: String,
    val checkOutDate: String,
    val ownerName: String,
    val ownerPhone: String,
    val ownerComment: String?,
    val dietRestrictions: String?,
    val careInstructions: String?,
    val taskCount: Int,
    val completedTaskCount: Int
)
