package com.core.selfmastery

import com.core.selfmastery.feature.breathing.BreathPhase
import com.core.selfmastery.feature.breathing.BreathPatterns
import com.core.selfmastery.feature.breathing.BreathingSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BreathingEngineTest {

    @Test
    fun `box pattern has symmetric cycle`() {
        val p = BreathPatterns.BOX
        assertEquals(4, p.inhale)
        assertEquals(4, p.holdIn)
        assertEquals(4, p.exhale)
        assertEquals(4, p.holdOut)
        assertEquals(16, p.cycleSeconds)
    }

    @Test
    fun `full cycle passes through all four phases`() {
        val session = BreathingSession(BreathPatterns.BOX)
        val seen = mutableSetOf<BreathPhase>()
        repeat(16) { seen.add(session.tick()) }
        assertEquals(setOf(BreathPhase.INHALE, BreathPhase.HOLD_IN, BreathPhase.EXHALE, BreathPhase.HOLD_OUT), seen)
    }

    @Test
    fun `cycle completes after cycleSeconds ticks`() {
        val session = BreathingSession(BreathPatterns.BOX)
        repeat(BreathPatterns.BOX.cycleSeconds) { session.tick() }
        assertEquals(1, session.completedCycles)
        assertEquals(BreathPhase.INHALE, session.phase)
    }

    @Test
    fun `4-7-8 skips hold-out`() {
        val session = BreathingSession(BreathPatterns.FOUR_SEVEN_EIGHT)
        val phases = mutableListOf<BreathPhase>()
        repeat(BreathPatterns.FOUR_SEVEN_EIGHT.cycleSeconds) { phases.add(session.tick()) }
        assertTrue(BreathPhase.HOLD_OUT !in phases)
        assertEquals(1, session.completedCycles)
    }

    @Test
    fun `elapsed seconds count every tick`() {
        val session = BreathingSession(BreathPatterns.SLOW)
        repeat(10) { session.tick() }
        assertEquals(10, session.elapsedSeconds)
    }

    @Test
    fun `finish stops the session`() {
        val session = BreathingSession(BreathPatterns.BOX)
        session.tick()
        session.finish()
        val before = session.elapsedSeconds
        session.tick()
        assertEquals(before, session.elapsedSeconds)
        assertTrue(session.finished)
    }
}
