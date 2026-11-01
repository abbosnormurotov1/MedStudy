package com.medstudy.app

import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ReminderTimeTest {
    private fun clock(day: Int = 24, hour: Int = 18, minute: Int = 0) = Calendar.getInstance(TimeZone.getTimeZone("Asia/Tashkent")).apply {
        clear(); set(2026, Calendar.OCTOBER, day, hour, minute)
    }
    @Test fun usesChosenTimeInsteadOfHardcoded1900() {
        assertEquals(clock(hour = 21, minute = 35).timeInMillis, nextReminderAt(clock(), 21, 35))
    }
    @Test fun pastTimeMovesToNextDay() {
        assertEquals(clock(day = 25, hour = 8, minute = 15).timeInMillis, nextReminderAt(clock(), 8, 15))
    }
    @Test fun exactTimeDoesNotCreateImmediateDuplicate() {
        assertEquals(clock(day = 25, hour = 18).timeInMillis, nextReminderAt(clock(), 18, 0))
    }
    @Test fun monthBoundary() {
        val start = clock(day = 31, hour = 22)
        val expected = clock(day = 31, hour = 7).apply { add(Calendar.DAY_OF_YEAR, 1) }
        assertEquals(expected.timeInMillis, nextReminderAt(start, 7, 0))
    }
}
