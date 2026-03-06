package com.focusapp.onesec.ui

import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.focusapp.onesec.FocusApplication
import com.focusapp.onesec.data.FocusRepository
import com.focusapp.onesec.data.InterceptEvent
import com.focusapp.onesec.databinding.ActivityBreathingBinding
import kotlinx.coroutines.launch

class BreathingActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_DELAY_SECONDS = "extra_delay_seconds"
        const val EXTRA_CUSTOM_MESSAGE = "extra_custom_message"
        const val EXTRA_USE_SESSION_TIMER = "extra_use_session_timer"
        const val EXTRA_LOCK_COOLDOWN_MINUTES = "extra_lock_cooldown_minutes"
    }

    private lateinit var binding: ActivityBreathingBinding
    private lateinit var repository: FocusRepository
    private var countdown: CountDownTimer? = null
    private var breathingAnimator: ValueAnimator? = null

    private lateinit var packageName_: String
    private lateinit var appName_: String
    private var delaySeconds: Int = 5
    private var customMessage: String = ""
    private var useSessionTimer: Boolean = false
    private var lockCooldownMinutes: Int = 5

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBreathingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repository = FocusRepository((application as FocusApplication).database)

        packageName_ = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: run { finish(); return }
        appName_ = intent.getStringExtra(EXTRA_APP_NAME) ?: packageName_
        delaySeconds = intent.getIntExtra(EXTRA_DELAY_SECONDS, 5)
        customMessage = intent.getStringExtra(EXTRA_CUSTOM_MESSAGE) ?: ""
        useSessionTimer = intent.getBooleanExtra(EXTRA_USE_SESSION_TIMER, false)
        lockCooldownMinutes = intent.getIntExtra(EXTRA_LOCK_COOLDOWN_MINUTES, 5)

        setupUI()
        startBreathingAnimation()
        startCountdown()
    }

    private fun setupUI() {
        binding.tvAppName.text = "You're opening $appName_"
        // Show custom message if set, otherwise hide the view
        if (customMessage.isNotBlank()) {
            binding.tvCustomMessage.visibility = android.view.View.VISIBLE
            binding.tvCustomMessage.text = customMessage
        } else {
            binding.tvCustomMessage.visibility = android.view.View.GONE
        }
        binding.tvQuestion.text = "Do you really want to open it?"
        binding.btnProceed.isEnabled = false
        binding.btnProceed.alpha = 0.4f

        binding.btnGoBack.setOnClickListener {
            logAndFinish(didProceed = false)
        }

        binding.btnProceed.setOnClickListener {
            logAndFinish(didProceed = true)
        }
    }

    private fun startBreathingAnimation() {
        // Pulse the breathing circle: expand 4s, contract 4s
        breathingAnimator = ValueAnimator.ofFloat(0.7f, 1.0f).apply {
            duration = 4000
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { animator ->
                val scale = animator.animatedValue as Float
                binding.breathingCircle.scaleX = scale
                binding.breathingCircle.scaleY = scale
                // Update instruction text
                binding.tvBreathInstruction.text = if (scale < 0.85f) "Breathe out..." else "Breathe in..."
            }
            start()
        }
    }

    private fun startCountdown() {
        val totalMs = delaySeconds * 1000L
        countdown = object : CountDownTimer(totalMs, 100) {
            override fun onTick(millisUntilFinished: Long) {
                val secondsLeft = (millisUntilFinished / 1000) + 1
                binding.tvCountdown.text = secondsLeft.toString()
                // Update progress bar
                val progress = ((totalMs - millisUntilFinished) * 100 / totalMs).toInt()
                binding.progressBar.progress = progress
            }

            override fun onFinish() {
                binding.tvCountdown.text = "0"
                binding.progressBar.progress = 100
                // Unlock the proceed button
                binding.btnProceed.isEnabled = true
                binding.btnProceed.alpha = 1.0f
                binding.tvQuestion.text = "Still want to open $appName_?"
            }
        }.start()
    }

    private fun logAndFinish(didProceed: Boolean) {
        lifecycleScope.launch {
            repository.logEvent(
                InterceptEvent(
                    packageName = packageName_,
                    appName = appName_,
                    didProceed = didProceed,
                    delayShown = delaySeconds
                )
            )
        }

        if (didProceed) {
            if (useSessionTimer) {
                // Show the "কতক্ষণ?" picker instead of launching directly
                startActivity(Intent(this, SessionPickerActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    putExtra(SessionPickerActivity.EXTRA_PACKAGE_NAME, packageName_)
                    putExtra(SessionPickerActivity.EXTRA_APP_NAME, appName_)
                    putExtra(SessionPickerActivity.EXTRA_LOCK_MINUTES, lockCooldownMinutes)
                })
            } else {
                // Launch directly without a timer
                packageManager.getLaunchIntentForPackage(packageName_)?.let { startActivity(it) }
            }
        }

        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        countdown?.cancel()
        breathingAnimator?.cancel()
    }

    // Prevent back button from skipping
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        logAndFinish(didProceed = false)
    }
}
