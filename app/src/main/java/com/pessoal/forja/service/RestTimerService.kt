package com.pessoal.forja.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.pessoal.forja.MainActivity
import com.pessoal.forja.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

data class RestTimerState(
    val visible: Boolean = false,
    val remainingSeconds: Int = 60,
    val totalSeconds: Int = 60,
    val finished: Boolean = false
)

class RestTimerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var timerJob: Job? = null
    private var tone: ToneGenerator? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startTimer(intent.getIntExtra(EXTRA_SECONDS, 60).coerceIn(5, 600))
            ACTION_SKIP, ACTION_DISMISS -> stopTimer()
        }
        return START_NOT_STICKY
    }

    private fun startTimer(totalSeconds: Int) {
        createChannel()
        timerJob?.cancel()
        _state.value = RestTimerState(
            visible = true,
            remainingSeconds = totalSeconds,
            totalSeconds = totalSeconds,
            finished = false
        )
        startForegroundCompat(buildNotification(totalSeconds, totalSeconds, false))

        timerJob = scope.launch {
            val end = SystemClock.elapsedRealtime() + totalSeconds * 1000L
            while (isActive) {
                val remaining = (((end - SystemClock.elapsedRealtime()) + 999L) / 1000L)
                    .toInt()
                    .coerceAtLeast(0)
                _state.value = RestTimerState(
                    visible = true,
                    remainingSeconds = remaining,
                    totalSeconds = totalSeconds,
                    finished = false
                )
                if (remaining <= 0) break
                delay(250)
            }

            if (isActive) {
                _state.value = RestTimerState(
                    visible = true,
                    remainingSeconds = 0,
                    totalSeconds = totalSeconds,
                    finished = true
                )
                updateNotification(0, totalSeconds, true)
                notifyFinished()
                // Keep the finished notification visible for 30 seconds. It is
                // replaced by the next rest or removed early by skip/dismiss.
                delay(FINISHED_NOTIFICATION_MILLIS)
                _state.value = RestTimerState()
                NotificationManagerCompat.from(this@RestTimerService)
                    .cancel(NOTIFICATION_ID)
                ServiceCompat.stopForeground(this@RestTimerService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
        _state.value = RestTimerState()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundCompat(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    private fun buildNotification(remaining: Int, total: Int, finished: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_WORKOUT, true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val action = if (finished) ACTION_DISMISS else ACTION_SKIP
        val actionLabel = if (finished) "Fechar" else "Pular"
        val actionIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, RestTimerService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (finished) "Descanso concluído" else "Descanso"
        val text = if (finished) "Hora da próxima série." else "Próxima série ao final da contagem."

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (finished) {
            builder
                .setOngoing(false)
                .setAutoCancel(true)
                .setShowWhen(false)
                .setTimeoutAfter(FINISHED_NOTIFICATION_MILLIS)
        } else {
            builder
                .addAction(0, actionLabel, actionIntent)
                .setOngoing(true)
                .setAutoCancel(false)
                .setShowWhen(false)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setWhen(SystemClock.elapsedRealtime() + remaining * 1000L)
        }
        return builder.build()
    }

    private fun updateNotification(remaining: Int, total: Int, finished: Boolean) {
        try {
            NotificationManagerCompat.from(this).notify(
                NOTIFICATION_ID,
                buildNotification(remaining, total, finished)
            )
        } catch (_: SecurityException) {
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Timer de descanso",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Contagem regressiva entre séries"
                setSound(null, null)
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun notifyFinished() {
        try {
            val generator = ToneGenerator(AudioManager.STREAM_MUSIC, 90)
            tone = generator
            generator.startTone(ToneGenerator.TONE_PROP_BEEP2, 700)
            scope.launch {
                delay(900)
                generator.release()
                if (tone === generator) tone = null
            }
        } catch (_: Throwable) {
        }

        try {
            val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (vibrator != null && vibrator.hasVibrator()) {
                val pattern = longArrayOf(0, 220, 120, 220)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(pattern, -1)
                }
            }
        } catch (_: Throwable) {
        }
    }

    override fun onDestroy() {
        timerJob?.cancel()
        tone?.release()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "rest_timer"
        private const val NOTIFICATION_ID = 4101
        private const val ACTION_START = "com.pessoal.forja.REST_START"
        private const val ACTION_SKIP = "com.pessoal.forja.REST_SKIP"
        private const val ACTION_DISMISS = "com.pessoal.forja.REST_DISMISS"
        private const val EXTRA_SECONDS = "seconds"
        private const val FINISHED_NOTIFICATION_MILLIS = 30_000L

        private val _state = MutableStateFlow(RestTimerState())
        val state: StateFlow<RestTimerState> = _state.asStateFlow()

        fun start(context: Context, seconds: Int) {
            val intent = Intent(context, RestTimerService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_SECONDS, seconds)
            ContextCompat.startForegroundService(context, intent)
        }

        fun skip(context: Context) {
            // Se o serviço já não estiver ativo, não há timer para encerrar.
            runCatching { context.startService(
                Intent(context, RestTimerService::class.java).setAction(ACTION_SKIP)
            ) }
        }

        fun dismiss(context: Context) {
            runCatching { context.startService(
                Intent(context, RestTimerService::class.java).setAction(ACTION_DISMISS)
            ) }
        }

        private fun formatSeconds(total: Int): String {
            val minutes = total / 60
            val seconds = total % 60
            return String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}
