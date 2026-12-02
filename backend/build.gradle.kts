plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(ktorLibs.plugins.ktor)
    alias(libs.plugins.kotlin.serialization)
}

group = "com.q4webcamp"
version = "1.0.0-SNAPSHOT"

application {
    mainClass = "io.ktor.server.netty.EngineMain"
}
tasks.processResources {
    from(rootProject.projectDir.parentFile.resolve("frontend/dist")) {
        into("web")
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(ktorLibs.serialization.kotlinx.json)
    implementation(ktorLibs.server.callLogging)
    implementation(ktorLibs.server.config.yaml)
    implementation(ktorLibs.server.contentNegotiation)
    implementation(ktorLibs.server.core)
    implementation(ktorLibs.server.cors)
    implementation(ktorLibs.server.rateLimit)
    implementation(ktorLibs.server.netty)
    implementation(libs.logback.classic)

    implementation(ktorLibs.server.statusPages)

    implementation(ktorLibs.server.auth)
    implementation(ktorLibs.server.auth.jwt)

    implementation(libs.postgres.driver)
    implementation(libs.hikari.cp)

    implementation(libs.exposed.core)
    implementation(libs.exposed.jdbc)
    implementation(libs.exposed.javatime)
    implementation(libs.exposed.json)

    implementation(libs.flyway.core)
    implementation(libs.flyway.postgres)

    implementation(libs.jbcrypt)
    implementation(libs.jakarta.mail)

    testImplementation(kotlin("test"))
    testImplementation(ktorLibs.server.testHost)
}

tasks.test {
    useJUnitPlatform()
}

val localEnvFile = rootProject.file("../.env")
val localEnv = if (localEnvFile.isFile) {
    localEnvFile.readLines()
        .map(String::trim)
        .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains("=") }
        .associate { line ->
            val separator = line.indexOf('=')
            line.substring(0, separator).trim() to line.substring(separator + 1).trim().trim('"', '\'')
        }
} else {
    emptyMap()
}
val postgresDatabase = localEnv["POSTGRES_DB"] ?: "zoocrm_db"
val postgresUser = localEnv["POSTGRES_USER"] ?: "zoocrm_admin"
val postgresPort = localEnv["POSTGRES_PORT"] ?: "5433"
val runtimeEnv = localEnv.toMutableMap().apply {
    putIfAbsent("DB_JDBC_URL", "jdbc:postgresql://localhost:$postgresPort/$postgresDatabase")
    putIfAbsent("DB_USERNAME", postgresUser)
    localEnv["POSTGRES_PASSWORD"]?.let { putIfAbsent("DB_PASSWORD", it) }
}

tasks.withType<JavaExec>().configureEach {
    runtimeEnv.forEach { (key, value) ->
        if (System.getenv(key).isNullOrBlank()) environment(key, value)
    }
}

tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    runtimeEnv.forEach { (key, value) ->
        if (System.getenv(key).isNullOrBlank()) environment(key, value)
    }
}


