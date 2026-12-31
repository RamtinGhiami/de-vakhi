package com.devakhi.app

import android.app.Application
import com.devakhi.app.core.Store
import com.devakhi.app.engine.Notifications

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Notifications.createChannels(this)
    }
}
