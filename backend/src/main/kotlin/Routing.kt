package com.q4webcamp

import com.q4webcamp.features.auth.repository.ExposedUserRepository
import com.q4webcamp.features.auth.repository.ExposedVerificationRepository
import com.q4webcamp.features.auth.routing.authRoutes
import com.q4webcamp.features.auth.security.JwtService
import com.q4webcamp.features.auth.service.AuthService
import com.q4webcamp.features.auth.service.SmtpEmailSender
import com.q4webcamp.features.box.repository.ExposedBoxRepository
import com.q4webcamp.features.box.routing.boxRoutes
import com.q4webcamp.features.box.service.BoxService
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Application.configureRouting() {
    val userRepository = ExposedUserRepository()
    val verificationRepository = ExposedVerificationRepository()
    val emailSender = SmtpEmailSender()
    val jwtService = JwtService()
    val authService = AuthService(userRepository, verificationRepository, emailSender, jwtService)

    val boxRepository = ExposedBoxRepository()
    val boxService = BoxService(boxRepository)

    routing {
        healthRoutes()
        authRoutes(authService)
        boxRoutes(boxService)

        get("/") {
            call.respondText("Hello, World!")
        }
        get("/json/kotlinx-serialization") {
            call.respond(mapOf("hello" to "world"))
        }
    }
}
