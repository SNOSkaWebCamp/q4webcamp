package com.q4webcamp.features.auth.repository

import com.q4webcamp.features.auth.model.User
import com.q4webcamp.features.auth.model.UserRole
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

class ExposedUserRepository : UserRepository {

    override fun findByEmail(email: String): User? {
        val cleanEmail = email.trim().lowercase()

        return UsersTable
            .selectAll()
            .where { UsersTable.email.lowerCase() eq cleanEmail }
            .singleOrNull()
            ?.let { toUser(it) }
    }

    override fun findByPhone(phone: String): User? {
        val cleanPhone = phone.trim()

        return UsersTable
            .selectAll()
            .where { UsersTable.phone eq cleanPhone }
            .singleOrNull()
            ?.let { toUser(it) }
    }

    override fun findById(id: Int): User? {
        return UsersTable
            .selectAll()
            .where { UsersTable.id eq id }
            .singleOrNull()
            ?.let { toUser(it) }
    }

    override fun findByIds(ids: Set<Int>): List<User> {
        if (ids.isEmpty()) return emptyList()
        return UsersTable
            .selectAll()
            .where { UsersTable.id inList ids }
            .map(::toUser)
    }

    override fun updatePassword(email: String, passwordHash: String): Boolean {
        val cleanEmail = email.trim().lowercase()
        return UsersTable.update({ UsersTable.email.lowerCase() eq cleanEmail }) {
            it[UsersTable.passwordHash] = passwordHash
        } > 0
    }

    override fun create(
        email: String,
        passwordHash: String,
        role: UserRole,
        fullName: String,
        phone: String
    ): User {
        val cleanEmail = email.trim().lowercase()

        val generatedId = UsersTable.insert { row ->
            row[UsersTable.email] = cleanEmail
            row[UsersTable.passwordHash] = passwordHash
            row[UsersTable.role] = role.name
            row[UsersTable.fullName] = fullName.trim()
            row[UsersTable.phone] = phone.trim()
            row[UsersTable.isActive] = true
        }[UsersTable.id]

        return findById(generatedId)
            ?: throw IllegalStateException("Не удалось найти созданного пользователя с id=$generatedId")
    }

    private fun toUser(row: ResultRow): User {
        return User(
            id = row[UsersTable.id],
            email = row[UsersTable.email],
            passwordHash = row[UsersTable.passwordHash],
            role = UserRole.valueOf(row[UsersTable.role]),
            fullName = row[UsersTable.fullName],
            phone = row[UsersTable.phone],
            isActive = row[UsersTable.isActive],
            emailVerifiedAt = row[UsersTable.emailVerifiedAt],
            createdAt = row[UsersTable.createdAt]
        )
    }
}
