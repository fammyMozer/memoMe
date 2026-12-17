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
    const val ACTION_SWIPED = "com.memome.app.ACTION_SWIPED"

    const val SWIPE_SNOOZE = "snooze"
    const val SWIPE_DONE = "done"

    /** Silent channel: memoMe plays the sound itself (like an alarm clock). */
    private const val CHANNEL_QUIET = "memome_alarm_quiet"

    /** Backup channel with the phone's alarm sound, used only if memoMe cannot play the sound itself. */
    private const val CHANNEL_LOUD = "memome_alarm_loud"

    private const val PREFS = "memome_sound"
    private const val KEY_URI = "sound_uri"
    private const val KEY_NAME = "sound_name"
    private const val KEY_VIBRATE = "vibrate"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun defaultSoundUri(): Uri? =
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

    /** The chosen reminder sound, or the phone's default alarm sound. */
    fun soundUri(ctx: Context): Uri? {
        val saved = prefs(ctx).getString(KEY_URI, null)
        if (saved != null) return Uri.parse(saved)
        return defaultSoundUri()
    }

    fun soundName(ctx: Context): String {
        val savedName = prefs(ctx).getString(KEY_NAME, null)
        if (!savedName.isNullOrBlank()) return savedName
        val uri = soundUri(ctx) ?: return ""
        return try {
            RingtoneManager.getRingtone(ctx, uri)?.getTitle(ctx) ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    fun setSound(ctx: Context, uri: Uri, name: String?) {
        prefs(ctx).edit()
            .putString(KEY_URI, uri.toString())
            .putString(KEY_NAME, name)
            .commit()
    }

    private const val MEMO_PREFS = "memome_memo_sounds"

    /** A sound chosen for one memo on this phone: its uri and name, or null for the general sound. */
    fun memoSound(ctx: Context, memoId: String): Pair<Uri, String>? {
        if (memoId.isBlank()) return null
        val p = ctx.getSharedPreferences(MEMO_PREFS, Context.MODE_PRIVATE)
        val uri = p.getString(memoId, null) ?: return null
        return Uri.parse(uri) to (p.getString(memoId + "#name", null) ?: "")
    }

    fun setMemoSound(ctx: Context, memoId: String, uri: Uri?, name: String) {
        if (memoId.isBlank()) return
        val edit = ctx.getSharedPreferences(MEMO_PREFS, Context.MODE_PRIVATE).edit()
        if (uri == null) {
            edit.remove(memoId).remove(memoId + "#name")
        } else {
            edit.putString(memoId, uri.toString()).putString(memoId + "#name", name)
        }
        edit.commit()
    }

    /** The sound to play for this memo: its own sound if chosen, otherwise the general one. */
    fun soundUriFor(ctx: Context, memoId: String): Uri? = memoSound(ctx, memoId)?.first ?: soundUri(ctx)

    fun crescendo(ctx: Context): Boolean = prefs(ctx).getBoolean("crescendo", true)

    fun setCrescendo(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean("crescendo", on).commit()
    }

    /** When on, a phone set to silent stays silent (and a phone set to vibrate only vibrates). */
    fun respectSilent(ctx: Context): Boolean = prefs(ctx).getBoolean("respect_silent", false)

    fun setRespectSilent(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean("respect_silent", on).commit()
    }

    /** What swiping the reminder away does: snooze (default) or done. */
    fun swipeAction(ctx: Context): String = prefs(ctx).getString("swipe_action", SWIPE_SNOOZE) ?: SWIPE_SNOOZE

    fun setSwipeAction(ctx: Context, value: String) {
        prefs(ctx).edit().putString("swipe_action", value).commit()
    }

    fun vibrate(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_VIBRATE, true)

    fun setVibrate(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_VIBRATE, on).commit()
    }

    /** The channel whose settings a user may want to open. */
    fun channelId(ctx: Context): String = CHANNEL_QUIET

    fun createChannels(context: Context) {
        val ctx = LocaleHelper.wrap(context)
        val nm = ctx.getSystemService(NotificationManager::class.java)

        // Remove channels from older versions.
        for (old in listOf("memome_alarms") + (1..30).map { "memome_alarms_v$it" }) {
            try {
                if (nm.getNotificationChannel(old) != null) nm.deleteNotificationChannel(old)
            } catch (e: Exception) {
                // Ignore.
            }
        }

        val quiet = NotificationChannel(
            CHANNEL_QUIET,
            ctx.getString(R.string.channel_alarms),
            NotificationManager.IMPORTANCE_HIGH,
        )
        quiet.description = ctx.getString(R.string.channel_alarms_desc)
        quiet.setSound(null, null)
        quiet.enableVibration(false)
        quiet.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        nm.createNotificationChannel(quiet)

        val loud = NotificationChannel(
            CHANNEL_LOUD,
            ctx.getString(R.string.channel_alarms_backup),
            NotificationManager.IMPORTANCE_HIGH,
        )
        loud.setSound(
            defaultSoundUri(),
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        loud.enableVibration(true)
        loud.vibrationPattern = longArrayOf(0, 800, 400, 800, 400, 800)
        loud.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        nm.createNotificationChannel(loud)
    }

    fun notificationId(key: String): Int = key.hashCode()

    fun cancel(ctx: Context, key: String) {
        if (AlarmSoundService.currentKey == key) AlarmSoundService.stop(ctx)
        ctx.getSystemService(NotificationManager::class.java).cancel(notificationId(key))
    }

    fun canNotify(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** Rings: starts the sound service, or falls back to a loud notification. */
    fun showAlarm(context: Context, entry: AlarmEntry) {
        if (!canNotify(context)) return
        try {
            AlarmSoundService.start(context, entry.key)
        } catch (e: Exception) {
            showLoud(context, entry)
        }
    }

    /** The reminder notification, without sound (the service plays the sound). */
    fun build(context: Context, entry: AlarmEntry, loud: Boolean): Notification {
        val ctx = LocaleHelper.wrap(context)
        createChannels(ctx)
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

        // Swiping the notification away stops the ringing too.
        val swipeIntent = Intent(ctx, ActionReceiver::class.java)
            .setAction(ACTION_SWIPED)
            .putExtra(AlarmScheduler.EXTRA_MEMO_ID, entry.memoId)
        val swipePi = PendingIntent.getBroadcast(ctx, nid, swipeIntent, flags)

        val title = entry.title.ifBlank { entry.body.ifBlank { ctx.getString(R.string.app_name) } }

        val notification = NotificationCompat.Builder(ctx, if (loud) CHANNEL_LOUD else CHANNEL_QUIET)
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
            .setDeleteIntent(swipePi)
            .addAction(0, ctx.getString(R.string.action_done), donePi)
            .addAction(0, ctx.getString(R.string.action_snooze_n, entry.snoozeMinutes), snoozePi)
            .build()
        if (loud) notification.flags = notification.flags or Notification.FLAG_INSISTENT
        return notification
    }

    /** Backup: a notification that plays the phone's alarm sound by itself. */
    fun showLoud(context: Context, entry: AlarmEntry) {
        if (!canNotify(context)) return
        val notification = build(context, entry, loud = true)
        context.getSystemService(NotificationManager::class.java).notify(notificationId(entry.key), notification)
    }

    /** Leaves the reminder on screen without sound (after the sound stopped by itself). */
    fun showSilent(context: Context, entry: AlarmEntry) {
        if (!canNotify(context)) return
        val notification = build(context, entry, loud = false)
        context.getSystemService(NotificationManager::class.java).notify(notificationId(entry.key), notification)
    }
}
