package com.core.selfmastery

import com.core.selfmastery.core.alarm.ReminderPlanner
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderPlannerTest {

    private val now: LocalDateTime = LocalDateTime.of(2026, 3, 20, 14, 0)

    @Test
    fun `daily alarm later today is scheduled today`() {
        val next = ReminderPlanner.nextDailyOccurrence(now, 16 * 60)
        assertEquals(LocalDateTime.of(2026, 3, 20, 16, 0), next)
    }

    @Test
    fun `daily alarm earlier today rolls to tomorrow`() {
        val next = ReminderPlanner.nextDailyOccurrence(now, 7 * 60)
        assertEquals(LocalDateTime.of(2026, 3, 21, 7, 0), next)
    }

    @Test
    fun `daily alarm at the exact current minute rolls to tomorrow`() {
        val atBoundary = LocalDateTime.of(2026, 3, 20, 14, 0)
        val next = ReminderPlanner.nextDailyOccurrence(atBoundary, 14 * 60)
        assertEquals(LocalDateTime.of(2026, 3, 21, 14, 0), next)
    }

    @Test
    fun `water reminder before window opens fires at window open`() {
        val morning = LocalDateTime.of(2026, 3, 20, 6, 30)
        val next = ReminderPlanner.nextWaterReminder(morning, startMin = 8 * 60, endMin = 22 * 60, intervalMin = 90)
        assertEquals(LocalDateTime.of(2026, 3, 20, 8, 0), next)
    }

    @Test
    fun `water reminder inside window fires after interval`() {
        val next = ReminderPlanner.nextWaterReminder(now, startMin = 8 * 60, endMin = 22 * 60, intervalMin = 90)
        assertEquals(LocalDateTime.of(2026, 3, 20, 15, 30), next)
    }

    @Test
    fun `water reminder near window close jumps to tomorrow`() {
        val late = LocalDateTime.of(2026, 3, 20, 21, 30)
        val next = ReminderPlanner.nextWaterReminder(late, startMin = 8 * 60, endMin = 22 * 60, intervalMin = 90)
        assertEquals(LocalDateTime.of(2026, 3, 21, 8, 0), next)
    }

    @Test
    fun `water reminder after window closes rolls to tomorrow open`() {
        val night = LocalDateTime.of(2026, 3, 20, 23, 0)
        val next = ReminderPlanner.nextWaterReminder(night, startMin = 8 * 60, endMin = 22 * 60, intervalMin = 90)
        assertEquals(LocalDateTime.of(2026, 3, 21, 8, 0), next)
    }

    @Test
    fun `degenerate window falls back to daily at start`() {
        val next = ReminderPlanner.nextWaterReminder(now, startMin = 22 * 60, endMin = 8 * 60, intervalMin = 90)
        // start (22:00) is still ahead of now (14:00), so the daily occurrence is today.
        assertEquals(LocalDateTime.of(2026, 3, 20, 22, 0), next)
    }

    @Test
    fun `degenerate window with start already past rolls to tomorrow`() {
        val lateEvening = LocalDateTime.of(2026, 3, 20, 23, 0)
        val next = ReminderPlanner.nextWaterReminder(lateEvening, startMin = 22 * 60, endMin = 8 * 60, intervalMin = 90)
        // 22:00 already passed today — must not schedule an alarm in the past.
        assertEquals(LocalDateTime.of(2026, 3, 21, 22, 0), next)
        assertTrue(next.isAfter(lateEvening))
    }

    @Test
    fun `bedtime wind-down leads bedtime by lead minutes`() {
        val next = ReminderPlanner.nextBedtimeReminder(now, bedtimeMin = 23 * 60, leadMin = 30)
        assertEquals(LocalDateTime.of(2026, 3, 20, 22, 30), next)
    }

    @Test
    fun `wind-down crossing midnight stays consistent`() {
        val evening = LocalDateTime.of(2026, 3, 20, 23, 50)
        val next = ReminderPlanner.nextBedtimeReminder(evening, bedtimeMin = 0, leadMin = 30)
        // Bedtime 00:00 minus 30 min = 23:30 — the next occurrence from 23:50 is tomorrow's 23:30.
        assertEquals(LocalDateTime.of(2026, 3, 21, 23, 30), next)
        assertTrue(next.isAfter(evening))
    }
}
