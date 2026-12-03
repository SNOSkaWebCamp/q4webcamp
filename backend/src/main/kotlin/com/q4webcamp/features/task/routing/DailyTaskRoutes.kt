package com.q4webcamp.features.task.routing

import com.q4webcamp.AppException
import com.q4webcamp.features.auth.model.UserRole
import com.q4webcamp.features.auth.security.getUserId
import com.q4webcamp.features.auth.security.getUserRole
import com.q4webcamp.features.auth.security.requireRole
import com.q4webcamp.features.task.dto.CreateDailyTaskRequest
import com.q4webcamp.features.task.dto.UpdateDailyTaskRequest
import com.q4webcamp.features.task.service.DailyTaskService
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.request.*
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.dailyTaskRoutes(service: DailyTaskService) {
    authenticate("auth-jwt") {
        route("/api/v1/tasks") {
            get("/report") {
                call.requireRole(UserRole.OWNER)
                val petId = call.request.queryParameters["petId"]?.toIntOrNull()
                    ?: throw AppException(HttpStatusCode.BadRequest, "INVALID_PET_ID", "Некорректный ID питомца")
                val report = service.getCareReport(
                    ownerId = call.getUserId(),
                    petId = petId,
                    fromValue = call.request.queryParameters["from"],
                    toValue = call.request.queryParameters["to"]
                )
                call.respond(HttpStatusCode.OK, report)
            }
            get {
                call.requireRole(UserRole.ADMIN, UserRole.OWNER)
                call.respond(HttpStatusCode.OK, service.getTasks(
                    userId = call.getUserId(),
                    role = call.getUserRole(),
                    dateValue = call.request.queryParameters["date"]
                ))
            }
            post {
                call.requireRole(UserRole.ADMIN)
                val task = service.createTask(call.getUserId(), call.receive<CreateDailyTaskRequest>())
                call.respond(HttpStatusCode.Created, task)
            }
            patch("/{id}") {
                call.requireRole(UserRole.ADMIN)
                val id = call.taskId()
                call.respond(HttpStatusCode.OK, service.updateTask(id, call.receive<UpdateDailyTaskRequest>()))
            }
            patch("/{id}/toggle") {
                call.requireRole(UserRole.ADMIN)
                call.respond(HttpStatusCode.OK, service.toggleTask(call.taskId(), call.getUserId()))
            }
            delete("/{id}") {
                call.requireRole(UserRole.ADMIN)
                service.deleteTask(call.taskId())
                call.respond(HttpStatusCode.NoContent)
            }
        }
    }
}

private fun io.ktor.server.application.ApplicationCall.taskId(): Int = parameters["id"]?.toIntOrNull()
    ?: throw AppException(HttpStatusCode.BadRequest, "INVALID_ID", "Некорректный ID задачи")
