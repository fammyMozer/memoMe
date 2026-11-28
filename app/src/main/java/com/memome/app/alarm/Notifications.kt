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
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.memome.app.LocaleHelper
import com.memome.app.R

object Notifications {
    const val ACTION_DONE = "com.memome.app.ACTION_DONE"
    const val ACTION_SNOOZE = "com.memome.app.ACTION_SNOOZE"

    private const val PREFS = "memome_sound"
    private const val KEY_URI = "sound_uri"
    private const val KEY_VERSION = "channel_version"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * Android fixes a channel's sound when it is created, so each sound change
     * creates a new channel with a new id.
     */
    fun channelId(ctx: Context): String {
        val version = prefs(ctx).getInt(KEY_VERSION, 0)
        return if (version == 0) "memome_alarms" else "memome_alarms_v$version"
    }

    /** The chosen reminder sound, or the phone's default alarm sound. */
    fun soundUri(ctx: Context): Uri? {
        val saved = prefs(ctx).getString(KEY_URI, null)
        if (saved != null) return Uri.parse(saved)
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    }

    fun soundName(ctx: Context): String {
        val uri = soundUri(ctx) ?: return ""
        return try {
            RingtoneManager.getRingtone(ctx, uri)?.getTitle(ctx) ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    fun setSound(ctx: Context, uri: Uri?) {
        if (uri == null) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val oldId = channelId(ctx)
        val version = prefs(ctx).getInt(KEY_VERSION, 0) + 1
        prefs(ctx).edit().putString(KEY_URI, uri.toString()).putInt(KEY_VERSION, version).commit()
        try {
            nm.deleteNotificationChannel(oldId)
        } catch (e: Exception) {
            // Ignore.
        }
        createChannels(ctx)
    }

    fun createChannels(context: Context) {
        val ctx = LocaleHelper.wrap(context)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val channel = NotificationChannel(
            channelId(ctx),
            ctx.getString(R.string.channel_alarms),
            NotificationManager.IMPORTANCE_HIGH,
        )
        channel.description = ctx.getString(R.string.channel_alarms_desc)
        channel.setSound(soundUri(ctx), attrs)
        channel.enableVibration(true)
        channel.vibrationPattern = longArrayOf(0, 800, 400, 800, 400, 800)
        channel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        nm.createNotificationChannel(channel)
    }

    fun notificationId(key: String): Int = key.hashCode()

    fun cancel(ctx: Context, key: String) {
        ctx.getSystemService(NotificationManager::class.java).cancel(notificationId(key))
    }

    fun showAlarm(context: Context, entry: AlarmEntry) {
        val ctx = LocaleHelper.wrap(context)
        createChannels(ctx)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nid = notificationId(entry.key)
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

        val notification = NotificationCompat.Builder(ctx, channelId(ctx))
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
