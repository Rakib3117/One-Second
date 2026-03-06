package com.focusapp.onesec

import android.app.Application
import com.focusapp.onesec.data.AppDatabase
import com.focusapp.onesec.util.SessionManager

class FocusApplication : Application() {
    val database: AppDatabase by lazy { AppDatabase.getDatabase(this) }

    override fun onCreate() {
        super.onCreate()
        SessionManager.init(this)
    }
}
