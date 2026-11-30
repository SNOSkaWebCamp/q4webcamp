package com.q4webcamp.features.timeline.dto

import com.q4webcamp.features.booking.model.Booking
import com.q4webcamp.features.booking.model.BookingStatus
import com.q4webcamp.features.box.model.Box
import com.q4webcamp.features.box.model.BoxSize
import com.q4webcamp.features.box.model.BoxType
import com.q4webcamp.features.pet.model.Pet
import com.q4webcamp.features.pet.model.PetType
import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable
data class TimelineResponse(
    val from: String,
    val to: String,
    val boxes: List<TimelineBoxResponse>
)

@Serializable
data class TimelineBoxResponse(
    val id: Int,
    val name: String,
    val size: BoxSize,
    val boxType: BoxType,
    val isActive: Boolean,
    val bookings: List<TimelineBookingResponse>
)

@Serializable
data class TimelineBookingResponse(
    val id: Int,
    val petId: Int,
    val petName: String,
    val petType: PetType,
    val checkInDate: String,
    val checkOutDate: String,
    val status: BookingStatus
)

fun timelineResponse(
    from: LocalDate,
    to: LocalDate,
    boxes: List<Box>,
    bookings: List<Booking>,
    petsById: Map<Int, Pet>
) = TimelineResponse(
    from = from.toString(),
    to = to.toString(),
    boxes = boxes.sortedBy { it.name.lowercase() }.map { box ->
        TimelineBoxResponse(
            id = box.id,
            name = box.name,
            size = box.size,
            boxType = box.boxType,
            isActive = box.isActive,
            bookings = bookings.asSequence()
                .filter { it.boxId == box.id }
                .sortedBy { it.checkInDate }
                .mapNotNull { booking ->
                    petsById[booking.petId]?.let { pet ->
                        TimelineBookingResponse(
                            id = booking.id,
                            petId = pet.id,
                            petName = pet.name,
                            petType = pet.type,
                            checkInDate = booking.checkInDate.toString(),
                            checkOutDate = booking.checkOutDate.toString(),
                            status = booking.status
                        )
                    }
                }
                .toList()
        )
    }
)
