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

val jwtSecretFromEnvFile = rootProject.file("../.env")
    .takeIf { it.isFile }
    ?.useLines { lines -> lines.firstOrNull { it.startsWith("JWT_SECRET=") }?.substringAfter("=") }
val configuredJwtSecret = providers.environmentVariable("JWT_SECRET").orNull ?: jwtSecretFromEnvFile

tasks.withType<JavaExec>().configureEach {
    if (!configuredJwtSecret.isNullOrBlank()) {
        environment("JWT_SECRET", configuredJwtSecret)
    }
}

tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    if (!configuredJwtSecret.isNullOrBlank()) {
        environment("JWT_SECRET", configuredJwtSecret)
    }
}


