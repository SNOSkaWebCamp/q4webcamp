package com.q4webcamp.features.auth.routing

import com.q4webcamp.features.auth.dto.LoginRequest
import com.q4webcamp.features.auth.dto.RegisterConfirmRequest
import com.q4webcamp.features.auth.dto.RegisterStartRequest
import com.q4webcamp.features.auth.service.AuthService
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.authRoutes(authService: AuthService) {
    route("/api/v1/auth") {
        post("/register/start") {
            val request = call.receive<RegisterStartRequest>()
            val response = authService.registerStart(request)
            call.respond(HttpStatusCode.OK, response)
        }

        post("/register/confirm") {
            val request = call.receive<RegisterConfirmRequest>()
            val response = authService.registerConfirm(request)
            call.respond(HttpStatusCode.Created, response)
        }

        post("/login") {
            val request = call.receive<LoginRequest>()
            val response = authService.login(request)
            call.respond(HttpStatusCode.OK, response)
        }

        authenticate("auth-jwt", optional = true) {
            get("/me") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.payload?.getClaim("userId")?.asInt()
                    ?: return@get call.respond(HttpStatusCode.Unauthorized)

                val user = authService.getCurrentUser(userId)
                call.respond(HttpStatusCode.OK, user)
            }
        }
    }
}
