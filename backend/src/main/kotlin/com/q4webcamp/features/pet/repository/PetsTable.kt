package com.q4webcamp.features.pet.repository

import com.q4webcamp.features.auth.repository.UsersTable
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.json.jsonb
import org.jetbrains.exposed.v1.javatime.date

object PetsTable : Table("pets") {
    val id = integer("id").autoIncrement()
    val ownerId = integer("owner_id").references(UsersTable.id)
    val name = varchar("name", 50)
    val type = varchar("type", 20)
    val breed = varchar("breed", 50).nullable()
    val birthDate = date("birth_date").nullable()
    val dietRestrictions = text("diet_restrictions").nullable()
    val careInstructions = text("care_instructions").nullable()
    val feedingTimes = jsonb<String>("feeding_times", { it }, { it })

    override val primaryKey = PrimaryKey(id)
}
