package com.medstudy.app

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.concurrent.TimeUnit

object StudyReminderScheduler {
    private const val WORK_NAME = "medstudy_daily_reminders"
    fun schedule(context: Context, replace: Boolean = false) {
        val prefs = context.getSharedPreferences("medstudy_settings", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("study_reminders", false)) { cancel(context); return }
        val signature = "v2:${prefs.getInt("reminder_hour", 19)}:${prefs.getInt("reminder_minute", 0)}"
        val mustReplace = replace || prefs.getString("scheduled_reminder", null) != signature
        val now = Calendar.getInstance()
        val delay = nextReminderAt(now, prefs.getInt("reminder_hour", 19), prefs.getInt("reminder_minute", 0)) - now.timeInMillis
        val request = PeriodicWorkRequestBuilder<StudyReminderWorker>(24, TimeUnit.HOURS).setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME,
            if (mustReplace) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP, request)
        prefs.edit().putString("scheduled_reminder", signature).apply()
    }
    fun cancel(context: Context) { WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME) }
}
