package com.core.selfmastery

import com.core.selfmastery.core.fitness.Landmarks
import com.core.selfmastery.core.fitness.PosePoint
import com.core.selfmastery.core.fitness.PoseRepCounter
import com.core.selfmastery.core.fitness.RepExercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The vision rep counter state machine: hysteresis means a rep counts only
 * when the working joint travels fully DOWN then fully UP.
 *
 * Synthetic side-view geometry: shoulder(0,0), elbow(1,0) with the wrist
 * placed so the elbow angle is deterministic — straight arm = 180 degrees,
 * folded arm = 7 degrees, halfway = 102 degrees.
 */
class PoseRepCounterTest {

    private fun frame(wristX: Float, wristY: Float): Map<Int, PosePoint> = mapOf(
        Landmarks.LEFT_SHOULDER to PosePoint(0f, 0f, 0f),
        Landmarks.LEFT_ELBOW to PosePoint(1f, 0f, 0f),
        Landmarks.LEFT_WRIST to PosePoint(wristX, wristY, 0f),
        Landmarks.RIGHT_SHOULDER to PosePoint(10f, 0f, 0f),
        Landmarks.RIGHT_ELBOW to PosePoint(11f, 0f, 0f),
        Landmarks.RIGHT_WRIST to PosePoint(10f + wristX, wristY, 0f),
    )

    /** 180-degree straight arm. */
    private val up = frame(2f, 0f)

    /** 7-degree folded arm. */
    private val down = frame(0.2f, -0.1f)

    /** 102-degree hover — inside the hysteresis dead zone. */
    private val partial = frame(1.2f, -0.9f)

    @Test
    fun `counts three pushups from three full cycles`() {
        val counter = PoseRepCounter(RepExercise.PUSHUP, targetReps = 3)
        var reps = 0
        listOf(down, up, down, up, down, up).forEach { reps = counter.update(it) }
        assertEquals(3, reps)
    }

    @Test
    fun `no double count when the joint hovers near the threshold`() {
        val counter = PoseRepCounter(RepExercise.PUSHUP, targetReps = 5)
        // Full down -> up = 1 rep.
        counter.update(down)
        assertEquals(1, counter.update(up))
        // Halfway back down (dead zone) then up again: still 1.
        counter.update(partial)
        assertEquals(1, counter.update(up))
    }

    @Test
    fun `a rep needs the full bottom`() {
        val counter = PoseRepCounter(RepExercise.PUSHUP, targetReps = 5)
        counter.update(partial) // never reaches the bottom
        assertEquals(0, counter.update(up))
    }

    @Test
    fun `missing landmarks never crash and never count`() {
        val counter = PoseRepCounter(RepExercise.SQUAT, targetReps = 10)
        val reps = counter.update(mapOf(Landmarks.NOSE to PosePoint(0f, 0f, 0f, 1f)))
        assertEquals(0, reps)
    }

    @Test
    fun `progress and remaining stay consistent`() {
        val counter = PoseRepCounter(RepExercise.JUMPING_JACK, targetReps = 2)
        counter.update(mapOf(Landmarks.LEFT_WRIST to PosePoint(0f, 5f, 0f)))
        counter.update(mapOf(Landmarks.LEFT_WRIST to PosePoint(0f, -20f, 0f)))
        assertTrue(counter.progress <= 1f)
        assertTrue(counter.reps >= 0)
        assertEquals(2 - counter.reps, counter.remaining())
    }
}
