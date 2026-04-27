package com.gmfruits.materialgmfruits

import java.util.*
import javax.mail.*
import javax.mail.internet.*

object OtpEmailSender {

    // ── gmfruitshalvad sends OTP to itself (or to new email during change) ─
    private const val SENDER_EMAIL    = "gmfruitshalvad@gmail.com"
    private const val SENDER_PASSWORD = "ipee iqkj gfuo poow"   // Gmail App Password
    // ──────────────────────────────────────────────────────────────────────

    fun sendOtp(
        toEmail:   String,
        otp:       String,
        subject:   String,
        bodyHtml:  String,
        onResult:  (success: Boolean) -> Unit
    ) {
        Thread {
            try {
                val props = Properties().apply {
                    put("mail.smtp.host",            "smtp.gmail.com")
                    put("mail.smtp.port",            "587")
                    put("mail.smtp.auth",            "true")
                    put("mail.smtp.starttls.enable", "true")
                }
                val session = Session.getInstance(props, object : Authenticator() {
                    override fun getPasswordAuthentication() =
                        PasswordAuthentication(SENDER_EMAIL, SENDER_PASSWORD)
                })
                val msg = MimeMessage(session).apply {
                    setFrom(InternetAddress(SENDER_EMAIL, "GM Agro"))
                    setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail))
                    setSubject(subject)
                    setContent(bodyHtml, "text/html; charset=utf-8")
                }
                Transport.send(msg)
                onResult(true)
            } catch (e: Exception) {
                e.printStackTrace()
                onResult(false)
            }
        }.start()
    }

    fun forgotPasswordBody(otp: String) = """
        <div style="font-family:Arial,sans-serif;max-width:480px;margin:auto;border:1px solid #E3F2FD;border-radius:12px;overflow:hidden;">
          <div style="background:#1565C0;padding:28px 24px 20px;">

            <div style="color:#fff;font-size:22px;font-weight:bold;letter-spacing:1px;">GM Agro</div>
            <div style="color:#BBDEFB;font-size:12px;">Material Management System</div>
          </div>
          <div style="padding:28px 24px;">
            <div style="font-size:16px;font-weight:bold;color:#1A1A2E;margin-bottom:8px;">Password Reset OTP</div>
            <div style="font-size:13px;color:#555;margin-bottom:20px;">Use the OTP below to reset your app password. This OTP is valid for <b>10 minutes</b>.</div>
            <div style="background:#E3F2FD;border-radius:10px;padding:20px;text-align:center;margin-bottom:20px;">
              <div style="font-size:36px;font-weight:bold;letter-spacing:10px;color:#1565C0;">$otp</div>
            </div>
            <div style="font-size:12px;color:#999;">If you did not request this, ignore this email.</div>
          </div>
          <div style="background:#F5F5F5;padding:14px 24px;text-align:center;font-size:11px;color:#9E9E9E;">
            GM Agro Material Management &mdash; Secure Access
          </div>
        </div>
    """.trimIndent()

    fun changeEmailBody(otp: String, isNewEmail: Boolean) = """
        <div style="font-family:Arial,sans-serif;max-width:480px;margin:auto;border:1px solid #E3F2FD;border-radius:12px;overflow:hidden;">
          <div style="background:#1565C0;padding:28px 24px 20px;">
            
            <div style="color:#fff;font-size:22px;font-weight:bold;letter-spacing:1px;">GM Agro</div>
            <div style="color:#BBDEFB;font-size:12px;">Material Management System</div>
          </div>
          <div style="padding:28px 24px;">
            <div style="font-size:16px;font-weight:bold;color:#1A1A2E;margin-bottom:8px;">
              ${if (isNewEmail) "Confirm New Email" else "Verify Current Email"}
            </div>
            <div style="font-size:13px;color:#555;margin-bottom:20px;">
              ${if (isNewEmail) "Enter this OTP to confirm your new email address." else "Enter this OTP to verify your current email before changing."}
              Valid for <b>10 minutes</b>.
            </div>
            <div style="background:#E3F2FD;border-radius:10px;padding:20px;text-align:center;margin-bottom:20px;">
              <div style="font-size:36px;font-weight:bold;letter-spacing:10px;color:#1565C0;">$otp</div>
            </div>
            <div style="font-size:12px;color:#999;">If you did not request this, ignore this email.</div>
          </div>
          <div style="background:#F5F5F5;padding:14px 24px;text-align:center;font-size:11px;color:#9E9E9E;">
            GM Agro Material Management &mdash; Secure Access
          </div>
        </div>
    """.trimIndent()
}