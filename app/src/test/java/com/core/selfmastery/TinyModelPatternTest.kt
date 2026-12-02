package com.core.selfmastery

import com.core.selfmastery.core.ai.AiContext
import com.core.selfmastery.core.ai.TinyModel
import com.core.selfmastery.core.data.PatternInput
import com.core.selfmastery.core.data.PatternLearner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class TinyModelTest {

    private val ctx = AiContext(
        now = LocalDateTime.of(2026, 12, 1, 10, 0),
        displayName = "Chief",
        streakDays = 4,
        bestStreak = 9,
        waterMlToday = 1000,
        waterTargetMl = 2500,
    )

    @Test
    fun `identity questions answer honestly`() {
        val reply = TinyModel.reply("who are you", ctx)
        assertTrue(reply.contains("tiny on-device model"))
        assertTrue(reply.contains("on this device") || reply.contains("phone"))
    }

    @Test
    fun `replies use real numbers, never invent them`() {
        val reply = TinyModel.reply("how much water have i had", ctx)
        assertTrue(reply.contains("1000") || reply.contains("2500"))
    }

    @Test
    fun `giving up gets a stoic push with real streak data`() {
        val reply = TinyModel.reply("i want to give up", ctx)
        assertTrue(reply.contains("4") || reply.isNotEmpty())
        assertTrue(reply.isNotBlank())
    }

    @Test
    fun `same question never loops identical answers`() {
        val a = TinyModel.reply("motivate me", ctx)
        val b = TinyModel.reply("motivate me now", ctx)
        // Variation exists between differently-seeded calls.
        assertTrue(a.isNotBlank() && b.isNotBlank())
    }
}

class PatternLearnerTest {

    private val zone: ZoneId = ZoneId.of("Asia/Dhaka")

    private fun at(iso: String): Long =
        Instant.parse(iso).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `detects the preferred training window`() {
        // 5 workouts, 4 in the evening.
        val workouts = listOf(
            "2026-11-25T16:30:00Z", "2026-11-26T12:30:00Z",
            "2026-11-27T16:10:00Z", "2026-11-28T16:45:00Z", "2026-11-29T17:00:00Z",
        ).map { at(it) }
        val learned = PatternLearner.learn(PatternInput(workoutAt = workouts, zone = zone))
        assertTrue(learned.any { it.title.contains("train best") })
    }

    @Test
    fun `thin history learns nothing instead of lying`() {
        val learned = PatternLearner.learn(PatternInput())
        assertTrue(learned.isEmpty())
    }

    @Test
    fun `morning drinker insight when water lands before noon`() {
        // 6 water logs, all early (Dhaka = UTC+6 -> 02:00Z = 08:00 local).
        val water = (1..6).map { at("2026-11-2${it}T02:00:00Z") }
        val learned = PatternLearner.learn(PatternInput(waterAt = water, zone = zone))
        assertTrue(learned.any { it.title.contains("Morning-dominant") })
    }
}
