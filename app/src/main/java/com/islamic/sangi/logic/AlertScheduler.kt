package com.islamic.sangi.logic

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * Sets the ONE alarm for the next alert (prayer time or reminder). When it fires, [AlertReceiver] handles it and
 * sets the next one, so there is never more than one pending alarm and nothing to clean up.
 *
 * Exact alarms need the "Alarms & reminders" permission on Android 12+ (SCHEDULE_EXACT_ALARM). Without it the
 * alarm is still set, but inexact (Android may delay it by minutes), see [canExact].
 */
object AlertScheduler {
    const val ACTION_FIRE = "com.islamic.sangi.ALERT_FIRE"
    private const val REQUEST_CODE = 7001

    private fun alarmManager(c: Context) = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun pending(c: Context): PendingIntent {
        val i = Intent(c, AlertReceiver::class.java).setAction(ACTION_FIRE)
        return PendingIntent.getBroadcast(c, REQUEST_CODE, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Android 12+: the person may switch exact alarms off for the app in system settings. */
    fun canExact(c: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || alarmManager(c.applicationContext).canScheduleExactAlarms()

    /** System page where the person allows "Alarms & reminders" for this app; null below Android 12 (always allowed). */
    fun exactSettingsIntent(c: Context): Intent? =
        if (Build.VERSION.SDK_INT >= 31) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + c.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else null

    /**
     * Sets the alarm for the first alert after [now], or cancels it when there is none (Adhan off, all prayers off).
     * [now] must be the same instant the caller used to handle the due alerts: with a second clock read, an alert
     * that falls between the two reads would be neither handled nor scheduled.
     */
    fun reschedule(c: Context, s: PrayerSettings, a: AlertPrefs, now: Long = System.currentTimeMillis()) {
        val app = c.applicationContext
        val am = alarmManager(app)
        val pi = pending(app)
        val next = AlertPlanner.next(AlertPlanner.events(s, a, now), now)
        if (next == null) {
            am.cancel(pi)
            return
        }
        try {
            if (canExact(app)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.at, pi)
        } catch (e: SecurityException) {
            // permission taken away between the check and the call
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.at, pi)
        }
    }
}
