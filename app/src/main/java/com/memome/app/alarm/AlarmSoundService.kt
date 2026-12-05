package com.memome.app.alarm

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * Plays the reminder sound and vibration in a loop, like an alarm clock,
 * at alarm volume (so it rings even when the phone is on silent).
 * Stops after a few minutes, or when the user taps Done or Snooze.
 */
class AlarmSoundService : Service() {
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val key = intent?.getStringExtra(AlarmScheduler.EXTRA_KEY)
        val entry = if (key != null) AlarmStore.get(this, key) else null
        if (key == null || entry == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = Notifications.build(this, entry, loud = false)
        try {
            val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED else 0
            ServiceCompat.startForeground(this, Notifications.notificationId(key), notification, type)
        } catch (e: Exception) {
            // Not allowed to run in the foreground: let the notification ring by itself.
            Notifications.showLoud(this, entry)
            stopSelf()
            return START_NOT_STICKY
        }

        val previous = currentKey
        currentKey = key
        if (previous != null && previous != key) {
            // Another reminder was ringing: leave it on screen quietly.
            AlarmStore.get(this, previous)?.let { Notifications.showSilent(this, it) }
        }

        handler.removeCallbacksAndMessages(null)
        stopSound()
        var playSound = true
        var allowVibration = true
        if (Notifications.respectSilent(this)) {
            when (getSystemService(AudioManager::class.java)?.ringerMode) {
                AudioManager.RINGER_MODE_SILENT -> {
                    playSound = false
                    allowVibration = false
                }
                AudioManager.RINGER_MODE_VIBRATE -> playSound = false
                else -> {}
            }
        }
        if (playSound) startSound(entry.memoId)
        if (allowVibration && Notifications.vibrate(this)) startVibration()

        handler.postDelayed({ timeOut(key) }, RING_MILLIS)
        return START_NOT_STICKY
    }

    private fun startSound(memoId: String) {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val chosen = Notifications.soundUriFor(this, memoId)
        val candidates = listOfNotNull(chosen, Notifications.defaultSoundUri())
        for (uri in candidates) {
            if (tryPlay(uri, attrs)) return
        }
    }

    private fun tryPlay(uri: Uri, attrs: AudioAttributes): Boolean {
        val mp = MediaPlayer()
        return try {
            mp.setAudioAttributes(attrs)
            mp.setDataSource(this, uri)
            mp.isLooping = true
            mp.prepare()
            if (Notifications.crescendo(this)) {
                mp.setVolume(RAMP_START, RAMP_START)
                rampStep = 0
            }
            mp.start()
            player = mp
            if (Notifications.crescendo(this)) handler.postDelayed(rampRunnable, RAMP_INTERVAL)
            true
        } catch (e: Exception) {
            mp.release()
            false
        }
    }

    private var rampStep = 0

    /** Raises the volume a little every second, from quiet to full in about 30 seconds. */
    private val rampRunnable: Runnable = object : Runnable {
        override fun run() {
            val mp = player ?: return
            rampStep++
            val fraction = (rampStep.toFloat() / RAMP_STEPS).coerceAtMost(1f)
            val volume = RAMP_START + (1f - RAMP_START) * fraction
            try {
                mp.setVolume(volume, volume)
            } catch (e: Exception) {
                return
            }
            if (fraction < 1f) handler.postDelayed(this, RAMP_INTERVAL)
        }
    }

    private fun startVibration() {
        val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        }
        if (v == null || !v.hasVibrator()) return
        vibrator = v
        v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 500, 800, 1200), 0))
    }

    private fun stopSound() {
        handler.removeCallbacks(rampRunnable)
        try {
            player?.stop()
        } catch (e: Exception) {
            // Ignore.
        }
        player?.release()
        player = null
        vibrator?.cancel()
        vibrator = null
    }

    /** Nobody reacted for a while: stop ringing, keep the reminder on screen. */
    private fun timeOut(key: String) {
        stopSound()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
        AlarmStore.get(this, key)?.let { Notifications.showSilent(this, it) }
        currentKey = null
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        stopSound()
        currentKey = null
        super.onDestroy()
    }

    companion object {
        private const val RING_MILLIS = 5 * 60 * 1000L
        private const val RAMP_START = 0.05f
        private const val RAMP_STEPS = 30
        private const val RAMP_INTERVAL = 1000L

        /** Key of the reminder that is ringing now, if any. */
        @Volatile
        var currentKey: String? = null

        fun start(ctx: Context, key: String) {
            val intent = Intent(ctx, AlarmSoundService::class.java).putExtra(AlarmScheduler.EXTRA_KEY, key)
            ContextCompat.startForegroundService(ctx, intent)
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, AlarmSoundService::class.java))
            currentKey = null
        }
    }
}
