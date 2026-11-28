package com.islamic.sangi.logic

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.islamic.sangi.MainActivity
import java.time.LocalTime

/** Android side of the HTML `askPermission()` / `notify()` / `navigator.vibrate`. */
object Notifications {
    private const val CHANNEL = "prayer_alerts"

    /** Same alerts without the system sound/vibration: used when the app plays its own sound (HTML `silent: true`). */
    private const val CHANNEL_SILENT = "prayer_alerts_silent"

    /** HTML `Notification.permission === "granted"`. On Android 13+ this also needs POST_NOTIFICATIONS. */
    fun isEnabled(c: Context) = NotificationManagerCompat.from(c).areNotificationsEnabled()

    /** Whether the app must ask (Android 13+) before it may post. Below 13 notifications are on unless blocked in settings. */
    val needsRuntimePermission get() = Build.VERSION.SDK_INT >= 33
    const val PERMISSION = Manifest.permission.POST_NOTIFICATIONS

    fun canVibrate(c: Context): Boolean = vibrator(c)?.hasVibrator() == true

    /** HTML `navigator.vibrate(60)` when Vibrate is switched on. */
    fun buzz(c: Context, ms: Long = 60) {
        vibrator(c)?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    /** HTML notify(): `navigator.vibrate([200, 100, 200])` when Vibrate is on. */
    fun buzzPattern(c: Context) {
        vibrator(c)?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 200, 100, 200), -1))
    }

    @Suppress("DEPRECATION")
    private fun vibrator(c: Context): Vibrator? = ContextCompat.getSystemService(c, Vibrator::class.java)

    private fun ensureChannel(c: Context, silent: Boolean) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!silent) {
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, "নামাজের অ্যালার্ট", NotificationManager.IMPORTANCE_HIGH),
                )
            }
        } else if (nm.getNotificationChannel(CHANNEL_SILENT) == null) {
            val ch = NotificationChannel(CHANNEL_SILENT, "নামাজের অ্যালার্ট (নীরব)", NotificationManager.IMPORTANCE_HIGH)
            ch.setSound(null, null)
            ch.enableVibration(false)
            nm.createNotificationChannel(ch)
        }
    }

    /** One notification id per prayer, like the HTML `tag: "ic-" + key` (a new alert replaces the old one of that prayer). */
    fun alertId(key: String): Int = 2001 + PRAYER_KEYS.indexOf(key).coerceAtLeast(0)

    /**
     * HTML showNote(title, { body, tag, renotify: true, silent, data: { url: "#prayer" } }). Caller vibrates / plays first.
     * [silent] = HTML `silent: cfg.sound === "silent" || played`: the sound is the app's own (or none), not the system's.
     * Tapping it opens the app.
     */
    @SuppressLint("MissingPermission")
    fun postAlert(c: Context, id: Int, title: String, text: String, silent: Boolean) {
        if (!isEnabled(c)) return
        if (needsRuntimePermission &&
            ContextCompat.checkSelfPermission(c, PERMISSION) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(c, silent)
        val open = PendingIntent.getActivity(
            c, 0,
            Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(c, if (silent) CHANNEL_SILENT else CHANNEL)
            .setSmallIcon(com.islamic.sangi.R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(c).notify(id, n)
    }

    /** HTML Test Alert: notify("Test alert", "Prayer alerts are working · <time>"). Caller checks [isEnabled] first. */
    fun postTest(c: Context, silent: Boolean = false) {
        val now = LocalTime.now()
        postAlert(c, 1001, "টেস্ট অ্যালার্ট", "নামাজের অ্যালার্ট কাজ করছে · " + Bn.clock(now.hour, now.minute), silent)
    }
}
