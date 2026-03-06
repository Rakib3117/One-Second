package com.focusapp.onesec.ui

import android.os.Bundle
import android.os.CountDownTimer
import androidx.appcompat.app.AppCompatActivity
import com.focusapp.onesec.databinding.ActivityAppLockedBinding
import com.focusapp.onesec.util.SessionManager

class AppLockedActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_pkg"
        const val EXTRA_APP_NAME     = "extra_app_name"
        const val EXTRA_LOCK_MINUTES = "extra_lock_minutes"
    }

    private lateinit var binding: ActivityAppLockedBinding
    private var countdown: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAppLockedBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: run { finish(); return }
        val appName     = intent.getStringExtra(EXTRA_APP_NAME) ?: packageName
        val lockMinutes = intent.getIntExtra(EXTRA_LOCK_MINUTES, 5)

        binding.tvAppName.text    = appName
        binding.tvLockTitle.text  = "সময় শেষ! 🔒"
        binding.tvLockSub.text    = "${lockMinutes} মিনিটের জন্য লক হয়ে গেছে"

        startLockCountdown(packageName, lockMinutes)
    }

    private fun startLockCountdown(packageName: String, lockMinutes: Int) {
        val remaining = SessionManager.remainingLockMillis(packageName)
        if (remaining <= 0L) { finish(); return }

        countdown = object : CountDownTimer(remaining, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                val totalSecs = millisUntilFinished / 1000
                val mins = totalSecs / 60
                val secs = totalSecs % 60
                binding.tvCountdown.text = "%02d:%02d".format(mins, secs)

                // Update progress ring (0→100 as lock expires)
                val elapsed = (lockMinutes * 60_000L - millisUntilFinished).toFloat()
                val progress = (elapsed / (lockMinutes * 60_000L) * 100).toInt()
                binding.progressRing.progress = progress
            }

            override fun onFinish() {
                SessionManager.unlockApp(packageName)
                binding.tvCountdown.text = "00:00"
                binding.tvLockTitle.text  = "Lock শেষ! ✅"
                binding.tvLockSub.text    = "এখন আবার ব্যবহার করতে পারবে"
                binding.btnDismiss.isEnabled = true
                binding.btnDismiss.alpha = 1f
                binding.btnDismiss.text  = "ঠিক আছে"
            }
        }.start()

        // Dismiss disabled until lock expires
        binding.btnDismiss.isEnabled = false
        binding.btnDismiss.alpha = 0.4f
        binding.btnDismiss.setOnClickListener { finish() }
    }

    override fun onDestroy() {
        super.onDestroy()
        countdown?.cancel()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Block back during lock
    }
}
