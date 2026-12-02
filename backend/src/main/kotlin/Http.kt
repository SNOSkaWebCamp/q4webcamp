package com.q4webcamp

import io.ktor.server.application.*
import io.ktor.http.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.plugins.ratelimit.RateLimit
import io.ktor.server.plugins.ratelimit.RateLimitName
import kotlin.time.Duration.Companion.minutes
import io.ktor.server.response.*
import java.net.URI

val AUTH_RATE_LIMIT = RateLimitName("auth")

fun Application.configureHttp() {
    install(RateLimit) {
        register(AUTH_RATE_LIMIT) {
            rateLimiter(limit = 10, refillPeriod = 1.minutes)
            requestKey { call -> call.request.local.remoteHost }
        }
    }

    install(CORS) {
        allowMethod(HttpMethod.Options)
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Delete)
        allowMethod(HttpMethod.Patch)
        allowHeader(HttpHeaders.Authorization)
        allowHeader(HttpHeaders.ContentType)
        val configuredOrigins = System.getenv("CORS_ALLOWED_ORIGINS")
            ?.takeIf(String::isNotBlank)
            ?.split(',')
            ?.map(String::trim)
            ?.filter(String::isNotBlank)
            ?: listOf("http://localhost:5173", "http://127.0.0.1:5173")

        configuredOrigins.forEach { origin ->
            val uri = URI(origin)
            val scheme = requireNotNull(uri.scheme?.lowercase()) { "CORS origin must include a scheme: $origin" }
            require(scheme == "http" || scheme == "https") { "CORS origin must use HTTP or HTTPS: $origin" }
            require(!uri.host.isNullOrBlank() && uri.userInfo == null && uri.query == null && uri.fragment == null) {
                "Invalid CORS origin: $origin"
            }
            require(uri.path.isNullOrEmpty() || uri.path == "/") { "CORS origin must not include a path: $origin" }
            val host = if (uri.port == -1) uri.host else "${uri.host}:${uri.port}"
            allowHost(host, schemes = listOf(scheme))
        }
    }
}
