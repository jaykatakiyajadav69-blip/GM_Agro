package com.gmfruits.materialgmfruits

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

object AppSession {

    const val DEFAULT_OWNER_EMAIL = "gmfruitshalvad@gmail.com"

    private const val PREF_NAME        = "gmagro_session"
    private const val KEY_AUTH_DATE    = "auth_date"
    private const val KEY_PWD_VERSION  = "pwd_version"  // tracks which password version this device used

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
        // Also update pwd_version (timestamp) so other devices re-auth on next open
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

    // Returns true only if: authenticated today AND password hasn't changed since
    fun isAuthenticatedToday(context: Context, callback: (Boolean) -> Unit) {
        val p = prefs(context)
        if (p.getString(KEY_AUTH_DATE, "") != todayString()) {
            callback(false); return
        }
        // Date matches — also verify password version hasn't changed in Firebase
        val localVersion = p.getLong(KEY_PWD_VERSION, 0L)
        configDoc.get()
            .addOnSuccessListener { doc ->
                val remoteVersion = doc.getLong("pwd_version") ?: 0L
                // If remote version is newer than what we authenticated with → force re-login
                callback(remoteVersion <= localVersion)
            }
            .addOnFailureListener {
                // No internet — trust local session
                callback(true)
            }
    }

    fun getPwdVersion(callback: (Long) -> Unit) {
        configDoc.get()
            .addOnSuccessListener { doc -> callback(doc.getLong("pwd_version") ?: 0L) }
            .addOnFailureListener { callback(0L) }
    }
}