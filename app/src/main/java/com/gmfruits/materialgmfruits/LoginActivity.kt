package com.gmfruits.materialgmfruits

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.CountDownTimer
import android.text.InputType
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.gmfruits.materialgmfruits.R



class LoginActivity : AppCompatActivity() {

    // ── OTP state ──────────────────────────────────────────────────────────
    private var generatedOtp    = ""
    private var otpExpireTime   = 0L
    private var oldEmailOtpDone = false

    // ── UI mode ────────────────────────────────────────────────────────────
    private var mode = MODE_LOGIN

    companion object {
        private const val MODE_LOGIN        = 0
        private const val MODE_FORGOT       = 1
        private const val MODE_SET_PASSWORD = 2
        private const val MODE_CHANGE_EMAIL = 3
    }

    // ── Views ──────────────────────────────────────────────────────────────
    private lateinit var layoutLogin:       LinearLayout
    private lateinit var layoutForgot:      LinearLayout
    private lateinit var layoutSetPassword: LinearLayout
    private lateinit var layoutChangeEmail: LinearLayout

    // Login
    private lateinit var tilLoginPwd:    TextInputLayout
    private lateinit var etLoginPwd:     TextInputEditText
    private lateinit var btnLogin:       MaterialButton
    private lateinit var btnForgot:      TextView
    private lateinit var btnChangeEmail: TextView

    // Forgot
    private lateinit var tvForgotEmail:  TextView
    private lateinit var btnSendOtp:     MaterialButton
    private lateinit var layoutOtpInput: LinearLayout
    private lateinit var etOtp:          TextInputEditText
    private lateinit var btnVerifyOtp:   MaterialButton
    private lateinit var tvOtpTimer:     TextView
    private lateinit var btnResendOtp:   TextView

    // Set Password
    private lateinit var tilNewPwd:     TextInputLayout
    private lateinit var etNewPwd:      TextInputEditText
    private lateinit var tilConfirmPwd: TextInputLayout
    private lateinit var etConfirmPwd:  TextInputEditText
    private lateinit var btnSetPwd:     MaterialButton

    // Change Email
    private lateinit var tvChangeEmailStep:  TextView
    private lateinit var tilChangeEmail:     TextInputLayout
    private lateinit var etChangeEmail:      TextInputEditText
    private lateinit var btnChangeEmailSend: MaterialButton
    private lateinit var layoutChangeOtp:    LinearLayout
    private lateinit var etChangeOtp:        TextInputEditText
    private lateinit var btnChangeVerifyOtp: MaterialButton
    private lateinit var tvChangeTimer:      TextView

    private var otpTimer: CountDownTimer? = null


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        buildUI()

        // ── Launched from MainActivity for settings ──────────────────────────
        val incomingMode = intent.getStringExtra("mode")
        if (incomingMode != null) {
            when (incomingMode) {
                "change_password" -> {
                    showMode(MODE_FORGOT)
                    AppSession.getNotifyEmail { email ->
                        runOnUiThread {
                            tvForgotEmail.text = "OTP will be sent to: $email"
                            layoutOtpInput.visibility = View.GONE
                            etOtp.setText("")
                        }
                    }
                }
                "change_email" -> startChangeEmail()
            }
            return
        }

        // ── FAST local check — zero network, zero delay ──────────────────────
        if (AppSession.isAuthenticatedTodayLocal(this)) {
            // Already authenticated today per local storage — go straight to main.
            // Kick off a silent background check for remote password changes.
            goToMain()
            AppSession.isAuthenticatedToday(this) { stillValid ->
                // If password was changed on another device, next app open will
                // catch it because isAuthenticatedTodayLocal will fail after
                // the pwd_version mismatch clears the local session.
                // Nothing to do here for current session.
            }
            return
        }

        // ── Not authenticated today — need Firebase to decide what to show ────
        // (This path only runs on the FIRST open each day, so the delay is fine)
        AppSession.hasPassword { hasPwd ->
            runOnUiThread {
                showMode(if (!hasPwd) MODE_SET_PASSWORD else MODE_LOGIN)
            }
        }
    }


    // ── Build UI ───────────────────────────────────────────────────────────
    private fun buildUI() {
        val dp = resources.displayMetrics.density

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#F0F4FF"))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20 * dp).toInt(), (40 * dp).toInt(), (20 * dp).toInt(), (40 * dp).toInt())
        }
        scroll.addView(root)
        setContentView(scroll)

        root.addView(buildHeaderCard(dp))

        // ── LOGIN ──────────────────────────────────────────────────────────
        layoutLogin = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tilLoginPwd = buildTil("Password")
        etLoginPwd  = buildEt(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        tilLoginPwd.addView(etLoginPwd)
        tilLoginPwd.endIconMode = TextInputLayout.END_ICON_PASSWORD_TOGGLE
        btnLogin      = buildBtn("Login")
        btnForgot     = buildLink("Forgot Password?")
        btnChangeEmail = buildLink("Change Recovery Email")
        layoutLogin.addView(space(dp, 24f))
        layoutLogin.addView(tilLoginPwd)
        layoutLogin.addView(space(dp, 14f))
        layoutLogin.addView(btnLogin)
        layoutLogin.addView(space(dp, 10f))
        layoutLogin.addView(btnForgot)
        layoutLogin.addView(space(dp, 6f))
        layoutLogin.addView(btnChangeEmail)
        root.addView(layoutLogin)

        // ── FORGOT ─────────────────────────────────────────────────────────
        layoutForgot = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tvForgotEmail = TextView(this).apply {
            textSize = 13f; setTextColor(Color.parseColor("#555555"))
        }
        btnSendOtp   = buildBtn("Send OTP")
        layoutOtpInput = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val tilOtp = buildTil("Enter OTP")
        etOtp = buildEt(InputType.TYPE_CLASS_NUMBER)
        tilOtp.addView(etOtp)
        btnVerifyOtp = buildBtn("Verify OTP")
        tvOtpTimer   = buildTimerTv()
        btnResendOtp = buildLink("Resend OTP")
        layoutOtpInput.addView(space(dp, 12f))
        layoutOtpInput.addView(tilOtp)
        layoutOtpInput.addView(space(dp, 8f))
        layoutOtpInput.addView(tvOtpTimer)
        layoutOtpInput.addView(space(dp, 6f))
        layoutOtpInput.addView(btnVerifyOtp)
        layoutOtpInput.addView(space(dp, 4f))
        layoutOtpInput.addView(btnResendOtp)
        val backForgot = buildLink("← Back to Login")
        layoutForgot.addView(space(dp, 20f))
        layoutForgot.addView(tvForgotEmail)
        layoutForgot.addView(space(dp, 14f))
        layoutForgot.addView(btnSendOtp)
        layoutForgot.addView(layoutOtpInput)
        layoutForgot.addView(space(dp, 8f))
        layoutForgot.addView(backForgot)
        root.addView(layoutForgot)
        backForgot.setOnClickListener { showMode(MODE_LOGIN) }

        // ── SET PASSWORD ───────────────────────────────────────────────────
        layoutSetPassword = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tilNewPwd     = buildTil("New Password")
        etNewPwd      = buildEt(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        tilNewPwd.addView(etNewPwd)
        tilNewPwd.endIconMode = TextInputLayout.END_ICON_PASSWORD_TOGGLE
        tilConfirmPwd = buildTil("Confirm Password")
        etConfirmPwd  = buildEt(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        tilConfirmPwd.addView(etConfirmPwd)
        tilConfirmPwd.endIconMode = TextInputLayout.END_ICON_PASSWORD_TOGGLE
        btnSetPwd = buildBtn("Set Password")
        layoutSetPassword.addView(space(dp, 20f))
        layoutSetPassword.addView(tilNewPwd)
        layoutSetPassword.addView(space(dp, 12f))
        layoutSetPassword.addView(tilConfirmPwd)
        layoutSetPassword.addView(space(dp, 14f))
        layoutSetPassword.addView(btnSetPwd)
        root.addView(layoutSetPassword)

        // ── CHANGE EMAIL ───────────────────────────────────────────────────
        layoutChangeEmail = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tvChangeEmailStep  = TextView(this).apply {
            textSize = 13f; setTextColor(Color.parseColor("#1565C0"))
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        tilChangeEmail     = buildTil("Email Address")
        etChangeEmail      = buildEt(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        tilChangeEmail.addView(etChangeEmail)
        btnChangeEmailSend = buildBtn("Send OTP")
        layoutChangeOtp    = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val tilChangeOtp   = buildTil("Enter OTP")
        etChangeOtp        = buildEt(InputType.TYPE_CLASS_NUMBER)
        tilChangeOtp.addView(etChangeOtp)
        tvChangeTimer      = buildTimerTv()
        btnChangeVerifyOtp = buildBtn("Verify OTP")
        layoutChangeOtp.addView(space(dp, 10f))
        layoutChangeOtp.addView(tilChangeOtp)
        layoutChangeOtp.addView(space(dp, 6f))
        layoutChangeOtp.addView(tvChangeTimer)
        layoutChangeOtp.addView(space(dp, 6f))
        layoutChangeOtp.addView(btnChangeVerifyOtp)
        val backChange = buildLink("← Back to Login")
        layoutChangeEmail.addView(space(dp, 20f))
        layoutChangeEmail.addView(tvChangeEmailStep)
        layoutChangeEmail.addView(space(dp, 12f))
        layoutChangeEmail.addView(tilChangeEmail)
        layoutChangeEmail.addView(space(dp, 10f))
        layoutChangeEmail.addView(btnChangeEmailSend)
        layoutChangeEmail.addView(layoutChangeOtp)
        layoutChangeEmail.addView(space(dp, 8f))
        layoutChangeEmail.addView(backChange)
        root.addView(layoutChangeEmail)
        backChange.setOnClickListener { showMode(MODE_LOGIN) }

        // ── Wire listeners ─────────────────────────────────────────────────
        btnLogin.setOnClickListener           { doLogin() }
        btnForgot.setOnClickListener          { startForgot() }
        btnChangeEmail.setOnClickListener     { startChangeEmail() }
        btnSendOtp.setOnClickListener         { sendForgotOtp() }
        btnVerifyOtp.setOnClickListener       { verifyForgotOtp() }
        btnResendOtp.setOnClickListener       { sendForgotOtp() }
        btnSetPwd.setOnClickListener          { doSetPassword() }
        btnChangeEmailSend.setOnClickListener { sendChangeEmailOtp() }
        btnChangeVerifyOtp.setOnClickListener { verifyChangeEmailOtp() }
    }

    // ── HEADER CARD ────────────────────────────────────────────────────────
    private fun buildHeaderCard(dp: Float): androidx.cardview.widget.CardView {
        val card = androidx.cardview.widget.CardView(this).apply {
            radius = 16 * dp
            cardElevation = 6 * dp
            setCardBackgroundColor(Color.parseColor("#1565C0"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).also { it.bottomMargin = (20 * dp).toInt() }
        }
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
            setPadding((24 * dp).toInt(), (28 * dp).toInt(), (24 * dp).toInt(), (24 * dp).toInt())
        }
        val logoCircle = TextView(this).apply {
            text = "GM"
            textSize = 20f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(Color.parseColor("#1565C0"))
            gravity = android.view.Gravity.CENTER
            val size = (52 * dp).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size).also {
                it.gravity = android.view.Gravity.CENTER
                it.bottomMargin = (10 * dp).toInt()
            }
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(Color.WHITE)
            }
        }
        val tvTitle = TextView(this).apply {
            text = "GM Agro"
            textSize = 22f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = android.view.Gravity.CENTER
        }
        val tvSub = TextView(this).apply {
            text = "Material Management"
            textSize = 12f
            setTextColor(Color.parseColor("#BBDEFB"))
            gravity = android.view.Gravity.CENTER
        }
        inner.addView(logoCircle)
        inner.addView(tvTitle)
        inner.addView(tvSub)
        card.addView(inner)
        return card
    }

    // ── UI HELPERS ─────────────────────────────────────────────────────────

    private fun buildTil(hint: String): TextInputLayout {
        val dp = resources.displayMetrics.density
        return TextInputLayout(
            this, null,
            com.google.android.material.R.style.Widget_MaterialComponents_TextInputLayout_OutlinedBox
        ).apply {
            this.hint = hint
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            // Box stroke — blue when focused, grey when unfocused
            setBoxStrokeColorStateList(
                android.content.res.ColorStateList(
                    arrayOf(
                        intArrayOf(android.R.attr.state_focused),
                        intArrayOf()
                    ),
                    intArrayOf(
                        Color.parseColor("#1565C0"),
                        Color.parseColor("#9E9E9E")
                    )
                )
            )
            // Hint color — blue when focused, grey otherwise
            hintTextColor = android.content.res.ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_focused), intArrayOf()),
                intArrayOf(Color.parseColor("#1565C0"), Color.parseColor("#757575"))
            )
            setBoxCornerRadii(10 * dp, 10 * dp, 10 * dp, 10 * dp)
            // Box background — white so text is always visible
            setBoxBackgroundColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
    }

    private fun buildEt(inputType: Int) = TextInputEditText(this).apply {
        this.inputType = inputType
        textSize = 15f
        // Dark text so it's visible on white box background
        setTextColor(Color.parseColor("#1A1A2E"))
        // Dark cursor and handles
        setHintTextColor(Color.parseColor("#9E9E9E"))
        // Cursor color via tint (API 29+ sets it directly, below uses theme)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            textCursorDrawable = android.graphics.drawable.ColorDrawable(Color.parseColor("#1565C0"))
        }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

    private fun buildBtn(label: String): MaterialButton {
        val dp = resources.displayMetrics.density
        return MaterialButton(this).apply {
            text = label
            textSize = 15f
            setTextColor(Color.WHITE)
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#1565C0"))
            cornerRadius = (12 * dp).toInt()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (52 * dp).toInt()
            )
        }
    }

    private fun buildLink(label: String): TextView {
        val dp = resources.displayMetrics.density
        return TextView(this).apply {
            text = label
            textSize = 13f
            setTextColor(Color.parseColor("#1565C0"))
            gravity = android.view.Gravity.CENTER
            setPadding(0, (6 * dp).toInt(), 0, (6 * dp).toInt())
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
    }

    private fun buildTimerTv() = TextView(this).apply {
        textSize = 12f
        setTextColor(Color.parseColor("#9E9E9E"))
        gravity = android.view.Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

    private fun space(dp: Float, h: Float) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, (h * dp).toInt()
        )
    }

    // ── MODE SWITCHING ─────────────────────────────────────────────────────
    private fun showMode(m: Int) {
        mode = m
        layoutLogin.visibility       = if (m == MODE_LOGIN)        View.VISIBLE else View.GONE
        layoutForgot.visibility      = if (m == MODE_FORGOT)       View.VISIBLE else View.GONE
        layoutSetPassword.visibility = if (m == MODE_SET_PASSWORD) View.VISIBLE else View.GONE
        layoutChangeEmail.visibility = if (m == MODE_CHANGE_EMAIL) View.VISIBLE else View.GONE
    }

    // ── LOGIN ──────────────────────────────────────────────────────────────
    private fun doLogin() {
        val entered = etLoginPwd.text?.toString()?.trim() ?: ""
        if (entered.isBlank()) { tilLoginPwd.error = "Enter password"; return }
        tilLoginPwd.error = null
        btnLogin.isEnabled = false
        btnLogin.text = "Checking..."
        AppSession.getPassword { storedPwd ->
            runOnUiThread {
                btnLogin.isEnabled = true
                btnLogin.text = "Login"
                when {
                    storedPwd.isBlank() -> showMode(MODE_SET_PASSWORD)
                    entered == storedPwd -> {
                        markAuthAndGo()
                    }
                    else -> tilLoginPwd.error = "Incorrect password"
                }
            }
        }
    }

    private fun markAuthAndGo() {
        AppSession.getPwdVersion { version ->
            AppSession.markAuthenticatedToday(this@LoginActivity, version)
            runOnUiThread { goToMain() }
        }
    }

    // ── SET / RESET PASSWORD ───────────────────────────────────────────────
    private fun doSetPassword() {
        val pwd  = etNewPwd.text?.toString()?.trim() ?: ""
        val conf = etConfirmPwd.text?.toString()?.trim() ?: ""
        if (pwd.length < 4)  { tilNewPwd.error = "Min 4 characters"; return }
        if (pwd != conf)     { tilConfirmPwd.error = "Passwords do not match"; return }
        tilNewPwd.error     = null
        tilConfirmPwd.error = null
        btnSetPwd.isEnabled = false
        btnSetPwd.text = "Saving..."
        AppSession.setPassword(pwd) { success ->
            runOnUiThread {
                btnSetPwd.isEnabled = true
                btnSetPwd.text = "Set Password"
                if (success) {
                    toast("Password set successfully")
                    markAuthAndGo()
                } else {
                    toast("Failed to save. Check internet.")
                }
            }
        }
    }

    // ── FORGOT PASSWORD ────────────────────────────────────────────────────
    private fun startForgot() {
        // FIX: use lambda, not `this`
        AppSession.getNotifyEmail { email ->
            runOnUiThread {
                tvForgotEmail.text = "OTP will be sent to: $email"
                layoutOtpInput.visibility = View.GONE
                etOtp.setText("")
                showMode(MODE_FORGOT)
            }
        }
    }

    private fun sendForgotOtp() {
        btnSendOtp.isEnabled = false
        btnSendOtp.text = "Sending..."
        // FIX: use lambda callback correctly
        AppSession.getNotifyEmail { email ->
            generatedOtp  = (100000..999999).random().toString()
            otpExpireTime = System.currentTimeMillis() + 10 * 60 * 1000
            OtpEmailSender.sendOtp(
                toEmail  = email,
                otp      = generatedOtp,
                subject  = "GM Agro - Password Reset OTP",
                bodyHtml = OtpEmailSender.forgotPasswordBody(generatedOtp)
            ) { success ->
                runOnUiThread {
                    btnSendOtp.isEnabled = true
                    btnSendOtp.text = "Send OTP"
                    if (success) {
                        layoutOtpInput.visibility = View.VISIBLE
                        startOtpTimer(tvOtpTimer)
                        toast("OTP sent to $email")
                    } else {
                        toast("Failed to send OTP. Check internet.")
                    }
                }
            }
        }
    }

    private fun verifyForgotOtp() {
        val entered = etOtp.text?.toString()?.trim() ?: ""
        if (System.currentTimeMillis() > otpExpireTime) { toast("OTP expired. Resend."); return }
        if (entered == generatedOtp) {
            otpTimer?.cancel()
            etNewPwd.setText("")
            etConfirmPwd.setText("")
            showMode(MODE_SET_PASSWORD)
        } else {
            toast("Incorrect OTP")
        }
    }

    // ── CHANGE EMAIL ───────────────────────────────────────────────────────
    private fun startChangeEmail() {
        oldEmailOtpDone = false
        layoutChangeOtp.visibility = View.GONE
        tvChangeEmailStep.text = "Step 1: Verify your current email"
        // FIX: use lambda callback correctly
        AppSession.getNotifyEmail { email ->
            runOnUiThread {
                etChangeEmail.setText(email)
                etChangeEmail.isEnabled = false   // readonly — shows current email in step 1
                showMode(MODE_CHANGE_EMAIL)
            }
        }
    }

    private fun sendChangeEmailOtp() {
        btnChangeEmailSend.isEnabled = false
        btnChangeEmailSend.text = "Sending..."

        if (!oldEmailOtpDone) {
            // Step 1 — OTP to current stored email
            AppSession.getNotifyEmail { email ->
                if (email.isBlank() || !email.contains("@")) {
                    runOnUiThread {
                        btnChangeEmailSend.isEnabled = true
                        btnChangeEmailSend.text = "Send OTP"
                        toast("No valid recovery email found")
                    }
                    return@getNotifyEmail
                }
                generatedOtp  = (100000..999999).random().toString()
                otpExpireTime = System.currentTimeMillis() + 10 * 60 * 1000
                OtpEmailSender.sendOtp(
                    toEmail  = email,
                    otp      = generatedOtp,
                    subject  = "GM Agro - Email Verification OTP",
                    bodyHtml = OtpEmailSender.changeEmailBody(generatedOtp, false)
                ) { success ->
                    runOnUiThread {
                        btnChangeEmailSend.isEnabled = true
                        btnChangeEmailSend.text = "Send OTP"
                        if (success) {
                            layoutChangeOtp.visibility = View.VISIBLE
                            etChangeOtp.setText("")
                            startOtpTimer(tvChangeTimer)
                            toast("OTP sent to $email")
                        } else {
                            toast("Failed to send. Check internet.")
                        }
                    }
                }
            }
        } else {
            // Step 2 — OTP to new email the user typed
            val newEmail = etChangeEmail.text?.toString()?.trim() ?: ""
            if (newEmail.isBlank() || !newEmail.contains("@")) {
                btnChangeEmailSend.isEnabled = true
                btnChangeEmailSend.text = "Send OTP"
                toast("Enter a valid new email")
                return
            }
            generatedOtp  = (100000..999999).random().toString()
            otpExpireTime = System.currentTimeMillis() + 10 * 60 * 1000
            OtpEmailSender.sendOtp(
                toEmail  = newEmail,
                otp      = generatedOtp,
                subject  = "GM Agro - Email Verification OTP",
                bodyHtml = OtpEmailSender.changeEmailBody(generatedOtp, true)
            ) { success ->
                runOnUiThread {
                    btnChangeEmailSend.isEnabled = true
                    btnChangeEmailSend.text = "Send OTP"
                    if (success) {
                        layoutChangeOtp.visibility = View.VISIBLE
                        etChangeOtp.setText("")
                        startOtpTimer(tvChangeTimer)
                        toast("OTP sent to $newEmail")
                    } else {
                        toast("Failed to send. Check internet.")
                    }
                }
            }
        }
    }
    private fun verifyChangeEmailOtp() {
        val entered = etChangeOtp.text?.toString()?.trim() ?: ""
        if (System.currentTimeMillis() > otpExpireTime) { toast("OTP expired. Resend."); return }
        if (entered != generatedOtp) { toast("Incorrect OTP"); return }
        otpTimer?.cancel()

        if (!oldEmailOtpDone) {
            // Step 1 done — now ask for new email
            oldEmailOtpDone = true
            runOnUiThread {
                etChangeEmail.setText("")
                etChangeEmail.isEnabled = true   // now editable for new email
                tvChangeEmailStep.text = "Step 2: Enter & verify your new email"
                layoutChangeOtp.visibility = View.GONE
                etChangeOtp.setText("")
                toast("Current email verified. Enter your new email.")
            }
        } else {
            // Step 2 done — save new email to Firebase
            val newEmail = etChangeEmail.text?.toString()?.trim() ?: ""
            if (newEmail.isBlank() || !newEmail.contains("@")) {
                toast("Enter a valid new email"); return
            }
            btnChangeVerifyOtp.isEnabled = false
            btnChangeVerifyOtp.text = "Saving..."
            AppSession.setNotifyEmail(newEmail) { success ->
                runOnUiThread {
                    btnChangeVerifyOtp.isEnabled = true
                    btnChangeVerifyOtp.text = "Verify OTP"
                    if (success) {
                        toast("Email updated to $newEmail")
                        showMode(MODE_LOGIN)
                    } else {
                        toast("Failed to save email. Check internet.")
                    }
                }
            }
        }
    }

    // ── OTP COUNTDOWN TIMER ────────────────────────────────────────────────
    private fun startOtpTimer(tv: TextView) {
        otpTimer?.cancel()
        otpTimer = object : CountDownTimer(10 * 60 * 1000, 1000) {
            override fun onTick(ms: Long) {
                val m = ms / 60000; val s = (ms % 60000) / 1000
                tv.text = "OTP expires in %02d:%02d".format(m, s)
            }
            override fun onFinish() { tv.text = "OTP expired. Please resend." }
        }.start()
    }

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun goToMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        otpTimer?.cancel()
    }
}