package com.q4webcamp

import com.q4webcamp.database.DatabaseFactory
import com.q4webcamp.features.auth.model.UserRole
import com.q4webcamp.features.auth.repository.ExposedUserRepository
import com.q4webcamp.features.auth.repository.UsersTable
import com.q4webcamp.features.booking.model.BookingStatus
import com.q4webcamp.features.booking.repository.BookingsTable
import com.q4webcamp.features.booking.repository.ExposedBookingRepository
import com.q4webcamp.features.booking.service.BookingService
import com.q4webcamp.features.box.model.BoxSize
import com.q4webcamp.features.box.model.BoxType
import com.q4webcamp.features.box.repository.BoxesTable
import com.q4webcamp.features.box.repository.ExposedBoxRepository
import com.q4webcamp.features.pet.model.PetType
import com.q4webcamp.features.pet.repository.ExposedPetRepository
import com.q4webcamp.features.pet.repository.PetsTable
import com.q4webcamp.features.task.repository.ExposedDailyTaskRepository
import io.ktor.http.HttpStatusCode
import io.ktor.client.request.get
import io.ktor.server.testing.testApplication
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import java.sql.SQLException
import java.time.LocalDate
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class BookingAccessIntegrationTest {
    private val users = ExposedUserRepository()
    private val pets = ExposedPetRepository()
    private val boxes = ExposedBoxRepository()
    private val bookings = ExposedBookingRepository()

    @Test
    fun `owner only sees own bookings and cannot open another owners booking`() = testApplication {
        configure()
        client.get("/")
        val fixture = createFixture()

        try {
            val service = bookingService()
            val visibleBookings = service.getBookings(fixture.secondOwnerId, UserRole.OWNER, null)
            assertEquals(setOf(fixture.secondBookingId), visibleBookings.map { it.id }.toSet())

            val failure = try {
                service.getBooking(fixture.firstBookingId, fixture.secondOwnerId, UserRole.OWNER)
                null
            } catch (exception: AppException) {
                exception
            }
            val accessError = assertNotNull(failure)
            assertEquals(HttpStatusCode.NotFound, accessError.status)
        } finally {
            deleteFixture(fixture)
        }
    }

    @Test
    fun `postgres rejects overlapping bookings for the same box`() = testApplication {
        configure()
        client.get("/")
        val fixture = createFixture()

        try {
            DatabaseFactory.dbQuery {
                bookings.updateStatus(
                    fixture.firstBookingId,
                    BookingStatus.PENDING,
                    BookingStatus.CONFIRMED,
                    fixture.boxId
                )
            }

            val failure = try {
                DatabaseFactory.dbQuery {
                    bookings.updateStatus(
                        fixture.secondBookingId,
                        BookingStatus.PENDING,
                        BookingStatus.CONFIRMED,
                        fixture.boxId
                    )
                }
                null
            } catch (exception: Exception) {
                exception
            }
            val conflict = assertNotNull(failure)
            val sqlError = generateSequence<Throwable>(conflict) { it.cause }
                .filterIsInstance<SQLException>()
                .firstOrNull()
            assertEquals("23P01", sqlError?.sqlState)

            val secondBooking = DatabaseFactory.dbQuery { bookings.findById(fixture.secondBookingId) }
            assertEquals(BookingStatus.PENDING, secondBooking?.status)
        } finally {
            deleteFixture(fixture)
        }
    }

    private suspend fun createFixture(): Fixture {
        val suffix = UUID.randomUUID().toString().replace("-", "")
        return DatabaseFactory.dbQuery {
            val firstOwner = users.create("first_$suffix@tests.local", "hash", UserRole.OWNER, "First Owner", "+70000000001")
            val secondOwner = users.create("second_$suffix@tests.local", "hash", UserRole.OWNER, "Second Owner", "+70000000002")
            val firstPet = pets.create(firstOwner.id, "First Pet", PetType.DOG, null, null, null, emptyList())
            val secondPet = pets.create(secondOwner.id, "Second Pet", PetType.DOG, null, null, null, emptyList())
            val box = boxes.create("box_$suffix", BoxSize.M, BoxType.DOG)
            val checkIn = LocalDate.now().plusDays(10)
            val firstBooking = bookings.create(firstPet.id, checkIn, checkIn.plusDays(3), null)
            val secondBooking = bookings.create(secondPet.id, checkIn.plusDays(1), checkIn.plusDays(4), null)

            Fixture(
                firstOwnerId = firstOwner.id,
                secondOwnerId = secondOwner.id,
                firstPetId = firstPet.id,
                secondPetId = secondPet.id,
                boxId = box.id,
                firstBookingId = firstBooking.id,
                secondBookingId = secondBooking.id
            )
        }
    }

    private suspend fun deleteFixture(fixture: Fixture) {
        DatabaseFactory.dbQuery {
            BookingsTable.deleteWhere { BookingsTable.id inList setOf(fixture.firstBookingId, fixture.secondBookingId) }
            PetsTable.deleteWhere { PetsTable.id inList setOf(fixture.firstPetId, fixture.secondPetId) }
            BoxesTable.deleteWhere { BoxesTable.id eq fixture.boxId }
            UsersTable.deleteWhere { UsersTable.id inList setOf(fixture.firstOwnerId, fixture.secondOwnerId) }
        }
    }

    private fun bookingService() = BookingService(
        bookings,
        pets,
        boxes,
        ExposedDailyTaskRepository()
    )

    private data class Fixture(
        val firstOwnerId: Int,
        val secondOwnerId: Int,
        val firstPetId: Int,
        val secondPetId: Int,
        val boxId: Int,
        val firstBookingId: Int,
        val secondBookingId: Int
    )
}
