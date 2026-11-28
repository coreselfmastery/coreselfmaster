package com.core.selfmastery

import com.core.selfmastery.core.data.DisciplineSeasons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DisciplineSeasonsTest {

    @Test
    fun seasonBoundariesAreInclusive() {
        assertEquals("foundation", DisciplineSeasons.forStreak(0).id)
        assertEquals("foundation", DisciplineSeasons.forStreak(29).id)
        assertEquals("forge", DisciplineSeasons.forStreak(30).id)
        assertEquals("forge", DisciplineSeasons.forStreak(89).id)
        assertEquals("mastery", DisciplineSeasons.forStreak(90).id)
        assertEquals("sovereignty", DisciplineSeasons.forStreak(180).id)
        assertEquals("legend", DisciplineSeasons.forStreak(365).id)
        assertEquals("legend", DisciplineSeasons.forStreak(5_000).id)
    }

    @Test
    fun progressStaysInsideZeroToOne() {
        DisciplineSeasons.ALL.forEach { season ->
            val start = season.progress(season.startDay)
            val end = season.progress(season.endDay)
            assertTrue("$season start", start in 0f..1f)
            assertTrue("$season end", end in 0f..1f)
            assertTrue("$season increases", end >= start)
        }
        assertEquals(0f, DisciplineSeasons.progress(0), 0.0001f)
        assertEquals(1f, DisciplineSeasons.progress(29), 0.0001f)
    }

    @Test
    fun nextSeasonAndCountdown() {
        assertEquals("forge", DisciplineSeasons.next(10)?.id)
        assertEquals("mastery", DisciplineSeasons.next(60)?.id)
        assertNull(DisciplineSeasons.next(400))
        assertEquals(20, DisciplineSeasons.daysToNext(10))
        assertEquals(60, DisciplineSeasons.daysToNext(30))
    }

    @Test
    fun daysToNextIsNeverNegative() {
        DisciplineSeasons.ALL.forEach { season ->
            val next = DisciplineSeasons.next(season.endDay)
            if (next != null) {
                assertTrue(DisciplineSeasons.daysToNext(season.endDay)!! >= 0)
            }
        }
    }
}
