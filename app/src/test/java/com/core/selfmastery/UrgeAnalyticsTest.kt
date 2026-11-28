package com.core.selfmastery

import com.core.selfmastery.core.data.UrgeAnalytics
import com.core.selfmastery.core.database.entity.UrgeEventEntity
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrgeAnalyticsTest {

    private val zone = ZoneId.of("UTC")

    private fun event(
        daysAgo: Long,
        hour: Int = 12,
        trigger: String = "",
        resisted: Boolean = true,
        intensity: Int = 3,
    ) = UrgeEventEntity(
        timestamp = LocalDate.now(zone)
            .minusDays(daysAgo)
            .atTime(hour, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli(),
        intensity = intensity,
        trigger = trigger,
        resisted = resisted,
    )

    @Test
    fun emptyJournalHasNoInventedNumbers() {
        val summary = UrgeAnalytics.summary(emptyList())
        assertEquals(0, summary.total)
        assertEquals(0f, summary.resistedRate, 0.0001f)
        assertNull(summary.topTrigger)
        assertEquals(0, UrgeAnalytics.cleanDays(emptyList(), zone))
    }

    @Test
    fun summaryCountsResistanceAndMostCommonTrigger() {
        val events = listOf(
            event(0, trigger = "Stress"),
            event(1, trigger = "stress"),
            event(2, trigger = "Boredom", resisted = false),
        )
        val summary = UrgeAnalytics.summary(events)
        assertEquals(3, summary.total)
        assertEquals(2, summary.resisted)
        assertEquals(1, summary.slips)
        assertEquals(2f / 3f, summary.resistedRate, 0.0001f)
        assertEquals("stress", summary.topTrigger)
    }

    @Test
    fun byDayIsOldestFirstAndFourteenDaysLong() {
        val events = listOf(
            event(0, hour = 8),
            event(0, hour = 22),
            event(13, hour = 9),
        )
        val days = UrgeAnalytics.byDay(events, days = 14, zone = zone)
        assertEquals(14, days.size)
        assertEquals(1, days.first())
        assertEquals(2, days.last())
        assertEquals(3, days.sum())
    }

    @Test
    fun timeBucketsRevealLateNightPatterns() {
        val events = listOf(
            event(0, hour = 2),
            event(0, hour = 23),
            event(1, hour = 14),
        )
        val buckets = UrgeAnalytics.byTimeBucket(events, zone)
        assertEquals(listOf(1, 0, 0, 1, 0, 1), buckets)
    }

    @Test
    fun cleanDaysStopsAtTheLatestSlip() {
        val events = listOf(
            event(0, resisted = true),
            event(1, resisted = true),
            event(2, resisted = true),
            event(3, resisted = false),
        )
        assertEquals(3, UrgeAnalytics.cleanDays(events, zone))
    }

    @Test
    fun aSlipTodayResetsCleanDaysToZero() {
        val events = listOf(event(0, resisted = false))
        assertEquals(0, UrgeAnalytics.cleanDays(events, zone))
    }
}
