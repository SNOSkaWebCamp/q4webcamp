package com.q4webcamp.features.box.model

import kotlinx.serialization.Serializable

@Serializable
enum class BoxSize {
    S, M, L
}

@Serializable
enum class BoxType {
    CAT, DOG
}

data class Box(
    val id: Int = 0,
    val name: String,
    val size: BoxSize,
    val boxType: BoxType,
    val isActive: Boolean = true
)
