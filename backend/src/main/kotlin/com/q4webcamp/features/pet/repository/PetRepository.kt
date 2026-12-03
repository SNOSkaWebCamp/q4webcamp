package com.q4webcamp.features.pet.repository

import com.q4webcamp.features.pet.model.Pet
import com.q4webcamp.features.pet.model.PetType
import java.time.LocalDate

interface PetRepository {
    fun findAll(): List<Pet>
    fun findByOwnerId(ownerId: Int): List<Pet>
    fun findById(id: Int): Pet?
    fun create(
        ownerId: Int,
        name: String,
        type: PetType,
        breed: String?,
        dietRestrictions: String?,
        careInstructions: String?,
        feedingTimes: List<String>,
        birthDate: LocalDate? = null
    ): Pet
}
