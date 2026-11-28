package com.core.selfmastery.core.data

import com.core.selfmastery.core.database.entity.UrgeEventEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Pure, unit-testable summaries of the urge journal. */
object UrgeAnalytics {

    data class Summary(
        val total: Int,
        val resisted: Int,
        val slips: Int,
        val resistedRate: Float,
        val averageIntensity: Float,
        val topTrigger: String?,
    )

    fun summary(events: List<UrgeEventEntity>): Summary {
        if (events.isEmpty()) return Summary(0, 0, 0, 0f, 0f, null)
        val resisted = events.count { it.resisted }
        val top = events
            .filter { it.trigger.isNotBlank() }
            .groupingBy { it.trigger.lowercase() }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
        return Summary(
            total = events.size,
            resisted = resisted,
            slips = events.size - resisted,
            resistedRate = resisted.toFloat() / events.size,
            averageIntensity = events.map { it.intensity }.average().toFloat(),
            topTrigger = top,
        )
    }

    /** Counts per day for the last [days] days, oldest first. */
    fun byDay(events: List<UrgeEventEntity>, days: Int = 14, zone: ZoneId = ZoneId.systemDefault()): List<Int> {
        val today = LocalDate.now(zone)
        val counts = events.groupingBy {
            Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate()
        }.eachCount()
        return (days - 1 downTo 0).map { offset -> counts[today.minusDays(offset.toLong())] ?: 0 }
    }

    /** Four-hour buckets, 0..5, to reveal late-night patterns. */
    fun byTimeBucket(events: List<UrgeEventEntity>, zone: ZoneId = ZoneId.systemDefault()): List<Int> {
        val buckets = IntArray(6)
        events.forEach { event ->
            val hour = Instant.ofEpochMilli(event.timestamp).atZone(zone).hour
            buckets[(hour / 4).coerceIn(0, 5)]++
        }
        return buckets.toList()
    }

    fun byTrigger(events: List<UrgeEventEntity>, limit: Int = 4): List<Pair<String, Int>> =
        events.filter { it.trigger.isNotBlank() }
            .groupingBy { it.trigger.trim() }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key to it.value }

    /**
     * Consecutive days with no slip, counting back from today, bounded by the
     * first logged event. With no data this is 0, not a fake 10-year streak.
     */
    fun cleanDays(events: List<UrgeEventEntity>, zone: ZoneId = ZoneId.systemDefault()): Int {
        if (events.isEmpty()) return 0
        val slipDays = events.filter { !it.resisted }
            .map { Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() }
            .toSet()
        val firstDay = events.minOf { Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() }
        var cursor = LocalDate.now(zone)
        var days = 0
        while (!slipDays.contains(cursor) && !cursor.isBefore(firstDay)) {
            days++
            cursor = cursor.minusDays(1)
        }
        return days
    }
}
