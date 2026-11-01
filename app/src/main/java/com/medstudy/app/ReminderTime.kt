package com.medstudy.app

import java.util.Calendar

/** Computes the next local wall-clock reminder, including the next-day boundary. */
fun nextReminderAt(now: Calendar, hour: Int, minute: Int): Long = (now.clone() as Calendar).apply {
    set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
    set(Calendar.MINUTE, minute.coerceIn(0, 59))
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
    if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
}.timeInMillis
