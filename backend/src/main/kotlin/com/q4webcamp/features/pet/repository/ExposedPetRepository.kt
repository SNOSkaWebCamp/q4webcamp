package com.q4webcamp.features.pet.repository

import com.q4webcamp.features.pet.model.Pet
import com.q4webcamp.features.pet.model.PetType
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

class ExposedPetRepository : PetRepository {

    override fun findAll(): List<Pet> {
        return PetsTable
            .selectAll()
            .map { toPet(it) }
    }

    override fun findByOwnerId(ownerId: Int): List<Pet> {
        return PetsTable
            .selectAll()
            .where { PetsTable.ownerId eq ownerId }
            .map { toPet(it) }
    }

    override fun findById(id: Int): Pet? {
        return PetsTable
            .selectAll()
            .where { PetsTable.id eq id }
            .singleOrNull()
            ?.let { toPet(it) }
    }

    override fun create(
        ownerId: Int,
        name: String,
        type: PetType,
        breed: String?,
        dietRestrictions: String?,
        careInstructions: String?,
        feedingTimes: List<String>,
        birthDate: LocalDate?
    ): Pet {
        val generatedId = PetsTable.insert { row ->
            row[PetsTable.ownerId] = ownerId
            row[PetsTable.name] = name.trim()
            row[PetsTable.type] = type.name
            row[PetsTable.breed] = breed?.trim()?.ifBlank { null }
            row[PetsTable.birthDate] = birthDate
            row[PetsTable.dietRestrictions] = dietRestrictions?.trim()?.ifBlank { null }
            row[PetsTable.careInstructions] = careInstructions?.trim()?.ifBlank { null }
            row[PetsTable.feedingTimes] = Json.encodeToString(feedingTimes)
        }[PetsTable.id]

        return findById(generatedId)
            ?: throw IllegalStateException("Не удалось найти созданного питомца с id=$generatedId")
    }

    private fun toPet(row: ResultRow): Pet = Pet(
        id = row[PetsTable.id],
        ownerId = row[PetsTable.ownerId],
        name = row[PetsTable.name],
        type = PetType.valueOf(row[PetsTable.type]),
        breed = row[PetsTable.breed],
        birthDate = row[PetsTable.birthDate],
        dietRestrictions = row[PetsTable.dietRestrictions],
        careInstructions = row[PetsTable.careInstructions],
        feedingTimes = Json.decodeFromString(row[PetsTable.feedingTimes])
    )
}
