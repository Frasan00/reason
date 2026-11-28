package com.example.reason

import java.util.Calendar

/** Which weekdays the car start may run on, Monday in bit 0. */
object Schedule {
    const val EVERY_DAY = 0x7F

    fun allows(days: Int, calendarDayOfWeek: Int): Boolean {
        // Calendar runs Sunday = 1 .. Saturday = 7.
        val index = when (calendarDayOfWeek) {
            Calendar.SUNDAY -> 6
            else -> calendarDayOfWeek - Calendar.MONDAY
        }
        return days and (1 shl index) != 0
    }

    fun today(): Int = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
}
