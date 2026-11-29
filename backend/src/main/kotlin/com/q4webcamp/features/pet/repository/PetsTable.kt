package com.q4webcamp.features.pet.repository

import com.q4webcamp.features.auth.repository.UsersTable
import org.jetbrains.exposed.v1.core.Table

object PetsTable : Table("pets") {
    val id = integer("id").autoIncrement()
    val ownerId = integer("owner_id").references(UsersTable.id)
    val name = varchar("name", 50)
    val type = varchar("type", 20)
    val breed = varchar("breed", 50).nullable()
    val dietRestrictions = text("diet_restrictions").nullable()

    override val primaryKey = PrimaryKey(id)
}
