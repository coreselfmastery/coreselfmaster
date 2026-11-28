package com.core.selfmastery

import com.core.selfmastery.core.database.entity.AlarmEntity
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.util.WeekDays
import com.core.selfmastery.core.widget.WidgetSnapshot
import com.core.selfmastery.core.widget.mapNextAlarm
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * Pure tests for the widget snapshot logic — the same math the home-screen
 * "Next alarm" widget and the dashboard "Up next" card rely on.
 */
class WidgetNextAlarmTest {

    @Before
    fun use24HourClock() {
        TimeUtils.use24Hour = true
    }

    @After
    fun restoreDefaultClock() {
        TimeUtils.use24Hour = false
    }

    private fun alarm(
        id: Long,
        hour: Int,
        minute: Int,
        daysMask: Int = WeekDays.EVERY_DAY,
        label: String = "Alarm",
    ) = AlarmEntity(id = id, label = label, hour = hour, minute = minute, daysMask = daysMask)

    @Test
    fun `empty alarm list yields null`() {
        assertNull(emptyList<AlarmEntity>().mapNextAlarm())
    }

    @Test
    fun `earliest of two alarms wins`() {
        // Monday 2024-06-03, 06:00 — the 07:15 alarm is still ahead today.
        val now = LocalDateTime.of(2024, 6, 3, 6, 0)
        val alarms = listOf(
            alarm(1, 18, 30, label = "Evening"),
            alarm(2, 7, 15, label = "Morning"),
        )
        val next = alarms.mapNextAlarm(now)!!
        assertEquals("07:15", next.timeLabel)
        assertEquals("Morning", next.label)
    }

    @Test
    fun `alarm already past today rolls to tomorrow`() {
        // 10:00 on Monday: 07:15 already fired, so the evening alarm is next.
        val now = LocalDateTime.of(2024, 6, 3, 10, 0)
        val alarms = listOf(
            alarm(1, 18, 30, label = "Evening"),
            alarm(2, 7, 15, label = "Morning"),
        )
        val next = alarms.mapNextAlarm(now)!!
        assertEquals("18:30", next.timeLabel)
        assertEquals("Evening", next.label)
    }

    @Test
    fun `one-time alarm is labelled Once`() {
        val now = LocalDateTime.of(2024, 6, 3, 10, 0)
        val next = listOf(alarm(1, 9, 0, daysMask = 0, label = "One-off")).mapNextAlarm(now)!!
        assertEquals("Once", next.dayLabel)
        // Already past 09:00 today -> fires tomorrow, but label stays "Once".
        assertEquals("09:00", next.timeLabel)
    }

    @Test
    fun `weekdays mask produces weekday label`() {
        val now = LocalDateTime.of(2024, 6, 1, 8, 0) // Saturday
        val next = listOf(alarm(1, 6, 30, daysMask = WeekDays.WEEKDAYS)).mapNextAlarm(now)!!
        assertEquals("Weekdays", next.dayLabel)
        // Next weekday occurrence from Saturday is Monday.
        assertEquals("06:30", next.timeLabel)
    }

    @Test
    fun `snapshot defaults are honest`() {
        // A fresh snapshot has no alarm and empty tasks — never fake data.
        val snapshot = WidgetSnapshot()
        assertNull(snapshot.nextAlarm)
        assertEquals(0, snapshot.tasks.size)
        assertEquals(0, snapshot.streakDays)
        assertEquals(false, snapshot.checkedInToday)
    }
}
