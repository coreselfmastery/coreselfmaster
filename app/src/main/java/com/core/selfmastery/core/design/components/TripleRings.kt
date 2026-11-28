package com.core.selfmastery.core.design.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.core.selfmastery.core.design.theme.LocalCoreMotion

/** One ring in a [TripleRingCard]. [progress] is 0..1. */
data class RingSpec(
    val label: String,
    val progress: Float,
    val color: Color,
    val valueText: String,
)

/**
 * Concentric progress rings with a legend, in the spirit of an activity summary.
 * Each ring sweeps in with the shared emphasized curve and snaps when Reduce
 * motion is on. Pure Canvas: no extra dependencies.
 */
@Composable
fun TripleRingCard(
    title: String,
    rings: List<RingSpec>,
    modifier: Modifier = Modifier,
) {
    val motion = LocalCoreMotion.current
    val animated = rings.mapIndexed { index, ring ->
        animateFloatAsState(
            targetValue = ring.progress.coerceIn(0f, 1f),
            animationSpec = motion.tweenOf(motion.long, motion.emphasized),
            label = "ring$index",
        ).value
    }
    CoreCard(modifier) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Canvas(Modifier.size(132.dp)) {
                val strokeWidth = 11.dp.toPx()
                val gap = 5.dp.toPx()
                rings.forEachIndexed { index, ring ->
                    val inset = index * (strokeWidth + gap) + strokeWidth / 2f
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)
                    drawArc(
                        color = ring.color.copy(alpha = 0.16f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                    val sweep = 360f * animated[index]
                    if (sweep > 0.5f) {
                        drawArc(
                            color = ring.color,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rings.forEach { ring ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatusDot(ring.color, size = 10.dp)
                        Column {
                            Text(
                                ring.valueText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                ring.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
