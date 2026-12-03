package com.memome.app

import android.app.Application
import com.memome.app.alarm.Notifications
import com.memome.app.backup.BackupWorker
import com.memome.app.sync.SyncWorker

class MemoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        SyncWorker.schedule(this)
        BackupWorker.schedule(this)
    }
}
