package com.islamic.sangi.logic

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlin.concurrent.thread

/**
 * Wakes the app for the alarm and for everything that makes the pending alarm wrong or lost:
 * reboot, app update, clock change, time-zone change (prayer times follow the device offset when no fixed
 * time zone is saved) and the person allowing exact alarms.
 */
class AlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            AlertScheduler.ACTION_FIRE,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            -> {
                // process() reads the DataStore (runBlocking) and may start the sound service: keep it off the main
                // thread; goAsync() keeps the receiver (and the right to start the service) alive until finish().
                val pending = goAsync()
                thread {
                    try { AlertHandler.process(context) } finally { pending.finish() }
                }
            }
        }
    }
}
