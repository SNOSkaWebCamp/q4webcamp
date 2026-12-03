package com.q4webcamp.features.pet.dto

import com.q4webcamp.features.pet.model.Pet
import com.q4webcamp.features.pet.model.PetType
import kotlinx.serialization.Serializable

@Serializable
data class CreatePetRequest(
    val name: String,
    val type: PetType,
    val breed: String? = null,
    val birthDate: String? = null,
    val dietRestrictions: String? = null,
    val careInstructions: String? = null,
    val feedingTimes: List<String> = emptyList()
)

@Serializable
data class PetResponse(
    val id: Int,
    val ownerId: Int,
    val name: String,
    val type: PetType,
    val breed: String? = null,
    val birthDate: String? = null,
    val dietRestrictions: String? = null,
    val careInstructions: String? = null,
    val feedingTimes: List<String> = emptyList()
)

fun Pet.toResponse(): PetResponse = PetResponse(
    id = this.id,
    ownerId = this.ownerId,
    name = this.name,
    type = this.type,
    breed = this.breed,
    birthDate = this.birthDate?.toString(),
    dietRestrictions = this.dietRestrictions,
    careInstructions = this.careInstructions,
    feedingTimes = this.feedingTimes
)
