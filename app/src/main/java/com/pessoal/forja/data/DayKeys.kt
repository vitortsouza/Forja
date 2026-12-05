package com.pessoal.forja.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Utilitários de data baseados no calendário local.
 *
 * Evita aritmética de 24h em milissegundos, que erra em transições de
 * horário de verão. O fuso é lido a cada chamada para respeitar mudanças
 * feitas pelo sistema enquanto o app está em execução.
 */
internal object DayKeys {

    private const val PATTERN = "yyyy-MM-dd"

    fun key(timestamp: Long): String = formatter().format(Date(timestamp))

    fun previous(day: String): String {
        val parsed = formatter().parse(day) ?: return day
        val calendar = Calendar.getInstance().apply {
            time = parsed
            add(Calendar.DAY_OF_MONTH, -1)
        }
        return formatter().format(calendar.time)
    }

    fun startOfWeek(now: Long = System.currentTimeMillis()): Long {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val daysFromMonday = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7
        calendar.add(Calendar.DAY_OF_MONTH, -daysFromMonday)
        return calendar.timeInMillis
    }

    fun streakFrom(
        timestamps: List<Long>,
        today: Long = System.currentTimeMillis()
    ): Int {
        val days = timestamps
            .filter { it > 0 }
            .map { key(it) }
            .distinct()
            .sortedDescending()
        if (days.isEmpty()) return 0

        var streak = 0
        var expected = key(today)
        for (day in days) {
            if (day == expected) {
                streak++
                expected = previous(expected)
            } else if (streak == 0) {
                // A sequência pode começar ontem quando ainda não há atividade hoje.
                expected = previous(expected)
                if (day == expected) {
                    streak++
                    expected = previous(expected)
                } else {
                    break
                }
            } else {
                break
            }
        }
        return streak
    }

    private fun formatter(): SimpleDateFormat =
        SimpleDateFormat(PATTERN, Locale.US).apply {
            timeZone = TimeZone.getDefault()
        }
}
