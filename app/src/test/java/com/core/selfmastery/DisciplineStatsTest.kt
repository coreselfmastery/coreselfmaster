package com.core.selfmastery

import com.core.selfmastery.core.data.DisciplineStats
import com.core.selfmastery.core.database.entity.DisciplineEntry
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisciplineStatsTest {

    private val today: LocalDate = LocalDate.of(2026, 3, 20)

    private fun entry(date: LocalDate, checkedIn: Boolean = true, relapsed: Boolean = false) =
        DisciplineEntry(date = date.toString(), checkedIn = checkedIn, relapsed = relapsed)

    @Test
    fun `empty history yields zero streak and first milestone`() {
        val d = DisciplineStats.compute(emptyList(), today)
        assertEquals(0, d.currentStreak)
        assertEquals(0, d.bestStreak)
        assertEquals(0, d.totalDays)
        assertFalse(d.checkedInToday)
        assertEquals(7, d.nextMilestone)
    }

    @Test
    fun `consecutive checked days build a streak`() {
        val entries = (0..4L).map { offset -> entry(today.minusDays(offset)) }
        val d = DisciplineStats.compute(entries, today)
        assertEquals(5, d.currentStreak)
        assertEquals(5, d.bestStreak)
        assertTrue(d.checkedInToday)
    }

    @Test
    fun `unchecked today does not break the streak`() {
        // Yesterday and before are committed; today has no entry yet.
        val entries = (1..3L).map { offset -> entry(today.minusDays(offset)) }
        val d = DisciplineStats.compute(entries, today)
        assertEquals(3, d.currentStreak)
        assertFalse(d.checkedInToday)
    }

    @Test
    fun `relapse today resets streak to zero`() {
        val entries = (1..3L).map { offset -> entry(today.minusDays(offset)) } +
            DisciplineEntry(date = today.toString(), checkedIn = false, relapsed = true)
        val d = DisciplineStats.compute(entries, today)
        assertEquals(0, d.currentStreak)
        assertTrue(d.relapsedToday)
        // Best streak still remembers the run before the reset.
        assertEquals(3, d.bestStreak)
    }

    @Test
    fun `best streak spans gaps`() {
        val run1 = (10..14L).map { entry(today.minusDays(it)) } // 5-day run long ago
        val run2 = (1..2L).map { entry(today.minusDays(it)) } // 2-day recent run
        val d = DisciplineStats.compute(run1 + run2, today)
        assertEquals(5, d.bestStreak)
        assertEquals(2, d.currentStreak)
    }

    @Test
    fun `milestone progress clamps between 0 and 1`() {
        assertEquals(0.5f, DisciplineStats.milestoneProgress(7, 14), 0.001f)
        assertEquals(1f, DisciplineStats.milestoneProgress(30, 30), 0.001f)
        assertEquals(1f, DisciplineStats.milestoneProgress(90, 30), 0.001f)
        assertEquals(0f, DisciplineStats.milestoneProgress(0, 7), 0.001f)
    }

    @Test
    fun `urges resisted total sums across days`() {
        val entries = listOf(
            entry(today).copy(urgesResisted = 2),
            entry(today.minusDays(1)).copy(urgesResisted = 3),
        )
        val d = DisciplineStats.compute(entries, today)
        assertEquals(5, d.urgesResistedTotal)
    }

    @Test
    fun `milestones list is ascending`() {
        assertEquals(DisciplineStats.MILESTONES, DisciplineStats.MILESTONES.sorted())
    }
}
