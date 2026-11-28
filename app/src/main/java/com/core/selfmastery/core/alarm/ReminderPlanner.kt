package com.core.selfmastery.core.alarm

import java.time.LocalDateTime

/**
 * Pure, unit-testable reminder scheduling math.
 * All times are "minutes of day" (0..1439).
 */
object ReminderPlanner {

    /** Next occurrence of a daily alarm at [minuteOfDay]. */
    fun nextDailyOccurrence(now: LocalDateTime, minuteOfDay: Int): LocalDateTime {
        val today = now.toLocalDate().atStartOfDay().plusMinutes(((minuteOfDay % 1440) + 1440).toLong() % 1440)
        return if (today.isAfter(now)) today else today.plusDays(1)
    }

    /**
     * Next water reminder inside the waking window [startMin, endMin].
     * - before the window opens today -> window opens today
     * - inside the window -> now + interval, clamped so it never fires after the window closes
     * - after the window closed -> window opens tomorrow
     */
    fun nextWaterReminder(
        now: LocalDateTime,
        startMin: Int,
        endMin: Int,
        intervalMin: Int,
    ): LocalDateTime {
        val start = ((startMin % 1440) + 1440) % 1440
        val end = ((endMin % 1440) + 1440) % 1440
        val nowMin = now.hour * 60 + now.minute
        val opensToday = now.toLocalDate().atStartOfDay().plusMinutes(start.toLong())
        val closesToday = now.toLocalDate().atStartOfDay().plusMinutes(end.toLong())

        return when {
            // Degenerate window (end <= start): fire once per day at start, using the
            // standard daily logic so a start time already past today rolls to tomorrow
            // instead of scheduling an alarm in the past.
            end <= start -> nextDailyOccurrence(now, start)
            nowMin < start -> opensToday
            nowMin >= end -> opensToday.plusDays(1)
            else -> {
                val candidate = now.plusMinutes(intervalMin.toLong())
                if (candidate.isBefore(closesToday)) candidate else opensToday.plusDays(1)
            }
        }
    }

    /** Bedtime wind-down fires [leadMin] before bedtime. */
    fun nextBedtimeReminder(now: LocalDateTime, bedtimeMin: Int, leadMin: Int): LocalDateTime =
        nextDailyOccurrence(now, bedtimeMin - leadMin)
}
