package com.memome.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.memome.app.MainActivity
import com.memome.app.model.Memo

object AlarmScheduler {
    const val EXTRA_MEMO_ID = "memo_id"

    fun schedule(ctx: Context, entry: AlarmEntry) {
        AlarmStore.put(ctx, entry)
        setAlarm(ctx, entry)
    }

    fun cancel(ctx: Context, memoId: String) {
        AlarmStore.remove(ctx, memoId)
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(firePendingIntent(ctx, memoId))
        Notifications.cancel(ctx, memoId)
    }

    fun cancelAll(ctx: Context) {
        for (id in AlarmStore.all(ctx).keys) cancel(ctx, id)
    }

    /** After a reboot or app update the system forgets alarms, so set them again. */
    fun rescheduleAll(ctx: Context) {
        val now = System.currentTimeMillis()
        for (entry in AlarmStore.all(ctx).values) {
            if (entry.time > now) setAlarm(ctx, entry)
        }
    }

    fun snooze(ctx: Context, memoId: String, at: Long) {
        val entry = AlarmStore.get(ctx, memoId) ?: return
        Notifications.cancel(ctx, memoId)
        schedule(ctx, entry.copy(time = at))
    }

    /** The user finished the task: stop ringing and clear the reminder from the memo. */
    fun done(ctx: Context, memoId: String) {
        cancel(ctx, memoId)
        try {
            FirebaseFirestore.getInstance().collection("memos").document(memoId)
                .update("reminderAt", FieldValue.delete(), "updatedAt", System.currentTimeMillis())
        } catch (e: Exception) {
            // Not signed in or offline: nothing else to do.
        }
    }

    /** Match the alarms on this phone to the memos in the cloud. */
    fun sync(ctx: Context, memos: List<Memo>) {
        val existing = AlarmStore.all(ctx)
        val now = System.currentTimeMillis()
        val wanted = memos.filter { it.reminderAt != null }.associateBy { it.id }

        for (id in existing.keys) {
            if (!wanted.containsKey(id)) cancel(ctx, id)
        }

        for (memo in wanted.values) {
            val at = memo.reminderAt ?: continue
            val entry = existing[memo.id]
            if (entry != null && entry.sourceAt == at) {
                // Same reminder (maybe snoozed): keep its time, refresh the texts.
                val updated = entry.copy(
                    title = memo.title,
                    body = memo.reminderBody(),
                    snoozeMinutes = memo.snoozeMinutes,
                )
                if (updated != entry) AlarmStore.put(ctx, updated)
                if (updated.time > now) setAlarm(ctx, updated)
            } else {
                if (entry != null) cancel(ctx, memo.id)
                if (at > now) {
                    schedule(
                        ctx,
                        AlarmEntry(
                            memoId = memo.id,
                            time = at,
                            sourceAt = at,
                            title = memo.title,
                            body = memo.reminderBody(),
                            snoozeMinutes = memo.snoozeMinutes,
                        ),
                    )
                }
            }
        }
    }

    private fun setAlarm(ctx: Context, entry: AlarmEntry) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val operation = firePendingIntent(ctx, entry.memoId)
        var canExact = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            canExact = am.canScheduleExactAlarms()
        }
        try {
            if (canExact) {
                val show = PendingIntent.getActivity(
                    ctx,
                    0,
                    Intent(ctx, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                am.setAlarmClock(AlarmManager.AlarmClockInfo(entry.time, show), operation)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, entry.time, operation)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, entry.time, operation)
        }
    }

    private fun firePendingIntent(ctx: Context, memoId: String): PendingIntent {
        val intent = Intent(ctx, AlarmReceiver::class.java)
            .setAction("com.memome.app.FIRE.$memoId")
            .putExtra(EXTRA_MEMO_ID, memoId)
        return PendingIntent.getBroadcast(
            ctx,
            memoId.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
