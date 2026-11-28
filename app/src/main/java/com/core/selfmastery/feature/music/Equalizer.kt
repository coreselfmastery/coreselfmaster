package com.core.selfmastery.feature.music

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.core.selfmastery.core.design.theme.LocalCoreMotion

/**
 * Four little bars that dance while music plays and rest flat when it is
 * paused. Rests still when Reduce motion is on.
 */
@Composable
fun EqualizerBars(
    active: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val motion = LocalCoreMotion.current
    val durations = listOf(520, 700, 610, 450)
    val levels: List<Float> = if (active && motion.enabled) {
        val transition = rememberInfiniteTransition(label = "equalizer")
        durations.mapIndexed { index, duration ->
            transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(duration, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "bar$index",
            ).value
        }
    } else {
        durations.map { 0.25f }
    }
    Canvas(modifier.size(width = 28.dp, height = 22.dp)) {
        val barWidth = size.width / (levels.size * 2f - 1f)
        levels.forEachIndexed { index, level ->
            val barHeight = size.height * level
            drawRoundRect(
                color = color,
                topLeft = Offset(index * barWidth * 2f, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}
