package com.pessoal.forja.reminder

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.pessoal.forja.data.GymRepository
import com.pessoal.forja.data.SettingsData
import java.util.Calendar
import java.util.concurrent.TimeUnit

object ReminderScheduler {

    private const val PREFIX = "workout_reminder_"

    fun apply(context: Context, settings: SettingsData) {
        val manager = WorkManager.getInstance(context.applicationContext)
        for (day in 1..7) {
            manager.cancelUniqueWork(PREFIX + day)
        }
        if (!settings.remindersEnabled) return

        val days = settings.reminderDaysCsv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .distinct()
        days.forEach { day ->
            scheduleNext(
                context = context,
                day = day,
                hour = settings.reminderHour,
                minute = settings.reminderMinute
            )
        }
    }

    fun scheduleNext(context: Context, day: Int, hour: Int, minute: Int) {
        val delay = millisUntilNext(day, hour, minute)
        val data = Data.Builder().putInt("day", day).build()
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(PREFIX + day, ExistingWorkPolicy.REPLACE, request)
    }

    internal suspend fun settingsOrNull(context: Context): SettingsData? {
        return runCatching { GymRepository(context).loadSettings() }.getOrNull()
    }

    private fun millisUntilNext(day: Int, hour: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance()
        target.timeInMillis = now.timeInMillis
        target.set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
        target.set(Calendar.MINUTE, minute.coerceIn(0, 59))
        target.set(Calendar.SECOND, 0)
        target.set(Calendar.MILLISECOND, 0)

        val calendarDay = if (day == 7) Calendar.SUNDAY else day + 1
        var daysAhead = (calendarDay - now.get(Calendar.DAY_OF_WEEK) + 7) % 7
        if (daysAhead == 0 && target.timeInMillis <= now.timeInMillis) daysAhead = 7
        target.add(Calendar.DAY_OF_MONTH, daysAhead)
        return (target.timeInMillis - now.timeInMillis).coerceAtLeast(0L)
    }
}
