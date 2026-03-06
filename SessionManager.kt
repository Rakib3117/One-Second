package com.focusapp.onesec.util

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.*

/**
 * Singleton that tracks:
 *  - active session: which app, how many minutes allowed, when it started
 *  - lock state: which app is locked and until when
 */
object SessionManager {

    private const val PREFS_NAME = "session_prefs"
    private const val KEY_LOCKED_PKG = "locked_pkg"
    private const val KEY_LOCKED_UNTIL = "locked_until"
    private const val KEY_SESSION_PKG = "session_pkg"
    private const val KEY_SESSION_END = "session_end"

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    // ── Session (user chose how long to use the app) ──────────────────────────

    fun startSession(packageName: String, durationMinutes: Int) {
        val end = System.currentTimeMillis() + durationMinutes * 60_000L
        prefs.edit()
            .putString(KEY_SESSION_PKG, packageName)
            .putLong(KEY_SESSION_END, end)
            .apply()
    }

    fun getSessionEndTime(packageName: String): Long {
        if (prefs.getString(KEY_SESSION_PKG, "") != packageName) return 0L
        return prefs.getLong(KEY_SESSION_END, 0L)
    }

    fun isSessionActive(packageName: String): Boolean {
        val end = getSessionEndTime(packageName)
        return end > System.currentTimeMillis()
    }

    fun clearSession(packageName: String) {
        if (prefs.getString(KEY_SESSION_PKG, "") == packageName) {
            prefs.edit()
                .remove(KEY_SESSION_PKG)
                .remove(KEY_SESSION_END)
                .apply()
        }
    }

    // ── Lock (cooldown after session expires) ────────────────────────────────

    fun lockApp(packageName: String, lockMinutes: Int) {
        val until = System.currentTimeMillis() + lockMinutes * 60_000L
        prefs.edit()
            .putString(KEY_LOCKED_PKG, packageName)
            .putLong(KEY_LOCKED_UNTIL, until)
            .apply()
        clearSession(packageName)
    }

    fun isLocked(packageName: String): Boolean {
        if (prefs.getString(KEY_LOCKED_PKG, "") != packageName) return false
        val until = prefs.getLong(KEY_LOCKED_UNTIL, 0L)
        return until > System.currentTimeMillis()
    }

    fun getLockedUntil(packageName: String): Long {
        if (prefs.getString(KEY_LOCKED_PKG, "") != packageName) return 0L
        return prefs.getLong(KEY_LOCKED_UNTIL, 0L)
    }

    fun unlockApp(packageName: String) {
        if (prefs.getString(KEY_LOCKED_PKG, "") == packageName) {
            prefs.edit()
                .remove(KEY_LOCKED_PKG)
                .remove(KEY_LOCKED_UNTIL)
                .apply()
        }
    }

    // ── Remaining session time ─────────────────────────────────────────────────

    fun remainingSessionMillis(packageName: String): Long {
        val end = getSessionEndTime(packageName)
        return maxOf(0L, end - System.currentTimeMillis())
    }

    fun remainingLockMillis(packageName: String): Long {
        val until = getLockedUntil(packageName)
        return maxOf(0L, until - System.currentTimeMillis())
    }
}
