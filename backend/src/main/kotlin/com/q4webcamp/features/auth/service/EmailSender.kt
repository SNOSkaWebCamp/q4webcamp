 package com.q4webcamp.features.auth.service

import jakarta.mail.Message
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
    private val host: String = "127.0.0.1",
    private val port: Int = 1025,
    private val fromEmail: String = "noreply@zoocrm.local"
) : EmailSender {

    override suspend fun sendVerificationCode(toEmail: String, code: String) {
        withContext(Dispatchers.IO) {
            val props = Properties().apply {
                put("mail.smtp.host", host)
                put("mail.smtp.port", port.toString())
                put("mail.smtp.auth", "false")
            }

            val session = Session.getInstance(props)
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
