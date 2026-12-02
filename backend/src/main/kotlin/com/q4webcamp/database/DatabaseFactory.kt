package com.q4webcamp.database

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.ktor.server.config.ApplicationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction

object DatabaseFactory {
    @Volatile
    private var dataSource: HikariDataSource? = null

    @Volatile
    private var database: Database? = null

    @Synchronized
    fun init(config: ApplicationConfig) {
        check(dataSource == null) { "DatabaseFactory is already initialized" }

        val jdbcUrl = config.property("database.jdbcUrl").getString().trim()
        val username = config.property("database.username").getString().trim()
        val password = config.property("database.password").getString()
        require(jdbcUrl.startsWith("jdbc:postgresql://")) { "DB_JDBC_URL must use PostgreSQL" }
        require(username.isNotBlank()) { "DB_USERNAME is required" }
        require(password.isNotBlank() && password != "\$DB_PASSWORD") { "DB_PASSWORD is required" }

        val hikariConfig = HikariConfig().apply {
            driverClassName = "org.postgresql.Driver"
            this.jdbcUrl = jdbcUrl
            this.username = username
            this.password = password
            maximumPoolSize = 5
            minimumIdle = 1
            connectionTimeout = 5_000
            validationTimeout = 2_000
            poolName = "ZooCRM-Postgres"
        }

        val pool = HikariDataSource(hikariConfig)
        try {
            Flyway.configure()
                .dataSource(pool)
                .locations("classpath:db/migration")
                .load()
                .migrate()

            val db = Database.connect(pool)
            database = db
            dataSource = pool
        } catch (e: Exception) {
            pool.close()
            throw e
        }
    }

    suspend fun <T> dbQuery(block: suspend JdbcTransaction.() -> T): T {
        val db = database ?: error("DatabaseFactory is not initialized")
        return withContext(Dispatchers.IO) {
            suspendTransaction(db = db) {
                block()
            }
        }
    }

    @Synchronized
    fun close() {
        dataSource?.close()
        dataSource = null
        database = null
    }
}
