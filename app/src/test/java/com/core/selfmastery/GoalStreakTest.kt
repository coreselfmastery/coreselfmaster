package com.core.selfmastery

import com.core.selfmastery.core.data.GoalStreak
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The MAKE-UP DAY rule: miss a day of a 3+ day chain and the next day is a
 * mandatory double-target day. Complete it and the chain continues; miss it
 * and the streak resets.
 */
class GoalStreakTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 1)

    private fun days(vararg amounts: Int): Map<String, Int> {
        // amounts[i] is (today - (amounts.size - 1 - i)); last entry is yesterday.
        val base = today.minusDays(amounts.size.toLong())
        return amounts.mapIndexed { i, v -> base.plusDays(i.toLong()).toString() to v }.toMap()
    }

    @Test
    fun `no make-up when yesterday was completed`() {
        val totals = days(1, 1) // two days back + yesterday done
        assertFalse(GoalStreak.makeUpDue(totals, 1, today))
    }

    @Test
    fun `no make-up when the streak before the miss was under 3`() {
        val totals = days(1, 1, 0, 0) // 2 done days 3-4 days back, then a miss yesterday
        assertFalse(GoalStreak.makeUpDue(totals, 1, today))
    }

    @Test
    fun `make-up due when 3 days were done and yesterday was missed`() {
        val totals = days(1, 1, 1, 0) // 3 done days, then missed yesterday
        assertTrue(GoalStreak.makeUpDue(totals, 1, today))
        val status = GoalStreak.status(totals, 1, today)
        assertTrue(status.makeUpDay)
        assertEquals(2, status.requiredToday) // double target
        assertFalse(status.targetTodayMet)
    }

    @Test
    fun `completing the make-up keeps the chain alive`() {
        val totals = days(1, 1, 1, 0) + (today.toString() to 2) // make-up done today
        val status = GoalStreak.status(totals, 1, today)
        assertTrue(status.makeUpDay)
        assertTrue(status.targetTodayMet)
        assertEquals(4, status.streak) // 3 before the miss + today
    }

    @Test
    fun `missing the make-up resets the streak display to the old chain`() {
        val totals = days(1, 1, 1, 0) // make-up still open today
        val status = GoalStreak.status(totals, 1, today)
        assertTrue(status.makeUpDay)
        // The old 3-day chain is what is at stake while the day is still open.
        assertEquals(3, status.streak)
    }

    @Test
    fun `a fresh streak counts today when the target is met`() {
        val totals = mapOf(today.toString() to 5)
        val status = GoalStreak.status(totals, 5, today)
        assertEquals(1, status.streak)
        assertTrue(status.targetTodayMet)
        assertEquals(5, status.requiredToday)
    }

    @Test
    fun `band text mentions the double requirement on a make-up day`() {
        val totals = days(1, 1, 1, 0)
        val band = GoalStreak.dayBand(GoalStreak.status(totals, 1, today))
        assertTrue(band.contains("MAKE-UP DAY"))
        assertTrue(band.contains("2 required"))
    }
}
