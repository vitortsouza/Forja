package com.pessoal.forja.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pessoal.forja.MainActivity
import com.pessoal.forja.R

class ReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val day = inputData.getInt("day", 1)
        val settings = ReminderScheduler.settingsOrNull(applicationContext) ?: return Result.success()
        val enabled = settings.reminderDaysCsv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .contains(day)
        if (settings.remindersEnabled && enabled) {
            val hasPendingWorkout = runCatching {
                val repository = com.pessoal.forja.data.GymRepository(applicationContext)
                val dashboard = repository.loadDashboard()
                dashboard.days.any { it.dayIndex !in dashboard.completedDays }
            }.getOrDefault(true)
            if (hasPendingWorkout) showNotification()
        }
        if (settings.remindersEnabled) {
            ReminderScheduler.scheduleNext(
                applicationContext,
                day,
                settings.reminderHour,
                settings.reminderMinute
            )
        }
        return Result.success()
    }

    private fun showNotification() {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Lembretes de treino",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Avisos nos dias e horários escolhidos para treinar."
                }
            )
        }
        if (!NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) return
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_WORKOUT, true)
        }
        val pending = PendingIntent.getActivity(
            applicationContext,
            7100 + inputData.getInt("day", 1),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Hora de treinar")
            .setContentText("Seu plano está pronto. Abra o Forja e comece a sessão.")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        manager.notify(7100 + inputData.getInt("day", 1), notification)
    }

    private companion object {
        const val CHANNEL_ID = "workout_reminders"
    }
}
