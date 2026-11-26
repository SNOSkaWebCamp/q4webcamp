package com.q4webcamp

import com.q4webcamp.database.DatabaseFactory
import com.q4webcamp.dto.HealthResponse
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.CancellationException
import org.jetbrains.exposed.v1.jdbc.selectValue

fun Route.healthRoutes(
    checkDatabase: suspend () -> Boolean = {
        DatabaseFactory.dbQuery {
            selectValue(1) == 1
        }
    }
) {
    get("/api/v1/health") {
        val connected = try {
            checkDatabase()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            call.application.log.warn("Database healthcheck failed", e)
            false
        }

        if (connected) {
            call.respond(
                HttpStatusCode.OK,
                HealthResponse("UP", "CONNECTED")
            )
        } else {
            call.respond(
                HttpStatusCode.ServiceUnavailable,
                HealthResponse("DOWN", "DISCONNECTED")
            )
        }
    }
}
