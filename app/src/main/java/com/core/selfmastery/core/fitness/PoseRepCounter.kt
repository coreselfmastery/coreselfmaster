package com.core.selfmastery.core.fitness

import kotlin.math.acos
import kotlin.math.sqrt

/**
 * Pure vision rep-counting state machine.
 *
 * Input is a set of 3-D pose points (from ML Kit Pose, but the math itself has
 * no Android dependency, so it stays unit-testable on the JVM). Each supported
 * movement counts a rep when the working joint travels DOWN past the down
 * threshold and then back UP past the up threshold (hysteresis — no double
 * counts on shaky low-end camera frames).
 */
data class PosePoint(val x: Float, val y: Float, val z: Float, val likelihood: Float = 1f)

enum class RepExercise(val displayName: String, val cue: String) {
    PUSHUP("Push-ups", "Chest to the floor, elbows past 90, full lockout."),
    SQUAT("Squats", "Hips below parallel, knees track toes, drive up."),
    SITUP("Sit-ups", "Shoulders to knees, controlled down."),
    JUMPING_JACK("Jumping jacks", "Arms overhead, feet together-out-together."),
    PULLUP("Pull-ups", "Chin over the bar, full hang at the bottom."),
    BRIDGE("Glute bridges", "Hips high, squeeze, lower slow."),
}

/** ML Kit pose landmark indices used by the counter. */
object Landmarks {
    const val NOSE = 0
    const val LEFT_SHOULDER = 11
    const val RIGHT_SHOULDER = 12
    const val LEFT_ELBOW = 13
    const val RIGHT_ELBOW = 14
    const val LEFT_WRIST = 15
    const val RIGHT_WRIST = 16
    const val LEFT_HIP = 23
    const val RIGHT_HIP = 24
    const val LEFT_KNEE = 25
    const val RIGHT_KNEE = 26
    const val LEFT_ANKLE = 27
    const val RIGHT_ANKLE = 28
}

class PoseRepCounter(val exercise: RepExercise, val targetReps: Int = 10) {

    var reps = 0
        private set

    /** Last measured working angle in degrees, for the live form dial. */
    var lastAngleDeg: Int = 0
        private set

    var bottomReached = false
        private set

    /** Called every frame; returns the new rep count (handy for the caller). */
    fun update(points: Map<Int, PosePoint>): Int {
        val angle = workingAngle(points) ?: return reps
        lastAngleDeg = angle
        val (down, up) = thresholds(exercise)
        when {
            angle <= down -> bottomReached = true
            angle >= up && bottomReached -> {
                bottomReached = false
                reps++
            }
        }
        return reps
    }

    val progress: Float
        get() = if (targetReps <= 0) 0f else (reps.toFloat() / targetReps).coerceIn(0f, 1f)

    fun remaining(): Int = (targetReps - reps).coerceAtLeast(0)

    /** The working joint angle in degrees, or null when the pose is not trustworthy. */
    private fun workingAngle(points: Map<Int, PosePoint>): Int? = when (exercise) {
        RepExercise.PUSHUP -> elbowAngle(points, side = pickSide(points))
        RepExercise.PULLUP -> elbowAngle(points, side = pickSide(points))
        RepExercise.SQUAT -> kneeAngle(points, side = pickSide(points))
        RepExercise.BRIDGE -> hipBridgeAngle(points)
        RepExercise.SITUP -> situpAngle(points)
        RepExercise.JUMPING_JACK -> jackAngle(points)
    }?.let { if (it.isNaN()) null else it.toInt() }

    /** Prefer the side with better visibility; falls back to the left. */
    private fun pickSide(points: Map<Int, PosePoint>): Int =
        if ((points[Landmarks.RIGHT_ELBOW]?.likelihood ?: 0f) >=
            (points[Landmarks.LEFT_ELBOW]?.likelihood ?: 0f)
        ) 1 else 0

    private fun elbowAngle(points: Map<Int, PosePoint>, side: Int): Float {
        val shoulder = points[if (side == 1) Landmarks.RIGHT_SHOULDER else Landmarks.LEFT_SHOULDER]
        val elbow = points[if (side == 1) Landmarks.RIGHT_ELBOW else Landmarks.LEFT_ELBOW]
        val wrist = points[if (side == 1) Landmarks.RIGHT_WRIST else Landmarks.LEFT_WRIST]
        return angle(shoulder, elbow, wrist)
    }

    private fun kneeAngle(points: Map<Int, PosePoint>, side: Int): Float {
        val hip = points[if (side == 1) Landmarks.RIGHT_HIP else Landmarks.LEFT_HIP]
        val knee = points[if (side == 1) Landmarks.RIGHT_KNEE else Landmarks.LEFT_KNEE]
        val ankle = points[if (side == 1) Landmarks.RIGHT_ANKLE else Landmarks.LEFT_ANKLE]
        return angle(hip, knee, ankle)
    }

    /** Glute bridge: knee-hip-shoulder opens as the hips rise. */
    private fun hipBridgeAngle(points: Map<Int, PosePoint>): Float {
        val knee = avg(points[Landmarks.LEFT_KNEE], points[Landmarks.RIGHT_KNEE])
        val hip = avg(points[Landmarks.LEFT_HIP], points[Landmarks.RIGHT_HIP])
        val shoulder = avg(points[Landmarks.LEFT_SHOULDER], points[Landmarks.RIGHT_SHOULDER])
        return angle(knee, hip, shoulder)
    }

    /** Sit-up: shoulder-hip-knee closes as the torso rises. */
    private fun situpAngle(points: Map<Int, PosePoint>): Float {
        val knee = avg(points[Landmarks.LEFT_KNEE], points[Landmarks.RIGHT_KNEE])
        val hip = avg(points[Landmarks.LEFT_HIP], points[Landmarks.RIGHT_HIP])
        val shoulder = avg(points[Landmarks.LEFT_SHOULDER], points[Landmarks.RIGHT_SHOULDER])
        return angle(shoulder, hip, knee)
    }

    /**
     * Jumping jack: arms-overhead score. Wrists above the nose and spread wide
     * is the "open" state (large angle), arms down is "closed" (small angle).
     * Modelled as the shoulder-wrist vertical travel so one scale fits all bodies.
     */
    private fun jackAngle(points: Map<Int, PosePoint>): Float {
        val wristL = points[Landmarks.LEFT_WRIST] ?: return Float.NaN
        val wristR = points[Landmarks.RIGHT_WRIST] ?: return Float.NaN
        val shoulderL = points[Landmarks.LEFT_SHOULDER] ?: return Float.NaN
        val shoulderR = points[Landmarks.RIGHT_SHOULDER] ?: return Float.NaN
        val nose = points[Landmarks.NOSE] ?: return Float.NaN
        // Normalized by shoulder width so distance to camera does not matter.
        val shoulderW = (shoulderL.x - shoulderR.x).let { dx -> sqrt(dx * dx + 1e-6f) }
        val riseL = (shoulderL.y - wristL.y) / shoulderW
        val riseR = (shoulderR.y - wristR.y) / shoulderW
        val noseRise = (shoulderL.y - nose.y) / shoulderW
        // 0 deg = arms fully down; ~180 deg = wrists clearly above the nose.
        val scale = (noseRise * 1.15f).coerceAtLeast(1.2f)
        val avgRise = (riseL + riseR) / 2f
        return (avgRise / scale * 180f).coerceIn(0f, 180f)
    }

    companion object {
        /** Down/up hysteresis thresholds per movement (degrees). */
        fun thresholds(exercise: RepExercise): Pair<Int, Int> = when (exercise) {
            RepExercise.PUSHUP -> 95 to 150
            RepExercise.PULLUP -> 110 to 155
            RepExercise.SQUAT -> 100 to 160
            RepExercise.BRIDGE -> 105 to 160
            RepExercise.SITUP -> 70 to 130
            RepExercise.JUMPING_JACK -> 60 to 150
        }

        /** Angle at [b] formed by a-b-c, in degrees (0..180). NaN if any point missing. */
        fun angle(a: PosePoint?, b: PosePoint?, c: PosePoint?): Float {
            if (a == null || b == null || c == null) return Float.NaN
            val v1 = floatArrayOf(a.x - b.x, a.y - b.y, a.z - b.z)
            val v2 = floatArrayOf(c.x - b.x, c.y - b.y, c.z - b.z)
            val dot = v1[0] * v2[0] + v1[1] * v2[1] + v1[2] * v2[2]
            val m1 = sqrt(v1[0] * v1[0] + v1[1] * v1[1] + v1[2] * v1[2])
            val m2 = sqrt(v2[0] * v2[0] + v2[1] * v2[1] + v2[2] * v2[2])
            if (m1 <= 0f || m2 <= 0f) return Float.NaN
            val cos = (dot / (m1 * m2)).coerceIn(-1f, 1f)
            return Math.toDegrees(acos(cos.toDouble())).toFloat()
        }

        private fun avg(a: PosePoint?, b: PosePoint?): PosePoint? =
            if (a != null && b != null) {
                PosePoint((a.x + b.x) / 2f, (a.y + b.y) / 2f, (a.z + b.z) / 2f, minOf(a.likelihood, b.likelihood))
            } else a ?: b

        /** Skeleton lines for the live overlay (pairs of landmark indices). */
        val SKELETON: List<Pair<Int, Int>> = listOf(
            Landmarks.LEFT_SHOULDER to Landmarks.RIGHT_SHOULDER,
            Landmarks.LEFT_SHOULDER to Landmarks.LEFT_ELBOW,
            Landmarks.LEFT_ELBOW to Landmarks.LEFT_WRIST,
            Landmarks.RIGHT_SHOULDER to Landmarks.RIGHT_ELBOW,
            Landmarks.RIGHT_ELBOW to Landmarks.RIGHT_WRIST,
            Landmarks.LEFT_SHOULDER to Landmarks.LEFT_HIP,
            Landmarks.RIGHT_SHOULDER to Landmarks.RIGHT_HIP,
            Landmarks.LEFT_HIP to Landmarks.RIGHT_HIP,
            Landmarks.LEFT_HIP to Landmarks.LEFT_KNEE,
            Landmarks.LEFT_KNEE to Landmarks.LEFT_ANKLE,
            Landmarks.RIGHT_HIP to Landmarks.RIGHT_KNEE,
            Landmarks.RIGHT_KNEE to Landmarks.RIGHT_ANKLE,
        )
    }
}
