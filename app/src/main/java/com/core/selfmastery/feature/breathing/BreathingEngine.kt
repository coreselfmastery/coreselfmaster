package com.core.selfmastery.feature.breathing

/**
 * Pure breathing-session engine — fully unit-testable, zero Android dependencies.
 * A pattern is (inhale, holdIn, exhale, holdOut) seconds.
 */
data class BreathPattern(
    val id: String,
    val name: String,
    val description: String,
    val inhale: Int,
    val holdIn: Int,
    val exhale: Int,
    val holdOut: Int,
) {
    val cycleSeconds: Int get() = inhale + holdIn + exhale + holdOut
}

object BreathPatterns {
    val BOX = BreathPattern("box", "Box breathing", "Equal parts in, hold, out, hold. The Navy SEAL classic for calm focus.", 4, 4, 4, 4)
    val FOUR_SEVEN_EIGHT = BreathPattern("478", "4-7-8 breathing", "Long hold and slow release. Settles the nervous system before sleep.", 4, 7, 8, 0)
    val DIAPHRAGMATIC = BreathPattern("diaphragm", "Diaphragmatic", "Belly breathing with equal in and out. Foundation of breath training.", 5, 0, 5, 0)
    val SLOW = BreathPattern("slow", "Slow coherent", "Six-second cycles that steady heart rhythm.", 3, 0, 3, 0)
    val MORNING = BreathPattern("morning", "Morning energizer", "Brisk rhythm to wake the body with oxygen.", 3, 2, 3, 2)
    val BEDTIME = BreathPattern("bedtime", "Bedtime release", "Extended exhale to downshift toward sleep.", 4, 0, 8, 0)
    val RELAXATION = BreathPattern("relax", "Deep relaxation", "Long, unhurried cycles for deep calm.", 6, 2, 8, 2)

    val ALL = listOf(BOX, FOUR_SEVEN_EIGHT, DIAPHRAGMATIC, SLOW, MORNING, BEDTIME, RELAXATION)

    fun byId(id: String): BreathPattern? = ALL.firstOrNull { it.id == id }
}

enum class BreathPhase { INHALE, HOLD_IN, EXHALE, HOLD_OUT }

/**
 * Time-steppable state machine. The UI ticks it once per second and renders
 * the result — keeps animation on the GPU and logic testable off-device.
 */
class BreathingSession(private val pattern: BreathPattern) {

    var phase: BreathPhase = BreathPhase.INHALE
        private set
    var secondsLeftInPhase: Int = pattern.inhale
        private set
    var completedCycles: Int = 0
        private set
    var elapsedSeconds: Int = 0
        private set
    var finished: Boolean = false
        private set

    /** Advance one second. Returns the (possibly new) phase after the tick. */
    fun tick(): BreathPhase {
        if (finished) return phase
        elapsedSeconds++
        val next = secondsLeftInPhase - 1
        if (next > 0) {
            secondsLeftInPhase = next
            return phase
        }
        // Phase completed — move to the next non-zero phase.
        var nextPhase = phase
        var guard = 0
        do {
            nextPhase = when (nextPhase) {
                BreathPhase.INHALE -> if (pattern.holdIn > 0) BreathPhase.HOLD_IN else BreathPhase.EXHALE
                BreathPhase.HOLD_IN -> BreathPhase.EXHALE
                BreathPhase.EXHALE -> if (pattern.holdOut > 0) BreathPhase.HOLD_OUT else BreathPhase.INHALE
                BreathPhase.HOLD_OUT -> BreathPhase.INHALE
            }
            guard++
        } while (durationOf(nextPhase) <= 0 && guard < 4)

        if (nextPhase == BreathPhase.INHALE) completedCycles++
        phase = nextPhase
        secondsLeftInPhase = durationOf(nextPhase)
        return phase
    }

    fun finish() {
        finished = true
    }

    private fun durationOf(phase: BreathPhase): Int = when (phase) {
        BreathPhase.INHALE -> pattern.inhale
        BreathPhase.HOLD_IN -> pattern.holdIn
        BreathPhase.EXHALE -> pattern.exhale
        BreathPhase.HOLD_OUT -> pattern.holdOut
    }
}
