package com.focusapp.onesec.ui

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.focusapp.onesec.R
import com.focusapp.onesec.databinding.ActivitySessionPickerBinding
import com.focusapp.onesec.service.SessionTimerService
import com.focusapp.onesec.util.SessionManager

class SessionPickerActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_pkg"
        const val EXTRA_APP_NAME     = "extra_app_name"
        const val EXTRA_LOCK_MINUTES = "extra_lock_minutes"
    }

    private lateinit var binding: ActivitySessionPickerBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySessionPickerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: run { finish(); return }
        val appName     = intent.getStringExtra(EXTRA_APP_NAME) ?: packageName
        val lockMinutes = intent.getIntExtra(EXTRA_LOCK_MINUTES, 5)

        binding.tvAppName.text = appName
        binding.tvPrompt.text  = "কতক্ষণ ব্যবহার করতে চাও?"

        // Quick option buttons
        setupOption(binding.option5,  packageName, appName, lockMinutes, durationMin = 5,  label = "5 মিনিট")
        setupOption(binding.option10, packageName, appName, lockMinutes, durationMin = 10, label = "10 মিনিট")
        setupOption(binding.option20, packageName, appName, lockMinutes, durationMin = 20, label = "20 মিনিট")
        setupOption(binding.option30, packageName, appName, lockMinutes, durationMin = 30, label = "30 মিনিট")

        // "Just let me in" — no timer
        binding.btnSkip.setOnClickListener {
            launchApp(packageName)
            finish()
        }

        // Tap outside to dismiss = skip
        binding.backdrop.setOnClickListener {
            launchApp(packageName)
            finish()
        }
    }

    private fun setupOption(
        view: com.google.android.material.card.MaterialCardView,
        packageName: String,
        appName: String,
        lockMinutes: Int,
        durationMin: Int,
        label: String
    ) {
        view.findViewById<TextView>(R.id.tvOptionLabel).text = label
        view.setOnClickListener {
            startSession(packageName, appName, durationMin, lockMinutes)
        }
    }

    private fun startSession(packageName: String, appName: String, durationMin: Int, lockMinutes: Int) {
        // Register session in SessionManager
        SessionManager.startSession(packageName, durationMin)

        // Start background countdown service
        val serviceIntent = Intent(this, SessionTimerService::class.java).apply {
            action = SessionTimerService.ACTION_START
            putExtra(SessionTimerService.EXTRA_PACKAGE_NAME, packageName)
            putExtra(SessionTimerService.EXTRA_APP_NAME, appName)
            putExtra(SessionTimerService.EXTRA_DURATION_MS, durationMin * 60_000L)
            putExtra(SessionTimerService.EXTRA_LOCK_MINUTES, lockMinutes)
        }
        startForegroundService(serviceIntent)

        // Launch the actual app
        launchApp(packageName)
        finish()
    }

    private fun launchApp(packageName: String) {
        packageManager.getLaunchIntentForPackage(packageName)?.let {
            it.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(it)
        }
    }
}
