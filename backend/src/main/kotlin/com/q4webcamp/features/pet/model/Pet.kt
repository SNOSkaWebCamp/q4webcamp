package com.q4webcamp.features.pet.model

import kotlinx.serialization.Serializable

@Serializable
enum class PetType {
    CAT, DOG
}

data class Pet(
    val id: Int = 0,
    val ownerId: Int,
    val name: String,
    val type: PetType,
    val breed: String? = null,
    val dietRestrictions: String? = null,
    val careInstructions: String? = null,
    val feedingTimes: List<String> = emptyList()
)
