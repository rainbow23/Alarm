package com.example.alarmsample

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "BootReceiver"
        const val PREFS_NAME = "alarm_prefs"
        const val KEY_ALARM_TIME = "alarm_time_millis"
        const val KEY_ALARM_LABEL = "alarm_label"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        Log.d(TAG, "Boot completed, restoring alarms...")

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val alarmTimeMillis = prefs.getLong(KEY_ALARM_TIME, -1L)
        val alarmLabel = prefs.getString(KEY_ALARM_LABEL, "アラーム") ?: "アラーム"

        if (alarmTimeMillis == -1L) {
            Log.d(TAG, "No alarm to restore")
            return
        }

        if (alarmTimeMillis > System.currentTimeMillis()) {
            val scheduler = AlarmScheduler(context)
            val success = scheduler.schedule(alarmTimeMillis, label = alarmLabel)
            Log.d(TAG, "Alarm restored: success=$success, time=$alarmTimeMillis")
        } else {
            prefs.edit().remove(KEY_ALARM_TIME).remove(KEY_ALARM_LABEL).apply()
            Log.d(TAG, "Alarm was in the past, removed from prefs")
        }
    }
}
