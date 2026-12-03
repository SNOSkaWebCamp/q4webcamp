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
