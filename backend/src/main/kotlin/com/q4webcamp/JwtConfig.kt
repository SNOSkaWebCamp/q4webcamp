package com.q4webcamp

object JwtConfig {
    val secret: String by lazy {
        System.getenv("JWT_SECRET")
            ?.takeIf { it.isNotBlank() }
            ?: error("JWT_SECRET environment variable is required")
    }
}
