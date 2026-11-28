package com.core.selfmastery.feature.fitness

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.core.selfmastery.core.design.theme.LocalCoreMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Movement archetypes. Sixty-four exercises do not need sixty-four
 * animations; eight mechanically-correct stick-figure loops cover them and
 * cost almost nothing on a low-end phone.
 */
enum class DemoKind { PUSH, PULL, SQUAT, HINGE, PLANK, CORE, CARDIO, STRETCH }

fun demoKindFor(exercise: Exercise): DemoKind {
    val id = exercise.id.lowercase()
    val category = exercise.category.lowercase()
    return when {
        listOf("pullup", "chinup", "row", "muscle_up").any { id.contains(it) } -> DemoKind.PULL
        listOf("pushup", "dip", "pike", "archer").any { id.contains(it) } -> DemoKind.PUSH
        listOf("squat", "lunge", "step_up", "calf", "sit_to_stand").any { id.contains(it) } -> DemoKind.SQUAT
        listOf("bridge", "deadlift", "nordic").any { id.contains(it) } -> DemoKind.HINGE
        listOf("plank", "hold").any { id.contains(it) } -> DemoKind.PLANK
        listOf("crunch", "situp", "sit_up", "leg_raise", "hollow", "twist", "bicycle", "russian").any { id.contains(it) } -> DemoKind.CORE
        listOf("jack", "knee", "burpee", "jog", "march", "run", "skip", "mountain").any { id.contains(it) } -> DemoKind.CARDIO
        category in setOf("mobility", "stretching", "yoga") -> DemoKind.STRETCH
        category == "core" -> DemoKind.CORE
        category == "cardio" || category == "hiit" -> DemoKind.CARDIO
        category == "legs" -> DemoKind.SQUAT
        category == "chest" -> DemoKind.PUSH
        category == "back" -> DemoKind.PULL
        else -> DemoKind.CARDIO
    }
}

/** Animated form demo. Pauses during rest so the eye can follow the cue. */
@Composable
fun ExerciseDemo(
    exercise: Exercise,
    modifier: Modifier = Modifier,
    playing: Boolean = true,
    accent: Color = Color(0xFFF5C542),
) {
    val motion = LocalCoreMotion.current
    val transition = rememberInfiniteTransition(label = "exerciseDemo")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_700, easing = LinearEasing)),
        label = "exercisePhase",
    )
    val t = if (playing && motion.enabled) phase else 0.32f
    Canvas(
        modifier
            .fillMaxWidth()
            .height(168.dp)
    ) {
        drawExercise(demoKindFor(exercise), t, accent)
    }
}

private fun DrawScope.drawExercise(kind: DemoKind, t: Float, accent: Color) {
    val line = size.minDimension * 0.020f
    val joint = size.minDimension * 0.012f
    val wave = sin(t * 2f * PI.toFloat())
    val pulse = (wave + 1f) / 2f
    val ground = size.height * 0.88f

    fun p(x: Float, y: Float) = Offset(size.width * x, size.height * y)

    fun segment(a: Offset, b: Offset, alpha: Float = 1f) =
        drawLine(
            color = accent.copy(alpha = alpha),
            start = a,
            end = b,
            strokeWidth = line,
            cap = StrokeCap.Round,
        )

    fun dot(at: Offset, radius: Float = joint) =
        drawCircle(color = accent.copy(alpha = 0.85f), radius = radius, center = at)

    fun head(at: Offset) {
        drawCircle(color = accent.copy(alpha = 0.16f), radius = line * 1.9f, center = at)
        drawCircle(color = accent, radius = line * 1.45f, center = at)
    }

    when (kind) {
        DemoKind.PUSH -> {
            val drop = 0.055f * pulse
            val headP = p(0.20f, 0.40f + drop)
            val shoulder = p(0.31f, 0.43f + drop)
            val hip = p(0.62f, 0.50f + drop)
            val knee = p(0.78f, 0.60f)
            val foot = p(0.90f, 0.70f)
            val elbow = p(0.30f, 0.60f + drop * 0.55f)
            val hand = p(0.31f, 0.78f)
            segment(shoulder, hip)
            segment(hip, knee)
            segment(knee, foot)
            segment(shoulder, elbow)
            segment(elbow, hand)
            head(headP)
            dot(shoulder); dot(hip); dot(knee); dot(elbow)
            drawLine(accent.copy(alpha = 0.18f), Offset(0f, ground), Offset(size.width, ground), 1.5f)
        }

        DemoKind.PULL -> {
            val up = 0.11f * pulse
            val barY = size.height * 0.15f
            drawLine(accent.copy(alpha = 0.25f), Offset(size.width * 0.24f, barY), Offset(size.width * 0.76f, barY), line)
            val headP = p(0.50f, 0.27f + up)
            val shoulder = p(0.50f, 0.39f + up)
            val hip = p(0.50f, 0.62f + up)
            val knee = p(0.50f, 0.78f + up)
            val foot = p(0.50f, 0.90f + up)
            val handL = p(0.42f, 0.15f)
            val handR = p(0.58f, 0.15f)
            segment(shoulder, hip)
            segment(hip, knee)
            segment(knee, foot)
            segment(shoulder, handL)
            segment(shoulder, handR)
            head(headP)
            dot(shoulder); dot(hip)
        }

        DemoKind.SQUAT -> {
            val down = pulse
            val headP = p(0.50f, 0.17f + 0.03f * down)
            val shoulder = p(0.50f, 0.30f + 0.04f * down)
            val hip = p(0.50f, 0.52f + 0.09f * down)
            val knee = p(0.35f, 0.69f + 0.03f * down)
            val foot = p(0.40f, 0.88f)
            val hand = p(0.72f, 0.33f + 0.05f * down)
            segment(shoulder, hip)
            segment(hip, knee)
            segment(knee, foot)
            segment(shoulder, hand)
            head(headP)
            dot(shoulder); dot(hip); dot(knee)
            drawLine(accent.copy(alpha = 0.18f), Offset(0f, ground), Offset(size.width, ground), 1.5f)
        }

        DemoKind.HINGE -> {
            val hinge = pulse * 0.22f
            val headP = p(0.50f + 0.16f * hinge, 0.20f + 0.10f * hinge)
            val shoulder = p(0.50f, 0.33f)
            val hip = p(0.55f, 0.57f)
            val knee = p(0.55f, 0.74f)
            val foot = p(0.55f, 0.88f)
            val hand = p(0.72f, 0.46f + 0.20f * hinge)
            segment(shoulder, hip)
            segment(hip, knee)
            segment(knee, foot)
            segment(shoulder, hand)
            head(headP)
            dot(shoulder); dot(hip); dot(knee); dot(hand)
            drawLine(accent.copy(alpha = 0.18f), Offset(0f, ground), Offset(size.width, ground), 1.5f)
        }

        DemoKind.PLANK -> {
            val breath = wave * 0.006f
            val headP = p(0.18f, 0.42f + breath)
            val shoulder = p(0.30f, 0.44f)
            val hip = p(0.62f, 0.50f + breath)
            val foot = p(0.88f, 0.63f)
            val elbow = p(0.30f, 0.60f)
            val hand = p(0.30f, 0.78f)
            segment(shoulder, hip)
            segment(hip, foot)
            segment(shoulder, elbow)
            segment(elbow, hand)
            head(headP)
            dot(shoulder); dot(hip); dot(elbow)
            drawLine(accent.copy(alpha = 0.18f), Offset(0f, ground), Offset(size.width, ground), 1.5f)
        }

        DemoKind.CORE -> {
            val curl = pulse * 0.14f
            val headP = p(0.45f, 0.46f - curl * 0.4f)
            val shoulder = p(0.55f, 0.50f - curl * 0.3f)
            val hip = p(0.62f, 0.68f)
            val knee = p(0.80f, 0.62f)
            val foot = p(0.92f, 0.70f)
            segment(shoulder, hip)
            segment(hip, knee)
            segment(knee, foot)
            head(headP)
            dot(shoulder); dot(hip); dot(knee)
            drawLine(accent.copy(alpha = 0.18f), Offset(0f, ground), Offset(size.width, ground), 1.5f)
        }

        DemoKind.CARDIO -> {
            val up = (wave.coerceAtLeast(0f)) * 0.14f
            val spread = 0.10f + 0.10f * (wave.coerceAtLeast(0f))
            val headP = p(0.50f, 0.18f)
            val shoulder = p(0.50f, 0.31f)
            val hip = p(0.50f, 0.55f)
            val handL = p(0.50f - 0.17f, 0.43f - up)
            val handR = p(0.50f + 0.17f, 0.43f - up)
            val kneeL = p(0.50f - 0.07f, 0.72f)
            val kneeR = p(0.50f + 0.07f, 0.72f)
            val footL = p(0.50f - spread, 0.88f)
            val footR = p(0.50f + spread, 0.88f)
            segment(shoulder, hip)
            segment(shoulder, handL)
            segment(shoulder, handR)
            segment(hip, kneeL)
            segment(kneeL, footL)
            segment(hip, kneeR)
            segment(kneeR, footR)
            head(headP)
            dot(shoulder); dot(hip); dot(kneeL); dot(kneeR)
            drawLine(accent.copy(alpha = 0.18f), Offset(0f, ground), Offset(size.width, ground), 1.5f)
        }

        DemoKind.STRETCH -> {
            val sway = wave * 0.035f
            val headP = p(0.50f + sway, 0.20f)
            val shoulder = p(0.50f, 0.32f)
            val hip = p(0.50f, 0.58f)
            val knee = p(0.50f, 0.74f)
            val foot = p(0.50f, 0.88f)
            val hand = p(0.72f + sway, 0.24f)
            segment(shoulder, hip)
            segment(hip, knee)
            segment(knee, foot)
            segment(shoulder, hand)
            head(headP)
            dot(shoulder); dot(hip); dot(hand)
            drawLine(accent.copy(alpha = 0.18f), Offset(0f, ground), Offset(size.width, ground), 1.5f)
        }
    }

    // A soft horizon so the figure feels grounded, plus a breathing halo.
    drawCircle(
        color = accent.copy(alpha = 0.05f),
        radius = size.minDimension * (0.30f + 0.02f * cos(t * 2f * PI.toFloat())),
        center = Offset(size.width / 2f, size.height * 0.55f),
    )
}
