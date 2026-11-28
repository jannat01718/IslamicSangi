package com.islamic.sangi.logic

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * Plays the adhan when an alert fires with the app closed. A foreground service (type mediaPlayback) keeps the
 * process alive while the sound plays, so the person's own file (up to 15 MB) is not cut off. It stops itself
 * when [AdhanPlayer] has finished or was stopped (the "Stop Adhan" button of the Adhan page, or the Stop action
 * of the notification below).
 */
class AdhanService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var focus: AudioFocusRequest? = null

    private val watch = object : Runnable {
        override fun run() {
            if (AdhanPlayer.isActive()) main.postDelayed(this, 1000) else finish()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            AdhanPlayer.stop()
            finish()
            return START_NOT_STICKY
        }
        try {
            enterForeground()
        } catch (e: Exception) {
            // Android refused the foreground start (restriction / missing permission): never crash the app for it
            finish()
            return START_NOT_STICKY
        }
        val sound = intent?.getStringExtra(EXTRA_SOUND) ?: "default"
        requestFocus()
        // alarm = true: plays on the alarm volume, so it is heard even when the media volume is low
        if (!AdhanPlayer.play(this, sound, alarm = true)) {
            finish()
            return START_NOT_STICKY
        }
        main.removeCallbacks(watch)
        main.postDelayed(watch, 1000)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        main.removeCallbacks(watch)
        abandonFocus()
        super.onDestroy()
    }

    private fun finish() {
        main.removeCallbacks(watch)
        abandonFocus()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun enterForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "আযান চলছে", NotificationManager.IMPORTANCE_LOW))
        }
        val stop = PendingIntent.getService(
            this, 0, Intent(this, AdhanService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(com.islamic.sangi.R.drawable.ic_notification)
            .setContentTitle("আযান চলছে")
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, "আযান থামান", stop)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, n, type)
    }

    private fun requestFocus() {
        abandonFocus() // a second alert while one still plays must not leak the first request
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setOnAudioFocusChangeListener { }
            .build()
        focus = req
        am.requestAudioFocus(req)
    }

    private fun abandonFocus() {
        val req = focus ?: return
        focus = null
        (getSystemService(Context.AUDIO_SERVICE) as AudioManager).abandonAudioFocusRequest(req)
    }

    companion object {
        private const val CHANNEL = "adhan_playing"
        private const val NOTIFICATION_ID = 3001
        private const val ACTION_STOP = "com.islamic.sangi.ADHAN_STOP"
        private const val EXTRA_SOUND = "sound"

        /** Starts the sound. False when Android does not allow a foreground service right now: the alert then uses the system sound. */
        fun start(c: Context, sound: String): Boolean = try {
            ContextCompat.startForegroundService(
                c.applicationContext,
                Intent(c.applicationContext, AdhanService::class.java).putExtra(EXTRA_SOUND, sound),
            )
            true
        } catch (e: Exception) {
            false
        }
    }
}
