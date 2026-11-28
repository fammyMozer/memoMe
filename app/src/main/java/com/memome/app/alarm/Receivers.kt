package com.memome.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Fires when a reminder is due. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val memoId = intent.getStringExtra(AlarmScheduler.EXTRA_MEMO_ID) ?: return
        val entry = AlarmStore.get(context, memoId) ?: return
        Notifications.showAlarm(context, entry)
    }
}

/** Handles the Done and Snooze buttons on the notification. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val memoId = intent.getStringExtra(AlarmScheduler.EXTRA_MEMO_ID) ?: return
        when (intent.action) {
            Notifications.ACTION_DONE -> AlarmScheduler.done(context, memoId)
            Notifications.ACTION_SNOOZE -> {
                val entry = AlarmStore.get(context, memoId) ?: return
                val at = System.currentTimeMillis() + entry.snoozeMinutes * 60_000L
                AlarmScheduler.snooze(context, memoId, at)
            }
        }
    }
}

/** Sets the alarms again after a restart, an app update or a clock change. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AlarmScheduler.rescheduleAll(context)
    }
}
