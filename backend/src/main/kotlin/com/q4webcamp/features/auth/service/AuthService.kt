package com.q4webcamp.features.auth.service

import com.q4webcamp.AppException
import com.q4webcamp.database.DatabaseFactory
import com.q4webcamp.features.auth.dto.AuthResponse
import com.q4webcamp.features.auth.dto.LoginRequest
import com.q4webcamp.features.auth.dto.MessageResponse
import com.q4webcamp.features.auth.dto.PasswordResetConfirmRequest
import com.q4webcamp.features.auth.dto.PasswordResetStartRequest
import com.q4webcamp.features.auth.dto.PasswordResetVerifyRequest
import com.q4webcamp.features.auth.dto.RegisterConfirmRequest
import com.q4webcamp.features.auth.dto.RegisterStartRequest
import com.q4webcamp.features.auth.dto.UserResponse
import com.q4webcamp.features.auth.dto.toResponse
import com.q4webcamp.features.auth.model.User
import com.q4webcamp.features.auth.model.UserRole
import com.q4webcamp.features.auth.model.VerificationType
import com.q4webcamp.features.auth.repository.UserRepository
import com.q4webcamp.features.auth.repository.VerificationRepository
import com.q4webcamp.features.auth.security.JwtService
import com.q4webcamp.features.auth.security.PasswordHasher
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.OffsetDateTime
import kotlin.random.Random

class AuthService(
    private val userRepository: UserRepository,
    private val verificationRepository: VerificationRepository,
    private val emailSender: EmailSender,
    private val jwtService: JwtService
) {

    suspend fun registerStart(request: RegisterStartRequest): MessageResponse {
        val cleanEmail = request.email.trim().lowercase()

        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            throw AppException(
                HttpStatusCode.BadRequest,
                "INVALID_EMAIL",
                "Электронная почта некорректного формата"
            )
        }

        if (request.password.length < 6) {
            throw AppException(
                HttpStatusCode.BadRequest,
                "WEAK_PASSWORD",
                "Пароль должен состоять минимум из 6 символов"
            )
        }

        if (request.fullName.isBlank() || request.phone.isBlank()) {
            throw AppException(
                HttpStatusCode.BadRequest,
                "EMPTY_FIELDS",
                "Заполните все поля"
            )
        }

        val exisUser = DatabaseFactory.dbQuery {
            userRepository.findByEmail(cleanEmail)
        }

        if (exisUser != null) {
            throw AppException(
                HttpStatusCode.Conflict,
                "DUPLICATE_EMAIL",
                "Этот почтовый адрес уже зарегистрирован"
            )
        }

        val code = Random.nextInt(100000, 1000000).toString()

        val passwordHash = PasswordHasher.hash(request.password)
        val codeHash = PasswordHasher.hash(code)

        val payload = buildJsonObject {
            put("fullName", request.fullName.trim())
            put("phone", request.phone.trim())
            put("passwordHash", passwordHash)
        }.toString()

        val expiresAt = OffsetDateTime.now().plusMinutes(10)
        DatabaseFactory.dbQuery {
            verificationRepository.create(
                email = cleanEmail,
                codeHash = codeHash,
                type = VerificationType.REGISTRATION,
                payload = payload,
                expiresAt = expiresAt
            )
        }

        emailSender.sendVerificationCode(cleanEmail, code)

        return MessageResponse("Код подтверждения отправлен на вашу электронную почту")
    }

    suspend fun registerConfirm(request: RegisterConfirmRequest): AuthResponse {
        val cleanEmail = request.email.trim().lowercase()

        val verification = DatabaseFactory.dbQuery {
            verificationRepository.findActive(cleanEmail, VerificationType.REGISTRATION)
        } ?: throw AppException(
            HttpStatusCode.BadRequest,
            "EXPIRED_CODE",
            "Код не найден или срок его действия истек"
        )

        val isCodeValid = PasswordHasher.verify(request.code.trim(), verification.codeHash)
        if (!isCodeValid) {
            val remainingAttempts = DatabaseFactory.dbQuery {
                verificationRepository.decrementAttempts(verification.id)
            }
            throw AppException(
                HttpStatusCode.BadRequest,
                "INVALID_CODE",
                "Неверный проверочный код. Осталось попыток: $remainingAttempts"
            )
        }

        val isMarked = DatabaseFactory.dbQuery {
            verificationRepository.markUsed(verification.id)
        }
        if (!isMarked) {
            throw AppException(
                HttpStatusCode.Conflict,
                "ALREADY_USED",
                "Заявка уже была подтверждена"
            )
        }

        val jsonObject = Json.parseToJsonElement(verification.payload ?: "{}").jsonObject
        val fullName = jsonObject["fullName"]?.jsonPrimitive?.content ?: ""
        val phone = jsonObject["phone"]?.jsonPrimitive?.content ?: ""
        val passwordHash = jsonObject["passwordHash"]?.jsonPrimitive?.content ?: ""

        val newUser = DatabaseFactory.dbQuery {
            userRepository.create(
                email = verification.email,
                passwordHash = passwordHash,
                role = UserRole.OWNER,
                fullName = fullName,
                phone = phone
            )
        }

        val token = jwtService.generateToken(newUser)
        return AuthResponse(token, newUser.toResponse())
    }

    suspend fun login(request: LoginRequest): AuthResponse {
        val cleanEmail = request.email.trim().lowercase()

        val user = DatabaseFactory.dbQuery {
            userRepository.findByEmail(cleanEmail)
        } ?: throw AppException(
            HttpStatusCode.Unauthorized,
            "INVALID_CREDENTIALS",
            "Неверный логин или пароль"
        )

        if (!user.isActive) {
            throw AppException(
                HttpStatusCode.Forbidden,
                "ACCOUNT_DISABLED",
                "Аккаунт заблокирован"
            )
        }

        val isPasswordValid = PasswordHasher.verify(request.password, user.passwordHash)
        if (!isPasswordValid) {
            throw AppException(
                HttpStatusCode.Unauthorized,
                "INVALID_CREDENTIALS",
                "Неверный логин или пароль"
            )
        }

        val token = jwtService.generateToken(user)
        return AuthResponse(token, user.toResponse())
    }

    suspend fun getCurrentUser(userId: Int): UserResponse {
        val user = DatabaseFactory.dbQuery {
            userRepository.findById(userId)
        } ?: throw AppException(HttpStatusCode.NotFound, "USER_NOT_FOUND", "Пользователь не найден")

        return user.toResponse()
    }

    suspend fun startPasswordReset(request: PasswordResetStartRequest): MessageResponse {
        val email = request.email.trim().lowercase()
        if (!email.contains("@") || !email.contains(".")) {
            throw AppException(HttpStatusCode.BadRequest, "INVALID_EMAIL", "Электронная почта некорректного формата")
        }

        val user = DatabaseFactory.dbQuery { userRepository.findByEmail(email) }
        if (user != null) {
            val code = Random.nextInt(100000, 1000000).toString()
            DatabaseFactory.dbQuery {
                verificationRepository.create(
                    email = email,
                    codeHash = PasswordHasher.hash(code),
                    type = VerificationType.PASSWORD_RESET,
                    payload = null,
                    expiresAt = OffsetDateTime.now().plusMinutes(10)
                )
            }
            emailSender.sendVerificationCode(email, code)
        }

        return MessageResponse("Если аккаунт с такой почтой существует, мы отправили код подтверждения")
    }

    suspend fun verifyPasswordReset(request: PasswordResetVerifyRequest): MessageResponse {
        val verification = getValidResetVerification(request.email, request.code)
        if (verification == null) {
            throw AppException(HttpStatusCode.BadRequest, "INVALID_CODE", "Неверный или просроченный код")
        }
        return MessageResponse("Почта подтверждена")
    }

    suspend fun confirmPasswordReset(request: PasswordResetConfirmRequest): MessageResponse {
        if (request.password.length < 6) {
            throw AppException(HttpStatusCode.BadRequest, "WEAK_PASSWORD", "Пароль должен состоять минимум из 6 символов")
        }
        val email = request.email.trim().lowercase()
        val verification = getValidResetVerification(email, request.code)
            ?: throw AppException(HttpStatusCode.BadRequest, "INVALID_CODE", "Неверный или просроченный код")

        val marked = DatabaseFactory.dbQuery { verificationRepository.markUsed(verification.id) }
        if (!marked) {
            throw AppException(HttpStatusCode.Conflict, "ALREADY_USED", "Код уже использован или истёк")
        }
        val updated = DatabaseFactory.dbQuery {
            userRepository.updatePassword(email, PasswordHasher.hash(request.password))
        }
        if (!updated) {
            throw AppException(HttpStatusCode.NotFound, "USER_NOT_FOUND", "Пользователь не найден")
        }
        return MessageResponse("Пароль успешно изменён")
    }

    private suspend fun getValidResetVerification(emailValue: String, codeValue: String) =
        DatabaseFactory.dbQuery {
            verificationRepository.findActive(emailValue.trim().lowercase(), VerificationType.PASSWORD_RESET)
        }?.let { verification ->
            if (PasswordHasher.verify(codeValue.trim(), verification.codeHash)) {
                verification
            } else {
                DatabaseFactory.dbQuery { verificationRepository.decrementAttempts(verification.id) }
                null
            }
        }
}
