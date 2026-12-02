package com.q4webcamp

import com.q4webcamp.dto.ErrorResponse
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import java.sql.SQLException

class AppException(
    val status: HttpStatusCode,
    val code: String,
    message: String
) : RuntimeException(message)

fun Application.configureStatusPages() {
    install(StatusPages) {
        exception<AppException> { call, cause ->
            call.respond(
                cause.status,
                ErrorResponse(
                    cause.code,
                    cause.message ?: "Ошибка запроса"
                )
            )
        }

        exception<BadRequestException> { call, _ ->
            call.respond(
                HttpStatusCode.BadRequest,
                ErrorResponse(
                    "BAD_REQUEST",
                    "Некорректный запрос"
                )
            )
        }

        exception<SerializationException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ErrorResponse(
                    "BAD_REQUEST",
                    cause.message ?: "Некорректный формат данных в запросе"
                )
            )
        }

        exception<IllegalArgumentException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ErrorResponse(
                    "BAD_REQUEST",
                    cause.message ?: "Некорректный аргумент запроса"
                )
            )
        }

        exception<Throwable> { call, cause ->
            if (cause is CancellationException) {
                throw cause
            }

            // SQLException может быть обёрнут Exposed
            val sqlError = generateSequence(cause) {
                it.cause
            }.filterIsInstance<SQLException>()
                .firstOrNull()

            val (status, response) =
                when (sqlError?.sqlState) {
                    "23505" -> HttpStatusCode.Conflict to
                        ErrorResponse(
                            "DUPLICATE_ENTRY",
                            "Запись уже существует"
                        )

                    "23P01" -> HttpStatusCode.Conflict to
                        ErrorResponse(
                            "BOOKING_CONFLICT",
                            "Конфликт бронирования"
                        )

                    else -> {
                        call.application.log.error(
                            "Unhandled server error", cause
                        )

                        HttpStatusCode.InternalServerError to
                            ErrorResponse(
                                "INTERNAL_SERVER_ERROR",
                                "Внутренняя ошибка сервера"
                            )
                    }
                }

            call.respond(status, response)
        }

        status(HttpStatusCode.NotFound) { call, _ ->
            call.respond(
                HttpStatusCode.NotFound,
                ErrorResponse(
                    "NOT_FOUND",
                    "Ресурс не найден"
                )
            )
        }

        status(HttpStatusCode.TooManyRequests) { call, _ ->
            call.respond(
                HttpStatusCode.TooManyRequests,
                ErrorResponse("RATE_LIMITED", "Слишком много запросов. Повторите попытку позже")
            )
        }
    }
}
