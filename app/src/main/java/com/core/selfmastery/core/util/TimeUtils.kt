package com.core.selfmastery.core.util

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object TimeUtils {
    private val isoDate: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val dayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    private val fullDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)

    fun todayIso(): String = LocalDate.now().format(isoDate)

    fun isoOf(date: LocalDate): String = date.format(isoDate)

    fun parseIso(value: String): LocalDate? = runCatching { LocalDate.parse(value, isoDate) }.getOrNull()

    fun startOfDayMillis(date: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()

    fun endOfDayMillis(date: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Long =
        date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

    fun nowMillis(): Long = System.currentTimeMillis()

    fun formatTime(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(timeFormatter)

    fun formatDay(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(dayFormatter)

    fun formatFullDate(date: LocalDate): String = date.format(fullDateFormatter)

    fun minutesOfDayToLabel(minutes: Int): String {
        val m = ((minutes % 1440) + 1440) % 1440
        return String.format(Locale.ENGLISH, "%02d:%02d", m / 60, m % 60)
    }

    fun greetingForNow(now: LocalDateTime = LocalDateTime.now()): String {
        val hour = now.hour
        return when {
            hour < 5 -> "Still awake"
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            hour < 22 -> "Good evening"
            else -> "Good night"
        }
    }

    fun dayName(date: LocalDate): String =
        date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)

    fun dayOfWeekLetter(date: LocalDate): String =
        date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH).uppercase(Locale.ENGLISH)

    fun isToday(date: LocalDate): Boolean = date == LocalDate.now()

    fun startOfWeek(date: LocalDate = LocalDate.now()): LocalDate =
        date.with(DayOfWeek.MONDAY)
}
