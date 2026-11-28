package com.q4webcamp.features.box.repository

import com.q4webcamp.features.box.model.Box
import com.q4webcamp.features.box.model.BoxSize
import com.q4webcamp.features.box.model.BoxType

interface BoxRepository {
    fun findAll(onlyActive: Boolean = true): List<Box>
    fun findById(id: Int): Box?
    fun findByName(name: String): Box?
    fun create(name: String, size: BoxSize, boxType: BoxType): Box
}
