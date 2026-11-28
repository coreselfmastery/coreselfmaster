package com.core.selfmastery.core.util

import java.time.DayOfWeek
import java.time.LocalDateTime

/**
 * Weekday bitmask used by alarms and reminders.
 * MON = 1, TUE = 2, WED = 4, THU = 8, FRI = 16, SAT = 32, SUN = 64.
 * Mask 0 means "one-time" (fires at its next occurrence, then disables itself).
 */
object WeekDays {
    const val MON = 1
    const val TUE = 2
    const val WED = 4
    const val THU = 8
    const val FRI = 16
    const val SAT = 32
    const val SUN = 64

    const val WEEKDAYS = MON or TUE or WED or THU or FRI
    const val WEEKEND = SAT or SUN
    const val EVERY_DAY = 127

    private val ORDER = listOf(MON, TUE, WED, THU, FRI, SAT, SUN)
    private val NAMES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    fun contains(mask: Int, day: DayOfWeek): Boolean = (mask and bitOf(day)) != 0

    fun bitOf(day: DayOfWeek): Int = when (day) {
        DayOfWeek.MONDAY -> MON
        DayOfWeek.TUESDAY -> TUE
        DayOfWeek.WEDNESDAY -> WED
        DayOfWeek.THURSDAY -> THU
        DayOfWeek.FRIDAY -> FRI
        DayOfWeek.SATURDAY -> SAT
        DayOfWeek.SUNDAY -> SUN
    }

    /** True when at least one day is selected. */
    fun isEmpty(mask: Int): Boolean = mask == 0

    /** Human label: "Mon, Wed, Fri" / "Every day" / "Weekdays" / "Weekends" / "Once". */
    fun label(mask: Int): String = when (mask) {
        0 -> "Once"
        EVERY_DAY -> "Every day"
        WEEKDAYS -> "Weekdays"
        WEEKEND -> "Weekends"
        else -> ORDER.indices.filter { (mask and ORDER[it]) != 0 }.joinToString(", ") { NAMES[it] }
    }

    /**
     * Next occurrence of a schedule at [minuteOfDay] on any of the [daysMask] days,
     * strictly after [now] (an alarm at the exact current minute goes to the next
     * matching day, mirroring ReminderPlanner semantics).
     */
    fun nextOccurrence(now: LocalDateTime, minuteOfDay: Int, daysMask: Int): LocalDateTime {
        val minute = ((minuteOfDay % 1440) + 1440) % 1440
        if (daysMask == 0) {
            // One-time: fire at the next occurrence of the time, today if still ahead.
            val today = now.toLocalDate().atStartOfDay().plusMinutes(minute.toLong())
            return if (today.isAfter(now)) today else today.plusDays(1)
        }
        var candidate = now.toLocalDate().atStartOfDay().plusMinutes(minute.toLong())
        repeat(8) { // at most one full week ahead
            if (candidate.isAfter(now) && contains(daysMask, candidate.dayOfWeek)) return candidate
            candidate = candidate.plusDays(1)
        }
        return candidate // unreachable for a non-zero mask
    }

    /** Upcoming occurrence count within the next [days] days (for tests and stats). */
    fun occurrencesIn(now: LocalDateTime, daysMask: Int, days: Int): Int {
        if (daysMask == 0 || days <= 0) return 0
        return (1..days).count { offset ->
            contains(daysMask, now.toLocalDate().plusDays(offset.toLong()).dayOfWeek)
        }
    }
}
