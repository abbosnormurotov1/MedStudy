package com.medstudy.app

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class StudyReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val settings = applicationContext.getSharedPreferences("medstudy_settings", Context.MODE_PRIVATE)
        if (settings.getBoolean("study_reminders", false)) NotificationHelper.showNotification(applicationContext, "MedStudy",
            localized(settings.getString("language", "UZ") ?: "UZ", "Bugungi o‘qish uchun bir necha daqiqa ajrating.", "Выделите несколько минут на учёбу сегодня.", "Take a few minutes to learn today."), 1001)
        return Result.success()
    }
}
