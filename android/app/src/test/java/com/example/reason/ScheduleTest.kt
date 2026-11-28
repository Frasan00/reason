package com.example.reason

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ScheduleTest {
    @Test
    fun `every day allows every weekday`() {
        for (day in 1..7) {
            assertTrue(Schedule.allows(Schedule.EVERY_DAY, day))
        }
    }

    @Test
    fun `weekdays skip the weekend`() {
        val weekdays = 0b0011111 // Monday to Friday
        assertTrue(Schedule.allows(weekdays, Calendar.MONDAY))
        assertTrue(Schedule.allows(weekdays, Calendar.FRIDAY))
        assertFalse(Schedule.allows(weekdays, Calendar.SATURDAY))
        assertFalse(Schedule.allows(weekdays, Calendar.SUNDAY))
    }

    @Test
    fun `a weekend schedule skips a wednesday`() {
        val weekend = 0b1100000
        assertFalse(Schedule.allows(weekend, Calendar.WEDNESDAY))
        assertTrue(Schedule.allows(weekend, Calendar.SATURDAY))
        assertTrue(Schedule.allows(weekend, Calendar.SUNDAY))
    }

    @Test
    fun `an empty schedule never runs`() {
        for (day in 1..7) {
            assertFalse(Schedule.allows(0, day))
        }
    }
}
