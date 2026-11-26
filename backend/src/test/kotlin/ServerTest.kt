package com.q4webcamp

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.testing.testApplication
import kotlin.test.*

class ServerTest {

    @Test
    fun `test root endpoint`() = testApplication {
        configure()
        assertEquals(HttpStatusCode.OK, client.get("/").status)
    }

    @Test
    fun `test health endpoint returns UP when database is connected`() = testApplication {
        configure()
        val response = client.get("/api/v1/health")
        assertEquals(HttpStatusCode.OK, response.status)
        val body = response.bodyAsText()
        assertTrue(body.contains("\"status\":\"UP\""), "Body should contain status UP: $body")
        assertTrue(body.contains("\"database\":\"CONNECTED\""), "Body should contain database CONNECTED: $body")
    }

    @Test
    fun `test health endpoint returns DOWN when database check fails`() = testApplication {
        install(ContentNegotiation) {
            json()
        }
        routing {
            healthRoutes(checkDatabase = { false })
        }
        val response = client.get("/api/v1/health")
        assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
        val body = response.bodyAsText()
        assertTrue(body.contains("\"status\":\"DOWN\""), "Body should contain status DOWN: $body")
        assertTrue(body.contains("\"database\":\"DISCONNECTED\""), "Body should contain database DISCONNECTED: $body")
    }

    @Test
    fun `test not found route returns JSON error via StatusPages`() = testApplication {
        configure()
        val response = client.get("/api/v1/nonexistent-route")
        assertEquals(HttpStatusCode.NotFound, response.status)
        val body = response.bodyAsText()
        assertTrue(body.contains("\"code\":\"NOT_FOUND\""), "Body should contain NOT_FOUND code: $body")
    }
}
