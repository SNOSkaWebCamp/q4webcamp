package com.q4webcamp.features.box.dto

import com.q4webcamp.features.box.model.Box
import com.q4webcamp.features.box.model.BoxSize
import com.q4webcamp.features.box.model.BoxType
import kotlinx.serialization.Serializable

@Serializable
data class CreateBoxRequest(
    val name: String,
    val size: BoxSize,
    val boxType: BoxType
)

@Serializable
data class BoxResponse(
    val id: Int,
    val name: String,
    val size: BoxSize,
    val boxType: BoxType,
    val isActive: Boolean
)

fun Box.toResponse(): BoxResponse = BoxResponse(
    id = this.id,
    name = this.name,
    size = this.size,
    boxType = this.boxType,
    isActive = this.isActive
)
