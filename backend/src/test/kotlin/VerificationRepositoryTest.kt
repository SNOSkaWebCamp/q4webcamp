package com.q4webcamp

import com.q4webcamp.database.DatabaseFactory
import com.q4webcamp.features.auth.model.VerificationType
import com.q4webcamp.features.auth.repository.ExposedVerificationRepository
import io.ktor.client.request.get
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import java.time.OffsetDateTime
import kotlin.test.*

class VerificationRepositoryTest {

    private val repository = ExposedVerificationRepository()

    @Test
    fun `test verification lifecycle and atomic operations on postgres`() = testApplication {
        configure()
        client.get("/")

        val email = "test_${System.currentTimeMillis()}@zoocrm.local"
        val codeHash = "dummy_hash"
        val payload = """{"fullName":"Test Owner","phone":"+79991234567","passwordHash":"secret_hash"}"""
        val expiresAt = OffsetDateTime.now().plusMinutes(10)

        val created = DatabaseFactory.dbQuery {
            repository.create(email, codeHash, VerificationType.REGISTRATION, payload, expiresAt)
        }

        assertNotNull(created.id)
        assertEquals(email.lowercase(), created.email)
        assertEquals(5, created.attemptsLeft)
        assertNull(created.usedAt)
        assertEquals(
            Json.parseToJsonElement(payload),
            Json.parseToJsonElement(requireNotNull(created.payload))
        )

        val foundById = DatabaseFactory.dbQuery { repository.findById(created.id) }
        assertNotNull(foundById)
        assertEquals(created.id, foundById.id)

        val foundActive = DatabaseFactory.dbQuery { repository.findActive(email, VerificationType.REGISTRATION) }
        assertNotNull(foundActive)
        assertEquals(created.id, foundActive.id)

        val remainingAttempts = DatabaseFactory.dbQuery { repository.decrementAttempts(created.id) }
        assertEquals(4, remainingAttempts)

        val markResult = DatabaseFactory.dbQuery { repository.markUsed(created.id) }
        assertTrue(markResult)

        val repeatMarkResult = DatabaseFactory.dbQuery { repository.markUsed(created.id) }
        assertFalse(repeatMarkResult)

        val activeAfterUsed = DatabaseFactory.dbQuery { repository.findActive(email, VerificationType.REGISTRATION) }
        assertNull(activeAfterUsed)
    }

    @Test
    fun `test concurrent decrement attempts prevents race condition`() = testApplication {
        configure()
        client.get("/")

        val email = "concurrent_${System.currentTimeMillis()}@zoocrm.local"
        val expiresAt = OffsetDateTime.now().plusMinutes(10)

        val created = DatabaseFactory.dbQuery {
            repository.create(email, "hash", VerificationType.REGISTRATION, null, expiresAt)
        }

        runBlocking(Dispatchers.IO) {
            val jobs = (1..5).map {
                async {
                    DatabaseFactory.dbQuery {
                        repository.decrementAttempts(created.id)
                    }
                }
            }
            jobs.awaitAll()
        }

        val finalState = DatabaseFactory.dbQuery { repository.findById(created.id) }
        assertNotNull(finalState)
        assertEquals(0, finalState.attemptsLeft)

        val extraDecrement = DatabaseFactory.dbQuery { repository.decrementAttempts(created.id) }
        assertEquals(0, extraDecrement)
    }
}
