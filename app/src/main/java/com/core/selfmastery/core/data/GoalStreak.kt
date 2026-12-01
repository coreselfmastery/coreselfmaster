package com.core.selfmastery.core.data

import java.time.LocalDate

/**
 * Pure streak math for goals — including the MAKE-UP DAY rule the owner
 * designed: if you break a streak of 3+ days, the very next day becomes a
 * MANDATORY MAKE-UP day at DOUBLE the target. Complete it and the streak
 * continues from where it stood; miss the make-up day and the streak resets
 * to zero. No excuses, no loopholes.
 *
 * Pure Kotlin: fully unit-testable.
 */
object GoalStreak {

    /** Consecutive days with [dailyTotals] >= target, counting back from [end] (inclusive). */
    private fun countBack(dailyTotals: Map<String, Int>, target: Int, end: LocalDate): Int {
        var day = end
        var count = 0
        while ((dailyTotals[day.toString()] ?: 0) >= target) {
            count++
            day = day.minusDays(1)
        }
        return count
    }

    /** A make-up day is due when yesterday was missed and 3+ days stood before it. */
    fun makeUpDue(dailyTotals: Map<String, Int>, target: Int, today: LocalDate): Boolean {
        val yesterday = today.minusDays(1)
        if ((dailyTotals[yesterday.toString()] ?: 0) >= target) return false
        return countBack(dailyTotals, target, today.minusDays(2)) >= 3
    }

    /** Today's required amount: double on a make-up day. */
    fun requiredToday(target: Int, makeUp: Boolean): Int = if (makeUp) target * 2 else target

    data class Status(
        val streak: Int,
        val makeUpDay: Boolean,
        val requiredToday: Int,
        val doneToday: Int,
        val targetTodayMet: Boolean,
    )

    /** Full streak status for one goal. */
    fun status(dailyTotals: Map<String, Int>, target: Int, today: LocalDate): Status {
        val makeUp = makeUpDue(dailyTotals, target, today)
        val required = requiredToday(target, makeUp)
        val doneToday = dailyTotals[today.toString()] ?: 0
        val met = doneToday >= required

        val streak = when {
            // Make-up day won: the missed day is forgiven, the chain continues (+1 for today).
            makeUp && met -> countBack(dailyTotals, target, today.minusDays(2)) + 1
            // Make-up day still open: the old streak is what is at stake right now.
            makeUp -> countBack(dailyTotals, target, today.minusDays(2))
            met -> countBack(dailyTotals, target, today.minusDays(1)) + 1
            else -> countBack(dailyTotals, target, today.minusDays(1))
        }
        return Status(streak, makeUp, required, doneToday, met)
    }

    /** One-line human summary for cards and the daily goals notification. */
    fun dayBand(status: Status): String = when {
        status.makeUpDay && status.targetTodayMet -> "Make-up complete — streak protected. Strong."
        status.makeUpDay -> "MAKE-UP DAY: ${status.requiredToday} required (double target). Complete it or the streak resets."
        status.targetTodayMet -> "Target met today."
        else -> "${status.doneToday}/${status.requiredToday} today."
    }
}
