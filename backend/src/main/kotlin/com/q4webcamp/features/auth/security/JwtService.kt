git switch feat/backend-devpackage com.q4webcamp.features.auth.security

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.q4webcamp.JwtConfig
import com.q4webcamp.features.auth.model.User
import com.q4webcamp.features.auth.model.UserRole
import java.util.Date

class JwtService(
    private val secret: String = JwtConfig.secret,
    private val issuer: String = "zoocrm-server",
    private val audience: String = "zoocrm-clients"
) {
    private val algorithm = Algorithm.HMAC256(secret)

    fun generateToken(user: User): String {
        val validityDays = if (user.role == UserRole.ADMIN) 2L else 7L
        val expiresAt = Date(System.currentTimeMillis() + validityDays * 24 * 60 * 60 * 1000)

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
