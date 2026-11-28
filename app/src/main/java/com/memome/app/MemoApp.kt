package com.memome.app

import android.app.Application
import com.memome.app.alarm.Notifications

class MemoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
    }
}
