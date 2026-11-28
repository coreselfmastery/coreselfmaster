package com.core.selfmastery.core.data

import com.core.selfmastery.core.database.entity.DisciplineEntry
import java.time.LocalDate

/**
 * Pure, unit-testable statistics engine for the discipline journey.
 *
 * Rules:
 *  - A day counts toward the streak when an entry exists, it was checked in and not a relapse.
 *  - Today does not break the streak until the day is over (an unchecked "today" is neutral).
 *  - A relapse today resets the active streak to 0; history is preserved.
 */
object DisciplineStats {

    val MILESTONES = listOf(7, 14, 21, 30, 60, 90, 180, 365)

    data class Dashboard(
        val currentStreak: Int,
        val bestStreak: Int,
        val totalDays: Int,
        val checkedInToday: Boolean,
        val relapsedToday: Boolean,
        val urgesResistedTotal: Int,
        val nextMilestone: Int,
    )

    fun compute(entries: List<DisciplineEntry>, today: LocalDate): Dashboard {
        val byDate = entries.associateBy { it.date }
        val todayKey = today.toString()
        val todayEntry = byDate[todayKey]

        val currentStreak = currentStreak(byDate, today)
        val bestStreak = bestStreak(entries)
        val totalDays = entries.count { it.checkedIn && !it.relapsed }
        val urges = entries.sumOf { it.urgesResisted }
        val nextMilestone = MILESTONES.firstOrNull { it > currentStreak } ?: (currentStreak + 365)

        return Dashboard(
            currentStreak = currentStreak,
            bestStreak = maxOf(bestStreak, currentStreak),
            totalDays = totalDays,
            checkedInToday = todayEntry?.checkedIn == true && !todayEntry.relapsed,
            relapsedToday = todayEntry?.relapsed == true,
            urgesResistedTotal = urges,
            nextMilestone = nextMilestone,
        )
    }

    private fun isGoodDay(entry: DisciplineEntry?): Boolean =
        entry != null && entry.checkedIn && !entry.relapsed

    private fun currentStreak(byDate: Map<String, DisciplineEntry>, today: LocalDate): Int {
        val todayEntry = byDate[today.toString()]
        if (todayEntry?.relapsed == true) return 0

        var cursor = if (todayEntry != null && isGoodDay(todayEntry)) today else today.minusDays(1)
        var streak = 0
        while (isGoodDay(byDate[cursor.toString()])) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    private fun bestStreak(entries: List<DisciplineEntry>): Int {
        val goodDates = entries
            .filter { isGoodDay(it) }
            .mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
            .sorted()
        if (goodDates.isEmpty()) return 0

        var best = 1
        var run = 1
        for (i in 1 until goodDates.size) {
            run = if (goodDates[i] == goodDates[i - 1].plusDays(1)) run + 1 else 1
            if (run > best) best = run
        }
        return best
    }

    fun milestoneProgress(currentStreak: Int, milestone: Int): Float =
        (currentStreak.toFloat() / milestone.toFloat()).coerceIn(0f, 1f)
}
