package com.islamic.sangi.logic

import android.content.Context
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Android side of the HTML `fireAlerts(n)`. One code path for everything that can make an alert due:
 * the alarm itself, boot / app update / clock or time-zone change, app start and any settings change.
 * Each alert is handled at most once ([AlertFired]); afterwards the next alarm is set.
 */
object AlertHandler {

    /** Reads the saved settings (small file, same as the ViewModels do) and runs [process]. */
    fun process(c: Context) {
        val repo = SettingsRepository.get(c)
        val s = runBlocking { repo.prayer.first() }
        val a = runBlocking { repo.alerts.first() }
        process(c, s, a)
    }

    /** [allowMissed] = HTML `gap`, see [AlertPlanner.action]. False only for a settings change while the app runs. */
    fun process(c: Context, s: PrayerSettings, a: AlertPrefs, allowMissed: Boolean = true) {
        val app = c.applicationContext
        val now = System.currentTimeMillis()
        for (e in AlertPlanner.events(s, a, now)) { // sorted by time
            if (e.at > now) break
            val action = AlertPlanner.action(e, now, allowMissed)
            if (action == AlertAction.SKIP) continue
            if (!AlertFired.mark(app, e)) continue
            deliver(app, s, a, e, action)
        }
        AlertScheduler.reschedule(app, s, a, now)
    }

    /** HTML notify(title, body, isAdhan, tag): vibrate, play the sound (adhan only), show the notification. */
    private fun deliver(app: Context, s: PrayerSettings, a: AlertPrefs, e: AlertEvent, action: AlertAction) {
        val name = Bn.PRAYER_NAME.getValue(e.key)
        val time = PrayerUi.prayerTime(s.location, e.prayerAt, e.key)
        val (title, body) = when (action) {
            AlertAction.ADHAN -> "$name — নামাজের সময়" to "এখন $name নামাজের ওয়াক্ত · $time"
            AlertAction.MISSED -> "$name নামাজের ওয়াক্ত শুরু হয়েছে" to "$time থেকে ওয়াক্ত শুরু — অ্যাপ বন্ধ থাকায় আযান বাজেনি"
            AlertAction.REMINDER -> "$name নামাজের আর ${Bn.digits(a.lead)} মিনিট বাকি" to "$name নামাজ $time"
            AlertAction.SKIP -> return
        }
        // HTML notify(): `if (tag !== "ic-test") addNotice(title, body)` comes first. Test Alert does not go through here.
        NoticeStore.add(app, title, body)
        if (a.vibrate && Notifications.canVibrate(app)) Notifications.buzzPattern(app)
        // HTML: only the adhan plays the chosen sound; reminders and "missed" are just notifications
        val played = action == AlertAction.ADHAN && a.sound != "silent" && AdhanService.start(app, a.sound)
        // HTML `silent: cfg.sound === "silent" || played`
        Notifications.postAlert(app, Notifications.alertId(e.key), title, body, silent = a.sound == "silent" || played)
    }
}
