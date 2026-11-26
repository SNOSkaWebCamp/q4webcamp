package com.q4webcamp.database

import io.ktor.server.application.*

fun Application.configureDatabases() {
    DatabaseFactory.init(environment.config)

    monitor.subscribe(ApplicationStopped) {
        DatabaseFactory.close()
    }
}
