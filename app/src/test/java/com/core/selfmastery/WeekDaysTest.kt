package com.core.selfmastery

import com.core.selfmastery.core.util.WeekDays
import java.time.DayOfWeek
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeekDaysTest {

    private val monday = LocalDateTime.of(2026, 3, 23, 10, 0) // a Monday

    @Test
    fun `labels describe common masks`() {
        assertEquals("Once", WeekDays.label(0))
        assertEquals("Every day", WeekDays.label(WeekDays.EVERY_DAY))
        assertEquals("Weekdays", WeekDays.label(WeekDays.WEEKDAYS))
        assertEquals("Weekends", WeekDays.label(WeekDays.WEEKEND))
        assertEquals("Mon, Wed", WeekDays.label(WeekDays.MON or WeekDays.WED))
    }

    @Test
    fun `contains matches the right day`() {
        assertTrue(WeekDays.contains(WeekDays.WEEKDAYS, DayOfWeek.FRIDAY))
        assertFalse(WeekDays.contains(WeekDays.WEEKDAYS, DayOfWeek.SUNDAY))
        assertTrue(WeekDays.contains(WeekDays.WEEKEND, DayOfWeek.SUNDAY))
    }

    @Test
    fun `one-time mask fires today when still ahead`() {
        val next = WeekDays.nextOccurrence(monday, 18 * 60, 0)
        assertEquals(LocalDateTime.of(2026, 3, 23, 18, 0), next)
    }

    @Test
    fun `one-time mask rolls to tomorrow when time passed`() {
        val late = LocalDateTime.of(2026, 3, 23, 20, 0)
        val next = WeekDays.nextOccurrence(late, 18 * 60, 0)
        assertEquals(LocalDateTime.of(2026, 3, 24, 18, 0), next)
    }

    @Test
    fun `weekly schedule skips non-selected days`() {
        // Monday 10:00, alarm Mon/Wed/Fri at 09:00 -> today passed, next is Wednesday.
        val next = WeekDays.nextOccurrence(monday, 9 * 60, WeekDays.MON or WeekDays.WED or WeekDays.FRI)
        assertEquals(LocalDateTime.of(2026, 3, 25, 9, 0), next)
    }

    @Test
    fun `daily schedule fires tomorrow at the same time after passing`() {
        val tuesdayEvening = LocalDateTime.of(2026, 3, 24, 21, 30)
        val next = WeekDays.nextOccurrence(tuesdayEvening, 21 * 60 + 30, WeekDays.EVERY_DAY)
        assertEquals(LocalDateTime.of(2026, 3, 25, 21, 30), next)
    }

    @Test
    fun `exact current minute moves to the next matching day`() {
        val atBoundary = LocalDateTime.of(2026, 3, 23, 9, 0)
        val next = WeekDays.nextOccurrence(atBoundary, 9 * 60, WeekDays.EVERY_DAY)
        assertEquals(LocalDateTime.of(2026, 3, 24, 9, 0), next)
    }

    @Test
    fun `weekend-only schedule from monday lands on saturday`() {
        val next = WeekDays.nextOccurrence(monday, 8 * 60, WeekDays.WEEKEND)
        assertEquals(LocalDateTime.of(2026, 3, 28, 8, 0), next)
    }

    @Test
    fun `occurrencesIn counts selected days`() {
        // From Monday, next 7 days contain 5 weekdays.
        assertEquals(5, WeekDays.occurrencesIn(monday, WeekDays.WEEKDAYS, 7))
        assertEquals(2, WeekDays.occurrencesIn(monday, WeekDays.WEEKEND, 7))
        assertEquals(0, WeekDays.occurrencesIn(monday, 0, 7))
    }
}
