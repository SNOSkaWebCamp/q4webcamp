package com.q4webcamp.features.timeline.routing

import com.q4webcamp.features.auth.model.UserRole
import com.q4webcamp.features.auth.security.requireRole
import com.q4webcamp.features.timeline.service.TimelineService
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.request.*
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route

fun Route.timelineRoutes(timelineService: TimelineService) {
    authenticate("auth-jwt") {
        route("/api/v1/timeline") {
            get {
                call.requireRole(UserRole.ADMIN)
                val response = timelineService.getTimeline(
                    fromValue = call.request.queryParameters["from"],
                    toValue = call.request.queryParameters["to"]
                )
                call.respond(HttpStatusCode.OK, response)
            }
        }
    }
}
