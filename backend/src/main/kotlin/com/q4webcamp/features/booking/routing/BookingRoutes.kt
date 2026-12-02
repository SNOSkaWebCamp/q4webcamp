package com.q4webcamp.features.booking.routing

import com.q4webcamp.AppException
import com.q4webcamp.features.auth.model.UserRole
import com.q4webcamp.features.auth.security.getUserId
import com.q4webcamp.features.auth.security.getUserRole
import com.q4webcamp.features.auth.security.requireRole
import com.q4webcamp.features.booking.dto.CreateBookingRequest
import com.q4webcamp.features.booking.dto.UpdateBookingStatusRequest
import com.q4webcamp.features.booking.model.BookingStatus
import com.q4webcamp.features.booking.service.BookingService
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.bookingRoutes(bookingService: BookingService) {
    authenticate("auth-jwt") {
        route("/api/v1/bookings") {
            get {
                call.requireRole(UserRole.ADMIN, UserRole.OWNER)
                val statusValue = call.request.queryParameters["status"]
                val status = statusValue?.let {
                    runCatching { BookingStatus.valueOf(it.uppercase()) }.getOrNull()
                        ?: throw AppException(HttpStatusCode.BadRequest, "INVALID_STATUS", "Неизвестный статус бронирования")
                }
                call.respond(
                    HttpStatusCode.OK,
                    bookingService.getBookings(call.getUserId(), call.getUserRole(), status)
                )
            }

            post {
                call.requireRole(UserRole.OWNER)
                val request = call.receive<CreateBookingRequest>()
                val booking = bookingService.createBooking(call.getUserId(), request)
                call.respond(HttpStatusCode.Created, booking)
            }

            get("/{id}") {
                call.requireRole(UserRole.ADMIN, UserRole.OWNER)
                val id = call.parameters["id"]?.toIntOrNull()
                    ?: throw AppException(HttpStatusCode.BadRequest, "INVALID_ID", "Некорректный ID бронирования")
                call.respond(
                    HttpStatusCode.OK,
                    bookingService.getBooking(id, call.getUserId(), call.getUserRole())
                )
            }

            patch("/{id}/status") {
                call.requireRole(UserRole.ADMIN, UserRole.OWNER)
                val id = call.parameters["id"]?.toIntOrNull()
                    ?: throw AppException(HttpStatusCode.BadRequest, "INVALID_ID", "Некорректный ID бронирования")
                val request = call.receive<UpdateBookingStatusRequest>()
                val booking = bookingService.updateStatus(id, call.getUserId(), call.getUserRole(), request)
                call.respond(HttpStatusCode.OK, booking)
            }
        }
    }
}
