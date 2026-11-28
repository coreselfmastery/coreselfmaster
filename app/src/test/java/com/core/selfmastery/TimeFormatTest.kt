package com.core.selfmastery

import com.core.selfmastery.core.util.TimeUtils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {

    @After
    fun restoreDefault() {
        TimeUtils.use24Hour = false
    }

    @Test
    fun `twelve hour clock labels midnight and noon correctly`() {
        TimeUtils.use24Hour = false
        assertEquals("12:00 AM", TimeUtils.formatHourMinute(0, 0))
        assertEquals("12:00 PM", TimeUtils.formatHourMinute(12, 0))
        assertEquals("7:05 AM", TimeUtils.formatHourMinute(7, 5))
        assertEquals("9:30 PM", TimeUtils.formatHourMinute(21, 30))
    }

    @Test
    fun `twenty four hour clock keeps leading zeros`() {
        TimeUtils.use24Hour = true
        assertEquals("00:00", TimeUtils.formatHourMinute(0, 0))
        assertEquals("07:05", TimeUtils.formatHourMinute(7, 5))
        assertEquals("21:30", TimeUtils.formatHourMinute(21, 30))
    }

    @Test
    fun `minute of day labels follow clock preference`() {
        TimeUtils.use24Hour = false
        assertEquals("5:30 PM", TimeUtils.minutesOfDayToLabel(17 * 60 + 30))
        TimeUtils.use24Hour = true
        assertEquals("17:30", TimeUtils.minutesOfDayToLabel(17 * 60 + 30))
    }
}
