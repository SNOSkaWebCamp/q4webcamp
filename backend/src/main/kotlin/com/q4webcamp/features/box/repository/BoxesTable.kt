package com.q4webcamp.features.box.repository

import org.jetbrains.exposed.v1.core.Table

object BoxesTable : Table("boxes") {
    val id = integer("id").autoIncrement()
    val name = varchar("name", 50)
    val size = varchar("size", 20)
    val boxType = varchar("box_type", 20)
    val isActive = bool("is_active").default(true)

    override val primaryKey = PrimaryKey(id)
}
