package com.q4webcamp.features.auth.routing

import com.q4webcamp.features.auth.dto.LoginRequest
import com.q4webcamp.features.auth.dto.RegisterConfirmRequest
import com.q4webcamp.features.auth.dto.RegisterStartRequest
import com.q4webcamp.features.auth.dto.PasswordResetStartRequest
import com.q4webcamp.features.auth.dto.PasswordResetVerifyRequest
import com.q4webcamp.features.auth.dto.PasswordResetConfirmRequest
import com.q4webcamp.features.auth.dto.RefreshTokenRequest
import com.q4webcamp.features.auth.service.AuthService
import com.q4webcamp.AUTH_RATE_LIMIT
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
import io.ktor.server.plugins.ratelimit.rateLimit

fun Route.authRoutes(authService: AuthService) {
    route("/api/v1/auth") {
        rateLimit(AUTH_RATE_LIMIT) {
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

        post("/refresh") {
            call.respond(HttpStatusCode.OK, authService.refresh(call.receive<RefreshTokenRequest>()))
        }

        post("/logout") {
            call.respond(HttpStatusCode.OK, authService.logout(call.receive<RefreshTokenRequest>()))
        }

        post("/password-reset/start") {
            val request = call.receive<PasswordResetStartRequest>()
            call.respond(HttpStatusCode.OK, authService.startPasswordReset(request))
        }

        post("/password-reset/verify") {
            val request = call.receive<PasswordResetVerifyRequest>()
            call.respond(HttpStatusCode.OK, authService.verifyPasswordReset(request))
        }

        post("/password-reset/confirm") {
            val request = call.receive<PasswordResetConfirmRequest>()
            call.respond(HttpStatusCode.OK, authService.confirmPasswordReset(request))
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
}
