package com.q4webcamp.features.auth.security

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.q4webcamp.JwtConfig
import com.q4webcamp.features.auth.model.User
import com.q4webcamp.features.auth.model.UserRole
import java.util.Date
import java.time.OffsetDateTime

class JwtService(
    private val secret: String = JwtConfig.secret,
    private val issuer: String = "zoocrm-server",
    private val audience: String = "zoocrm-clients"
) {
    private val algorithm = Algorithm.HMAC256(secret)

    fun generateToken(user: User): String {
        val expiresAt = Date.from(OffsetDateTime.now().plusMinutes(30).toInstant())

        return JWT.create()
            .withIssuer(issuer)
            .withAudience(audience)
            .withClaim("userId", user.id)
            .withClaim("email", user.email)
            .withClaim("role", user.role.name)
            .withExpiresAt(expiresAt)
            .sign(algorithm)
    }
}
