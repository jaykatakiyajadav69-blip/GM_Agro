
package com.gmfruits.materialgmfruits

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

object AppSession {

    const val DEFAULT_OWNER_EMAIL = "gmfruitshalvad@gmail.com"

    private const val PREF_NAME       = "gmagro_session"
    private const val KEY_AUTH_DATE   = "auth_date"
    private const val KEY_PWD_VERSION = "pwd_version"

    private val db = FirebaseFirestore.getInstance()
    private val configDoc get() = db.collection("app_config").document("auth")

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    // ── Password ──────────────────────────────────────────────────────────
    fun getPassword(callback: (String) -> Unit) {
        configDoc.get()
            .addOnSuccessListener { doc -> callback(doc.getString("password") ?: "") }
            .addOnFailureListener { callback("") }
    }

    fun setPassword(password: String, onDone: (Boolean) -> Unit) {
        val updates = mapOf(
            "password"    to password,
            "pwd_version" to System.currentTimeMillis()
        )
        configDoc.set(updates, com.google.firebase.firestore.SetOptions.merge())
            .addOnSuccessListener { onDone(true) }
            .addOnFailureListener { onDone(false) }
    }

    fun hasPassword(callback: (Boolean) -> Unit) {
        getPassword { pwd -> callback(pwd.isNotBlank()) }
    }

    // ── Recovery Email ────────────────────────────────────────────────────
    fun getNotifyEmail(callback: (String) -> Unit) {
        configDoc.get()
            .addOnSuccessListener { doc ->
                val saved = doc.getString("recovery_email") ?: ""
                callback(if (saved.isBlank()) DEFAULT_OWNER_EMAIL else saved)
            }
            .addOnFailureListener { callback(DEFAULT_OWNER_EMAIL) }
    }

    fun setNotifyEmail(email: String, onDone: (Boolean) -> Unit) {
        configDoc.set(
            mapOf("recovery_email" to email),
            com.google.firebase.firestore.SetOptions.merge()
        )
            .addOnSuccessListener { onDone(true) }
            .addOnFailureListener { onDone(false) }
    }

    // ── Session ───────────────────────────────────────────────────────────
    private fun todayString(): String =
        SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())

    fun markAuthenticatedToday(context: Context, pwdVersion: Long = 0L) {
        prefs(context).edit()
            .putString(KEY_AUTH_DATE, todayString())
            .putLong(KEY_PWD_VERSION, pwdVersion)
            .apply()
    }

    /**
     * FAST local check — no network call at all.
     * Returns true only if the stored date == today.
     * Does NOT verify pwd_version against Firebase.
     * Use this for the splash/startup fast-path.
     */
    fun isAuthenticatedTodayLocal(context: Context): Boolean {
        return prefs(context).getString(KEY_AUTH_DATE, "") == todayString()
    }

    /**
     * Full check (local date + Firebase pwd_version).
     * Only call this when the local check passes AND you want
     * to detect a remote password change (e.g. background verify).
     */
    fun isAuthenticatedToday(context: Context, callback: (Boolean) -> Unit) {
        val p = prefs(context)
        if (p.getString(KEY_AUTH_DATE, "") != todayString()) {
            callback(false); return
        }
        val localVersion = p.getLong(KEY_PWD_VERSION, 0L)
        configDoc.get()
            .addOnSuccessListener { doc ->
                val remoteVersion = doc.getLong("pwd_version") ?: 0L
                callback(remoteVersion <= localVersion)
            }
            .addOnFailureListener {
                callback(true) // No internet — trust local session
            }
    }

    fun getPwdVersion(callback: (Long) -> Unit) {
        configDoc.get()
            .addOnSuccessListener { doc -> callback(doc.getLong("pwd_version") ?: 0L) }
            .addOnFailureListener { callback(0L) }
    }
}
