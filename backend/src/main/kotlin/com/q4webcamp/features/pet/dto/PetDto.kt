package com.q4webcamp.features.pet.dto

import com.q4webcamp.features.pet.model.Pet
import com.q4webcamp.features.pet.model.PetType
import kotlinx.serialization.Serializable

@Serializable
data class CreatePetRequest(
    val name: String,
    val type: PetType,
    val breed: String? = null,
    val dietRestrictions: String? = null
)

@Serializable
data class PetResponse(
    val id: Int,
    val ownerId: Int,
    val name: String,
    val type: PetType,
    val breed: String? = null,
    val dietRestrictions: String? = null
)

fun Pet.toResponse(): PetResponse = PetResponse(
    id = this.id,
    ownerId = this.ownerId,
    name = this.name,
    type = this.type,
    breed = this.breed,
    dietRestrictions = this.dietRestrictions
)
