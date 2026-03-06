package com.focusapp.onesec.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.focusapp.onesec.FocusApplication
import com.focusapp.onesec.data.FocusRepository
import com.focusapp.onesec.ui.AppLockedActivity
import com.focusapp.onesec.ui.BreathingActivity
import com.focusapp.onesec.ui.SessionPickerActivity
import com.focusapp.onesec.util.SessionManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class AppMonitorService : AccessibilityService() {

    private lateinit var repository: FocusRepository
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private var lastInterceptedPackage: String? = null
    private var lastInterceptTime: Long = 0L
    private val INTERCEPT_COOLDOWN_MS = 3000L

    override fun onServiceConnected() {
        super.onServiceConnected()
        val app = application as FocusApplication
        repository = FocusRepository(app.database)
        SessionManager.init(app)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val packageName = event.packageName?.toString() ?: return
        if (packageName == "com.focusapp.onesec") return

        val now = System.currentTimeMillis()
        if (packageName == lastInterceptedPackage && now - lastInterceptTime < INTERCEPT_COOLDOWN_MS) return

        serviceScope.launch {
            val blockedApp = repository.getBlockedApp(packageName) ?: return@launch
            if (!blockedApp.isEnabled) return@launch

            // Check schedule rules
            val allRules = repository.getAllRules().first()
            val appRules = allRules.filter { it.packageName == packageName }
            if (appRules.isNotEmpty() && !repository.isWithinSchedule(appRules, packageName)) return@launch

            lastInterceptedPackage = packageName
            lastInterceptTime = now

            when {
                // 1️⃣ App is locked — show lock screen
                SessionManager.isLocked(packageName) -> {
                    startActivity(Intent(this@AppMonitorService, AppLockedActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(AppLockedActivity.EXTRA_PACKAGE_NAME, packageName)
                        putExtra(AppLockedActivity.EXTRA_APP_NAME, blockedApp.appName)
                        putExtra(AppLockedActivity.EXTRA_LOCK_MINUTES, blockedApp.lockCooldownMinutes)
                    })
                }

                // 2️⃣ Active session running — let the user in silently
                SessionManager.isSessionActive(packageName) -> { /* pass through */ }

                // 3️⃣ No session — show breathing screen first, then session picker
                else -> {
                    startActivity(Intent(this@AppMonitorService, BreathingActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(BreathingActivity.EXTRA_PACKAGE_NAME, blockedApp.packageName)
                        putExtra(BreathingActivity.EXTRA_APP_NAME, blockedApp.appName)
                        putExtra(BreathingActivity.EXTRA_DELAY_SECONDS, blockedApp.delaySeconds)
                        putExtra(BreathingActivity.EXTRA_CUSTOM_MESSAGE, blockedApp.customMessage)
                        putExtra(BreathingActivity.EXTRA_LOCK_COOLDOWN_MINUTES, blockedApp.lockCooldownMinutes)
                        putExtra(BreathingActivity.EXTRA_USE_SESSION_TIMER, blockedApp.useSessionTimer)
                    })
                }
            }
        }
    }

    override fun onInterrupt() {
        serviceScope.cancel()
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
