 package com.q4webcamp.features.auth.service

import jakarta.mail.Message
import jakarta.mail.Authenticator
import jakarta.mail.PasswordAuthentication
import jakarta.mail.Session
import jakarta.mail.Transport
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import org.slf4j.LoggerFactory
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Properties

interface EmailSender {
    suspend fun sendVerificationCode(toEmail: String, code: String)
}

class SmtpEmailSender(
    private val host: String = System.getenv("SMTP_HOST")?.takeIf(String::isNotBlank) ?: "127.0.0.1",
    private val port: Int = System.getenv("SMTP_PORT")?.toIntOrNull() ?: 1025,
    private val fromEmail: String = System.getenv("SMTP_FROM")?.takeIf(String::isNotBlank) ?: "noreply@zoocrm.local",
    private val username: String? = System.getenv("SMTP_USERNAME")?.takeIf(String::isNotBlank),
    private val password: String? = System.getenv("SMTP_PASSWORD")?.takeIf(String::isNotBlank),
    private val startTls: Boolean = System.getenv("SMTP_STARTTLS")?.toBooleanStrictOrNull() ?: false,
    private val startTlsRequired: Boolean = System.getenv("SMTP_STARTTLS_REQUIRED")?.toBooleanStrictOrNull() ?: false,
    private val ssl: Boolean = System.getenv("SMTP_SSL")?.toBooleanStrictOrNull() ?: false
) : EmailSender {

    init {
        require(port in 1..65535) { "SMTP_PORT must be between 1 and 65535" }
        require((username == null) == (password == null)) { "SMTP_USERNAME and SMTP_PASSWORD must be configured together" }
        require(!(ssl && startTls)) { "SMTP_SSL and SMTP_STARTTLS cannot both be enabled" }
        require(!startTlsRequired || startTls) { "SMTP_STARTTLS_REQUIRED requires SMTP_STARTTLS=true" }
        require(username == null || ssl || startTls) { "Authenticated SMTP requires SSL or STARTTLS" }
    }

    override suspend fun sendVerificationCode(toEmail: String, code: String) {
        withContext(Dispatchers.IO) {
            val props = Properties().apply {
                put("mail.smtp.host", host)
                put("mail.smtp.port", port.toString())
                put("mail.smtp.auth", (username != null).toString())
                put("mail.smtp.starttls.enable", startTls.toString())
                put("mail.smtp.starttls.required", startTlsRequired.toString())
                put("mail.smtp.ssl.enable", ssl.toString())
                put("mail.smtp.ssl.checkserveridentity", "true")
                put("mail.smtp.connectiontimeout", "10000")
                put("mail.smtp.timeout", "10000")
                put("mail.smtp.writetimeout", "10000")
            }

            val session = if (username != null && password != null) {
                Session.getInstance(props, object : Authenticator() {
                    override fun getPasswordAuthentication() = PasswordAuthentication(username, password)
                })
            } else {
                Session.getInstance(props)
            }
            val message = MimeMessage(session).apply {
                setFrom(InternetAddress(fromEmail))
                setRecipient(Message.RecipientType.TO, InternetAddress(toEmail))
                subject = "Код подтверждения ZooCRM"
                setText("Ваш код подтверждения: $code\nКод действителен 10 минут.")
            }

            Transport.send(message)
        }
    }
}

class GoogleAppsScriptEmailSender(
    endpointUrl: String = System.getenv("GOOGLE_APPS_SCRIPT_URL")?.takeIf(String::isNotBlank)
        ?: error("GOOGLE_APPS_SCRIPT_URL is required when MAIL_TRANSPORT=GOOGLE_APPS_SCRIPT"),
    private val token: String = System.getenv("GOOGLE_APPS_SCRIPT_TOKEN")?.takeIf(String::isNotBlank)
        ?: error("GOOGLE_APPS_SCRIPT_TOKEN is required when MAIL_TRANSPORT=GOOGLE_APPS_SCRIPT")
) : EmailSender {

    private val logger = LoggerFactory.getLogger(GoogleAppsScriptEmailSender::class.java)
    private val endpoint = URI.create(endpointUrl)
    private val client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build()

    init {
        require(endpoint.scheme == "https" && endpoint.host == "script.google.com") {
            "GOOGLE_APPS_SCRIPT_URL must be an HTTPS Google Apps Script deployment URL"
        }
        require(endpoint.path.startsWith("/macros/s/") && endpoint.path.endsWith("/exec")) {
            "GOOGLE_APPS_SCRIPT_URL must be a deployed Apps Script /exec URL"
        }
        require(token.length >= 32) { "GOOGLE_APPS_SCRIPT_TOKEN must be at least 32 characters" }
    }

    override suspend fun sendVerificationCode(toEmail: String, code: String) {
        withContext(Dispatchers.IO) {
            val payload = buildJsonObject {
                put("token", token)
                put("to", toEmail)
                put("code", code)
            }.toString()
            val request = HttpRequest.newBuilder(endpoint)
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build()
            val response = client.send(request, HttpResponse.BodyHandlers.ofString())
            require(response.statusCode() in 200..299) {
                "Google Apps Script email relay returned HTTP ${response.statusCode()}"
            }
            val responseJson = runCatching {
                Json.parseToJsonElement(response.body()).jsonObject
            }.getOrNull()
            val accepted = responseJson?.get("ok")?.toString() == "true"
            if (!accepted) {
                val relayError = responseJson?.get("error")?.jsonPrimitive?.contentOrNull
                    ?.takeIf {
                        it in setOf(
                            "unauthorized",
                            "invalid_request",
                            "send_failed",
                            "authorization_required",
                            "mail_quota_exceeded"
                        )
                    }
                    ?: "invalid_response"
                logger.warn(
                    "Google Apps Script email relay rejected verification email (httpStatus={}, relayError={})",
                    response.statusCode(),
                    relayError
                )
                throw IllegalStateException("Google Apps Script email relay rejected the message")
            }
        }
    }
}

fun configuredEmailSender(): EmailSender = when (
    System.getenv("MAIL_TRANSPORT")?.trim()?.uppercase() ?: "SMTP"
) {
    "SMTP" -> SmtpEmailSender()
    "GOOGLE_APPS_SCRIPT" -> GoogleAppsScriptEmailSender()
    else -> error("MAIL_TRANSPORT must be SMTP or GOOGLE_APPS_SCRIPT")
}
