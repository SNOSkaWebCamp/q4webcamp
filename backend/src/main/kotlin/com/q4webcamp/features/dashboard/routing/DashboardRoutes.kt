package com.q4webcamp.features.dashboard.routing

import com.q4webcamp.features.auth.model.UserRole
import com.q4webcamp.features.auth.security.requireRole
import com.q4webcamp.features.dashboard.service.DashboardService
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.request.*
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route

fun Route.dashboardRoutes(service: DashboardService) {
    authenticate("auth-jwt") {
        route("/api/v1/dashboard/guests") {
            get {
                call.requireRole(UserRole.ADMIN)
                val dashboard = service.getGuests(call.request.queryParameters["date"])
                call.respond(HttpStatusCode.OK, dashboard)
            }
        }
    }
}
