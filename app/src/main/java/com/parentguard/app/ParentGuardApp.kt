package com.parentguard.app

import android.app.Application
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.util.Notifications

class ParentGuardApp : Application() {

    lateinit var prefs: AppPrefs
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = AppPrefs(this)
        Notifications.createChannels(this)
    }
}
