package com.q4webcamp.features.booking.repository

import com.q4webcamp.features.box.repository.BoxesTable
import com.q4webcamp.features.pet.repository.PetsTable
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.javatime.CurrentTimestampWithTimeZone
import org.jetbrains.exposed.v1.javatime.date
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

object BookingsTable : Table("bookings") {
    val id = integer("id").autoIncrement()
    val petId = integer("pet_id").references(PetsTable.id)
    val boxId = integer("box_id").references(BoxesTable.id).nullable()
    val checkInDate = date("check_in_date")
    val checkOutDate = date("check_out_date")
    val status = varchar("status", 20).default("PENDING")
    val ownerComment = text("owner_comment").nullable()
    val preferredBoxSize = varchar("preferred_box_size", 1).nullable()
    val createdAt = timestampWithTimeZone("created_at")
        .defaultExpression(CurrentTimestampWithTimeZone)

    override val primaryKey = PrimaryKey(id)
}
