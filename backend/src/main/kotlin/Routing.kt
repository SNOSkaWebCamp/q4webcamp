package com.q4webcamp

import com.q4webcamp.features.auth.repository.ExposedUserRepository
import com.q4webcamp.features.auth.repository.ExposedVerificationRepository
import com.q4webcamp.features.auth.repository.ExposedRefreshTokenRepository
import com.q4webcamp.features.auth.routing.authRoutes
import com.q4webcamp.features.auth.security.JwtService
import com.q4webcamp.features.auth.service.AuthService
import com.q4webcamp.features.auth.service.configuredEmailSender
import com.q4webcamp.features.box.repository.ExposedBoxRepository
import com.q4webcamp.features.box.routing.boxRoutes
import com.q4webcamp.features.box.service.BoxService
import com.q4webcamp.features.booking.repository.ExposedBookingRepository
import com.q4webcamp.features.booking.routing.bookingRoutes
import com.q4webcamp.features.booking.service.BookingService
import com.q4webcamp.features.pet.repository.ExposedPetRepository
import com.q4webcamp.features.pet.routing.petRoutes
import com.q4webcamp.features.pet.service.PetService
import com.q4webcamp.features.timeline.routing.timelineRoutes
import com.q4webcamp.features.timeline.service.TimelineService
import com.q4webcamp.features.task.repository.ExposedDailyTaskRepository
import com.q4webcamp.features.task.routing.dailyTaskRoutes
import com.q4webcamp.features.task.service.DailyTaskService
import com.q4webcamp.features.dashboard.routing.dashboardRoutes
import com.q4webcamp.features.dashboard.service.DashboardService
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.http.content.staticResources

fun Application.configureRouting() {
    val userRepository = ExposedUserRepository()
    val verificationRepository = ExposedVerificationRepository()
    val emailSender = configuredEmailSender()
    val jwtService = JwtService()
    val authService = AuthService(
        userRepository,
        verificationRepository,
        emailSender,
        jwtService,
        ExposedRefreshTokenRepository()
    )

    val boxRepository = ExposedBoxRepository()
    val boxService = BoxService(boxRepository)

    val petRepository = ExposedPetRepository()
    val petService = PetService(petRepository)

    val bookingRepository = ExposedBookingRepository()
    val dailyTaskRepository = ExposedDailyTaskRepository()
    val bookingService = BookingService(bookingRepository, petRepository, boxRepository, dailyTaskRepository, userRepository)
    val timelineService = TimelineService(bookingRepository, boxRepository, petRepository)
    val dailyTaskService = DailyTaskService(dailyTaskRepository, bookingRepository, petRepository)
    val dashboardService = DashboardService(
        bookingRepository,
        petRepository,
        boxRepository,
        ExposedUserRepository(),
        dailyTaskRepository
    )

    routing {
        healthRoutes()
        authRoutes(authService)
        boxRoutes(boxService)
        petRoutes(petService)
        bookingRoutes(bookingService)
        timelineRoutes(timelineService)
        dailyTaskRoutes(dailyTaskService)
        dashboardRoutes(dashboardService)

        staticResources("/", "web")

        get("/api/v1/status") {
            call.respondText("ZooCRM API is running")
        }
    }
}
