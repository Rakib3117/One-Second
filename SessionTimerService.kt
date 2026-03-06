package com.focusapp.onesec.service

import android.app.*
import android.content.Intent
import android.os.CountDownTimer
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.focusapp.onesec.R
import com.focusapp.onesec.ui.AppLockedActivity
import com.focusapp.onesec.util.SessionManager

class SessionTimerService : Service() {

    companion object {
        const val ACTION_START = "action_start_timer"
        const val ACTION_STOP  = "action_stop_timer"
        const val EXTRA_PACKAGE_NAME = "extra_pkg"
        const val EXTRA_APP_NAME     = "extra_app_name"
        const val EXTRA_DURATION_MS  = "extra_duration_ms"
        const val EXTRA_LOCK_MINUTES = "extra_lock_minutes"
        private const val NOTIF_CHANNEL = "session_timer"
        private const val NOTIF_ID = 42
    }

    private var countdown: CountDownTimer? = null
    private var currentPkg: String = ""
    private var currentAppName: String = ""
    private var lockMinutes: Int = 5

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                currentPkg     = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: return START_NOT_STICKY
                currentAppName = intent.getStringExtra(EXTRA_APP_NAME) ?: currentPkg
                val durationMs = intent.getLongExtra(EXTRA_DURATION_MS, 0L)
                lockMinutes    = intent.getIntExtra(EXTRA_LOCK_MINUTES, 5)

                startForeground(NOTIF_ID, buildNotification(currentAppName, durationMs / 60_000L))
                startCountdown(durationMs)
            }
            ACTION_STOP -> {
                countdown?.cancel()
                SessionManager.clearSession(currentPkg)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startCountdown(durationMs: Long) {
        countdown?.cancel()
        countdown = object : CountDownTimer(durationMs, 10_000L) {  // tick every 10s
            override fun onTick(millisUntilFinished: Long) {
                val minsLeft = millisUntilFinished / 60_000L + 1
                startForeground(NOTIF_ID, buildNotification(currentAppName, minsLeft))
            }

            override fun onFinish() {
                // Lock the app
                SessionManager.lockApp(currentPkg, lockMinutes)

                // Show lock screen
                val lockIntent = Intent(this@SessionTimerService, AppLockedActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(AppLockedActivity.EXTRA_PACKAGE_NAME, currentPkg)
                    putExtra(AppLockedActivity.EXTRA_APP_NAME, currentAppName)
                    putExtra(AppLockedActivity.EXTRA_LOCK_MINUTES, lockMinutes)
                }
                startActivity(lockIntent)

                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }.start()
    }

    private fun buildNotification(appName: String, minsLeft: Long): Notification {
        val stopIntent = Intent(this, SessionTimerService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(this, 0, stopIntent, PendingIntent.FLAG_IMMUTABLE)

        return NotificationCompat.Builder(this, NOTIF_CHANNEL)
            .setSmallIcon(R.drawable.ic_schedule)
            .setContentTitle("$appName — $minsLeft min left")
            .setContentText("Tap to cancel your session early")
            .addAction(R.drawable.ic_schedule, "End Session", stopPending)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            NOTIF_CHANNEL,
            "Session Timer",
            NotificationManager.IMPORTANCE_LOW
        ).apply { description = "Shows remaining time for your app session" }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}
