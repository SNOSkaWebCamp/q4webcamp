package com.q4webcamp.features.box.repository

import com.q4webcamp.features.box.model.Box
import com.q4webcamp.features.box.model.BoxSize
import com.q4webcamp.features.box.model.BoxType
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll

class ExposedBoxRepository : BoxRepository {

    override fun findAll(onlyActive: Boolean): List<Box> {
        val query = BoxesTable.selectAll()
        if (onlyActive) {
            query.where { BoxesTable.isActive eq true }
        }
        return query.map { toBox(it) }
    }

    override fun findById(id: Int): Box? {
        return BoxesTable
            .selectAll()
            .where { BoxesTable.id eq id }
            .singleOrNull()
            ?.let { toBox(it) }
    }

    override fun findByName(name: String): Box? {
        val cleanName = name.trim().lowercase()
        return BoxesTable
            .selectAll()
            .where { BoxesTable.name.lowerCase() eq cleanName }
            .singleOrNull()
            ?.let { toBox(it) }
    }

    override fun create(name: String, size: BoxSize, boxType: BoxType): Box {
        val cleanName = name.trim()
        val generatedId = BoxesTable.insert { row ->
            row[BoxesTable.name] = cleanName
            row[BoxesTable.size] = size.name
            row[BoxesTable.boxType] = boxType.name
            row[BoxesTable.isActive] = true
        }[BoxesTable.id]

        return findById(generatedId)
            ?: throw IllegalStateException("Не удалось найти созданный бокс с id=$generatedId")
    }

    private fun toBox(row: ResultRow): Box = Box(
        id = row[BoxesTable.id],
        name = row[BoxesTable.name],
        size = BoxSize.valueOf(row[BoxesTable.size]),
        boxType = BoxType.valueOf(row[BoxesTable.boxType]),
        isActive = row[BoxesTable.isActive]
    )
}
