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
    const val EXTRA_KEY = "alarm_key"
    const val EXTRA_MEMO_ID = "memo_id"
    const val TEST_ID = "memome-test"

    fun activeKey(memoId: String): String = "$memoId#active"

    fun schedule(ctx: Context, entry: AlarmEntry) {
        AlarmStore.put(ctx, entry)
        setAlarm(ctx, entry)
    }

    private fun cancelSlot(ctx: Context, key: String) {
        AlarmStore.remove(ctx, key)
        ctx.getSystemService(AlarmManager::class.java).cancel(firePendingIntent(ctx, key))
        Notifications.cancel(ctx, key)
    }

    /** Removes everything this phone has for the memo (scheduled and ringing). */
    fun cancel(ctx: Context, memoId: String) {
        cancelSlot(ctx, memoId)
        cancelSlot(ctx, activeKey(memoId))
    }

    fun cancelAll(ctx: Context) {
        for (key in AlarmStore.all(ctx).keys) cancelSlot(ctx, key)
    }

    /** After a reboot or app update the system forgets alarms, so set them again. */
    fun rescheduleAll(ctx: Context) {
        val now = System.currentTimeMillis()
        for (entry in AlarmStore.all(ctx).values) {
            if (entry.time > now) setAlarm(ctx, entry)
        }
    }

    /** Called when an alarm goes off. */
    fun onFire(ctx: Context, key: String) {
        val entry = AlarmStore.get(ctx, key) ?: return
        val now = System.currentTimeMillis()
        if (key == entry.memoId) {
            // The scheduled slot rang: move it to the active slot and ring.
            val active = entry.copy(key = activeKey(entry.memoId), time = now)
            AlarmStore.put(ctx, active)
            Notifications.showAlarm(ctx, active)

            val next = entry.repeat?.nextAfter(maxOf(entry.sourceAt, now))
            if (next != null) {
                schedule(ctx, entry.copy(time = next, sourceAt = next))
                setReminderInCloud(entry.memoId, next)
            } else {
                AlarmStore.remove(ctx, key)
            }
        } else {
            // A snoozed reminder rang again.
            Notifications.showAlarm(ctx, entry)
        }
    }

    /** Rings a sample reminder a few seconds from now, to check sound and permissions. */
    fun scheduleTest(ctx: Context, title: String, body: String, snoozeMinutes: Int) {
        schedule(
            ctx,
            AlarmEntry(
                key = TEST_ID,
                memoId = TEST_ID,
                time = System.currentTimeMillis() + 10_000L,
                sourceAt = 0L,
                title = title,
                body = body,
                snoozeMinutes = snoozeMinutes,
            ),
        )
    }

    fun snooze(ctx: Context, memoId: String, at: Long) {
        val active = AlarmStore.get(ctx, activeKey(memoId)) ?: return
        Notifications.cancel(ctx, active.key)
        schedule(ctx, active.copy(time = at))
    }

    /** The user finished the task. A one-time reminder is cleared; a repeating one keeps its next time. */
    fun done(ctx: Context, memoId: String) {
        val active = AlarmStore.get(ctx, activeKey(memoId))
        cancelSlot(ctx, activeKey(memoId))
        if (active != null && active.task && memoId != TEST_ID) {
            // A one-time task is finished: it goes to the archive.
            cancelSlot(ctx, memoId)
            try {
                val now = System.currentTimeMillis()
                FirebaseFirestore.getInstance().collection("memos").document(memoId)
                    .update("reminderAt", FieldValue.delete(), "archivedAt", now, "updatedAt", now)
            } catch (e: Exception) {
                // Not signed in or offline.
            }
        } else if (active != null && active.repeat == null && memoId != TEST_ID) {
            cancelSlot(ctx, memoId)
            try {
                FirebaseFirestore.getInstance().collection("memos").document(memoId)
                    .update("reminderAt", FieldValue.delete(), "updatedAt", System.currentTimeMillis())
            } catch (e: Exception) {
                // Not signed in or offline.
            }
        }
    }

    private fun clearReminderInCloud(memoId: String) {
        try {
            FirebaseFirestore.getInstance().collection("memos").document(memoId)
                .update("reminderAt", FieldValue.delete())
        } catch (e: Exception) {
            // Not signed in or offline.
        }
    }

    private fun setReminderInCloud(memoId: String, at: Long) {
        try {
            FirebaseFirestore.getInstance().collection("memos").document(memoId)
                .update("reminderAt", at)
        } catch (e: Exception) {
            // Not signed in or offline.
        }
    }

    /**
     * Match the alarms on this phone to the memos in the cloud.
     * Only reminders that this user chose to get ([Memo.ringsFor]) ring on this phone.
     */
    fun sync(ctx: Context, memos: List<Memo>, email: String, uid: String) {
        val existing = AlarmStore.all(ctx)
        val now = System.currentTimeMillis()

        // Repeating reminders whose time passed (phone was off, etc.) move on to the next time.
        val current = memos.filter { !it.isDeleted && !it.isArchived }.map { memo ->
            val at = memo.reminderAt
            val rule = memo.repeat
            if (at != null && rule != null && at <= now) {
                val next = rule.nextAfter(now)
                if (next != null) {
                    setReminderInCloud(memo.id, next)
                    memo.copy(reminderAt = next)
                } else if (rule.until != null || rule.count != null) {
                    // The end date has passed: the reminder is over.
                    clearReminderInCloud(memo.id)
                    memo.copy(reminderAt = null)
                } else {
                    memo
                }
            } else {
                memo
            }
        }

        val mine = current.filter { it.reminderAt != null && it.ringsFor(email, uid) }.associateBy { it.id }

        for ((key, entry) in existing) {
            if (entry.memoId == TEST_ID) continue
            if (!mine.containsKey(entry.memoId)) cancelSlot(ctx, key)
        }

        for (memo in mine.values) {
            val target = memo.reminderAt ?: continue
            val rule = memo.repeat
            val body = memo.reminderBody()

            val scheduled = existing[memo.id]
            if (scheduled != null && scheduled.sourceAt == target) {
                val updated = scheduled.copy(
                    title = memo.title,
                    body = body,
                    snoozeMinutes = memo.snoozeMinutes,
                    repeat = rule,
                    task = memo.isTask,
                )
                if (updated != scheduled) AlarmStore.put(ctx, updated)
                if (updated.time > now) setAlarm(ctx, updated)
            } else {
                if (scheduled != null) cancelSlot(ctx, memo.id)
                if (target > now) {
                    schedule(
                        ctx,
                        AlarmEntry(
                            key = memo.id,
                            memoId = memo.id,
                            time = target,
                            sourceAt = target,
                            title = memo.title,
                            body = body,
                            snoozeMinutes = memo.snoozeMinutes,
                            repeat = rule,
                            task = memo.isTask,
                        ),
                    )
                }
            }

            val active = existing[activeKey(memo.id)]
            if (active != null) {
                val updated = active.copy(
                    title = memo.title,
                    body = body,
                    snoozeMinutes = memo.snoozeMinutes,
                    repeat = rule,
                )
                if (updated != active) AlarmStore.put(ctx, updated)
            }
        }
    }

    private fun setAlarm(ctx: Context, entry: AlarmEntry) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val operation = firePendingIntent(ctx, entry.key)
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

    private fun firePendingIntent(ctx: Context, key: String): PendingIntent {
        val intent = Intent(ctx, AlarmReceiver::class.java)
            .setAction("com.memome.app.FIRE.$key")
            .putExtra(EXTRA_KEY, key)
        return PendingIntent.getBroadcast(
            ctx,
            key.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
