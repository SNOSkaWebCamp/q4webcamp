package com.q4webcamp

import com.q4webcamp.features.auth.model.UserRole
import com.q4webcamp.features.booking.model.BookingStatus
import com.q4webcamp.features.booking.service.isAllowedBookingTransition
import kotlin.test.Test
import kotlin.test.assertEquals

class BookingRulesTest {
    @Test
    fun `admin transitions follow booking lifecycle`() {
        val allowed = setOf(
            BookingStatus.PENDING to BookingStatus.CONFIRMED,
            BookingStatus.PENDING to BookingStatus.CANCELLED,
            BookingStatus.CONFIRMED to BookingStatus.CHECKED_IN,
            BookingStatus.CONFIRMED to BookingStatus.CANCELLED,
            BookingStatus.CONFIRMED to BookingStatus.PENDING,
            BookingStatus.CHECKED_IN to BookingStatus.CHECKED_OUT,
            BookingStatus.CHECKED_IN to BookingStatus.CONFIRMED,
            BookingStatus.CHECKED_OUT to BookingStatus.CHECKED_IN,
            BookingStatus.CHECKED_OUT to BookingStatus.CANCELLED
        )

        assertTransitions(UserRole.ADMIN, allowed)
    }

    @Test
    fun `owner can only cancel pending booking`() {
        assertTransitions(
            UserRole.OWNER,
            setOf(BookingStatus.PENDING to BookingStatus.CANCELLED)
        )
    }

    private fun assertTransitions(role: UserRole, allowed: Set<Pair<BookingStatus, BookingStatus>>) {
        BookingStatus.entries.forEach { from ->
            BookingStatus.entries.forEach { to ->
                assertEquals(
                    (from to to) in allowed,
                    isAllowedBookingTransition(from, to, role),
                    "$role: $from -> $to"
                )
            }
        }
    }
}
