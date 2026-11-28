package com.memome.app.alarm

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.memome.app.R

object Notifications {
    const val CHANNEL_ALARMS = "memome_alarms"
    const val ACTION_DONE = "com.memome.app.ACTION_DONE"
    const val ACTION_SNOOZE = "com.memome.app.ACTION_SNOOZE"

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val channel = NotificationChannel(
            CHANNEL_ALARMS,
            ctx.getString(R.string.channel_alarms),
            NotificationManager.IMPORTANCE_HIGH,
        )
        channel.description = ctx.getString(R.string.channel_alarms_desc)
        channel.setSound(sound, attrs)
        channel.enableVibration(true)
        channel.vibrationPattern = longArrayOf(0, 800, 400, 800, 400, 800)
        channel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        nm.createNotificationChannel(channel)
    }

    fun notificationId(memoId: String): Int = memoId.hashCode()

    fun cancel(ctx: Context, memoId: String) {
        ctx.getSystemService(NotificationManager::class.java).cancel(notificationId(memoId))
    }

    fun showAlarm(ctx: Context, entry: AlarmEntry) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nid = notificationId(entry.memoId)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        val fullIntent = Intent(ctx, AlarmActivity::class.java)
            .setAction("com.memome.app.SHOW.${entry.memoId}")
            .putExtra(AlarmScheduler.EXTRA_MEMO_ID, entry.memoId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
        val fullPi = PendingIntent.getActivity(ctx, nid, fullIntent, flags)

        val doneIntent = Intent(ctx, ActionReceiver::class.java)
            .setAction(ACTION_DONE)
            .putExtra(AlarmScheduler.EXTRA_MEMO_ID, entry.memoId)
        val donePi = PendingIntent.getBroadcast(ctx, nid, doneIntent, flags)

        val snoozeIntent = Intent(ctx, ActionReceiver::class.java)
            .setAction(ACTION_SNOOZE)
            .putExtra(AlarmScheduler.EXTRA_MEMO_ID, entry.memoId)
        val snoozePi = PendingIntent.getBroadcast(ctx, nid, snoozeIntent, flags)

        val title = entry.title.ifBlank { entry.body.ifBlank { ctx.getString(R.string.app_name) } }

        val notification = NotificationCompat.Builder(ctx, CHANNEL_ALARMS)
            .setSmallIcon(R.drawable.ic_stat_memo)
            .setContentTitle(title)
            .setContentText(entry.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(entry.body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullPi)
            .setFullScreenIntent(fullPi, true)
            .addAction(0, ctx.getString(R.string.action_done), donePi)
            .addAction(0, ctx.getString(R.string.action_snooze_n, entry.snoozeMinutes), snoozePi)
            .build()
        // Keep ringing until the user reacts, like an alarm clock.
        notification.flags = notification.flags or Notification.FLAG_INSISTENT

        ctx.getSystemService(NotificationManager::class.java).notify(nid, notification)
    }
}
