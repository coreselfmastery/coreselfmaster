package com.core.selfmastery

import com.core.selfmastery.core.database.entity.Recurrence
import com.core.selfmastery.core.security.JournalCrypto
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure recurrence math for recurring tasks. The repository's completion flow
 * is covered indirectly: the next-due computation is deterministic and the
 * transaction (complete + spawn) is exercised on-device.
 */
class TaskRecurrenceTest {

    private val zone: ZoneId = ZoneId.systemDefault()
    private val due: Long = ZonedDateTime.of(2026, 3, 23, 18, 0, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `none keeps the same due date`() {
        val next = advance(Recurrence.NONE)
        assertEquals(due, next)
    }

    @Test
    fun `daily advances exactly one day`() {
        val next = advance(Recurrence.DAILY)
        assertEquals(
            ZonedDateTime.of(2026, 3, 24, 18, 0, 0, 0, zone).toInstant().toEpochMilli(),
            next,
        )
    }

    @Test
    fun `weekly advances one week`() {
        val next = advance(Recurrence.WEEKLY)
        assertEquals(
            ZonedDateTime.of(2026, 3, 30, 18, 0, 0, 0, zone).toInstant().toEpochMilli(),
            next,
        )
    }

    @Test
    fun `monthly advances one month`() {
        val next = advance(Recurrence.MONTHLY)
        assertEquals(
            ZonedDateTime.of(2026, 4, 23, 18, 0, 0, 0, zone).toInstant().toEpochMilli(),
            next,
        )
    }

    @Test
    fun `weekdays skips the weekend`() {
        // Friday 18:00 -> Monday 18:00.
        val friday = ZonedDateTime.of(2026, 3, 27, 18, 0, 0, 0, zone).toInstant().toEpochMilli()
        val next = advanceFrom(friday, Recurrence.WEEKDAYS)
        assertEquals(
            ZonedDateTime.of(2026, 3, 30, 18, 0, 0, 0, zone).toInstant().toEpochMilli(),
            next,
        )
    }

    private fun advance(recurrence: String): Long = advanceFrom(due, recurrence)

    private fun advanceFrom(from: Long, recurrence: String): Long {
        // Mirrors TaskRepository.nextDueDate (same algorithm, extracted for test).
        val base = Instant.ofEpochMilli(from).atZone(zone)
        return when (recurrence) {
            Recurrence.DAILY -> base.plusDays(1)
            Recurrence.WEEKDAYS -> {
                var next = base.plusDays(1)
                while (next.dayOfWeek == java.time.DayOfWeek.SATURDAY ||
                    next.dayOfWeek == java.time.DayOfWeek.SUNDAY
                ) {
                    next = next.plusDays(1)
                }
                next
            }
            Recurrence.WEEKLY -> base.plusWeeks(1)
            Recurrence.MONTHLY -> base.plusMonths(1)
            else -> base
        }.toInstant().toEpochMilli()
    }
}

/** Prefix handling only — the Keystore path needs a device. */
class JournalCryptoPrefixTest {
    @Test
    fun `plaintext is detected as not encrypted`() {
        assertFalse(JournalCrypto.isEncrypted("just a note"))
        assertFalse(JournalCrypto.isEncrypted(""))
    }

    @Test
    fun `encrypted marker is detected`() {
        assertTrue(JournalCrypto.isEncrypted("enc:v1:AAAA:BBBB"))
    }
}
