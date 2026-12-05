package com.pessoal.forja.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class DayKeysTest {

    private lateinit var originalZone: TimeZone

    @Before
    fun setUp() {
        originalZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(originalZone)
    }

    @Test
    fun previousDaySurvivesSpringForward() {
        // 10/03/2024 teve transição de horário de verão nos EUA.
        assertEquals("2024-03-10", DayKeys.previous("2024-03-11"))
    }

    @Test
    fun previousDaySurvivesFallBack() {
        assertEquals("2024-11-03", DayKeys.previous("2024-11-04"))
    }

    @Test
    fun streakCountsConsecutiveDaysIncludingToday() {
        val today = timestamp(2024, 3, 11)
        val streak = DayKeys.streakFrom(
            listOf(timestamp(2024, 3, 11), timestamp(2024, 3, 10), timestamp(2024, 3, 9)),
            today = today
        )
        assertEquals(3, streak)
    }

    @Test
    fun streakStartsYesterdayWhenTodayIsEmpty() {
        val streak = DayKeys.streakFrom(
            listOf(timestamp(2024, 3, 10), timestamp(2024, 3, 9)),
            today = timestamp(2024, 3, 11)
        )
        assertEquals(2, streak)
    }

    @Test
    fun streakStopsAtGap() {
        val streak = DayKeys.streakFrom(
            listOf(timestamp(2024, 3, 11), timestamp(2024, 3, 9)),
            today = timestamp(2024, 3, 11)
        )
        assertEquals(1, streak)
    }

    @Test
    fun streakIgnoresFutureAndEmptyValues() {
        assertEquals(0, DayKeys.streakFrom(emptyList()))
        assertEquals(0, DayKeys.streakFrom(listOf(0L), today = timestamp(2024, 3, 11)))
    }

    @Test
    fun startOfWeekIsMondayEvenAcrossDst() {
        val start = DayKeys.startOfWeek(timestamp(2024, 3, 13))
        assertEquals("2024-03-11", DayKeys.key(start))
    }

    private fun timestamp(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }.timeInMillis
}
