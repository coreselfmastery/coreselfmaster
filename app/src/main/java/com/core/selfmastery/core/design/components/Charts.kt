package com.core.selfmastery.core.design.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.core.selfmastery.core.design.theme.LocalCoreMotion
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// ---------------------------------------------------------------------------
// Numbers, loading and feedback
// ---------------------------------------------------------------------------

/** A number that counts up to [value] instead of snapping. */
@Composable
fun AnimatedCounter(
    value: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displaySmall,
    color: Color = MaterialTheme.colorScheme.onSurface,
    prefix: String = "",
    suffix: String = "",
) {
    val motion = LocalCoreMotion.current
    val animated by animateIntAsState(
        targetValue = value,
        animationSpec = motion.tweenOf(800),
        label = "counter",
    )
    Text("$prefix$animated$suffix", modifier = modifier, style = style, color = color)
}

/** Skeleton block with a slow sheen. Static when Reduce motion is on. */
@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(12.dp),
) {
    val motion = LocalCoreMotion.current
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = lerp(base, MaterialTheme.colorScheme.onSurface, 0.08f)

    if (!motion.enabled) {
        Box(modifier.clip(shape).background(base))
        return
    }

    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(
        initialValue = -600f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
        ),
        label = "shimmerX",
    )
    Box(
        modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = Offset(x, 0f),
                    end = Offset(x + 320f, 320f),
                )
            )
    )
}

/** Convenience skeleton for a card with three text lines. */
@Composable
fun LoadingCard(modifier: Modifier = Modifier) {
    CoreCard(modifier) {
        ShimmerBox(Modifier.fillMaxWidth(0.55f).height(18.dp))
        ShimmerBox(Modifier.fillMaxWidth().height(12.dp))
        ShimmerBox(Modifier.fillMaxWidth(0.8f).height(12.dp))
    }
}

/** Animated tick mark used after a successful save or check-in. */
@Composable
fun SuccessCheck(
    visible: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val motion = LocalCoreMotion.current
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = motion.tweenOf(500),
        label = "successCheck",
    )
    Canvas(modifier.size(size)) {
        drawCircle(accent.copy(alpha = 0.14f), radius = this.size.minDimension / 2f)
        if (progress <= 0f) return@Canvas
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.24f, h * 0.52f)
            lineTo(w * 0.44f, h * 0.71f)
            lineTo(w * 0.78f, h * 0.30f)
        }
        drawPath(
            path = path,
            color = accent,
            style = Stroke(width = size.toPx() * 0.09f, cap = StrokeCap.Round),
            alpha = progress,
        )
    }
}

// ---------------------------------------------------------------------------
// Charts
// ---------------------------------------------------------------------------

/**
 * Compact line chart with a soft fill. One Canvas, one animation, no
 * dependency. Values are normalised to the range [0, max].
 */
@Composable
fun Sparkline(
    values: List<Float>,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    maxValue: Float = values.maxOrNull()?.coerceAtLeast(1f) ?: 1f,
    showDots: Boolean = true,
    accessibilityLabel: String? = null,
) {
    val motion = LocalCoreMotion.current
    val reveal by animateFloatAsState(
        targetValue = if (values.size < 2) 0f else 1f,
        animationSpec = motion.tweenOf(900),
        label = "sparkReveal",
    )
    val label = accessibilityLabel ?: "Trend chart with ${values.size} points" +
        (values.lastOrNull()?.let { ", latest ${it.toInt()}" } ?: "")
    Canvas(
        modifier
            .fillMaxWidth()
            .height(64.dp)
            .semantics { contentDescription = label }
    ) {
        if (values.size < 2) return@Canvas
        val w = size.width
        val h = size.height
        val topPad = 5f
        val bottomPad = 5f
        val stepX = w / (values.size - 1)
        val usable = (h - topPad - bottomPad).coerceAtLeast(1f)
        val points = values.mapIndexed { index, value ->
            val normalised = (value / maxValue.coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
            Offset(index * stepX, topPad + usable * (1f - normalised))
        }
        val visibleCount = ((points.size - 1) * reveal).toInt().coerceIn(1, points.size - 1)
        val path = Path().apply {
            moveTo(points[0].x, points[0].y)
            for (i in 1..visibleCount) {
                val previous = points[i - 1]
                val current = points[i]
                val midX = (previous.x + current.x) / 2f
                cubicTo(midX, previous.y, midX, current.y, current.x, current.y)
            }
        }
        val fill = Path().apply {
            addPath(path)
            lineTo(points[visibleCount].x, h)
            lineTo(points[0].x, h)
            close()
        }
        drawPath(
            path = fill,
            brush = Brush.verticalGradient(
                listOf(accent.copy(alpha = 0.26f), accent.copy(alpha = 0.0f)),
            ),
        )
        drawPath(
            path = path,
            color = accent,
            style = Stroke(width = 3f, cap = StrokeCap.Round),
        )
        if (showDots) {
            for (i in 0..visibleCount) {
                drawCircle(color = accent, radius = 3.2f, center = points[i])
            }
        }
    }
}

/**
 * Animated vertical bars with optional labels and a target line.
 * A single reveal animation drives every bar, so the cost stays flat.
 */
@Composable
fun AnimatedBarChart(
    values: List<Float>,
    modifier: Modifier = Modifier,
    labels: List<String>? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    target: Float? = null,
    barHeight: Dp = 120.dp,
    accessibilityLabel: String? = null,
) {
    val motion = LocalCoreMotion.current
    val reveal by animateFloatAsState(
        targetValue = if (values.isEmpty()) 0f else 1f,
        animationSpec = motion.tweenOf(800),
        label = "barsReveal",
    )
    val maxValue = maxOf(values.maxOrNull() ?: 1f, target ?: 0f, 1f)
    val targetColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val label = accessibilityLabel ?: "Bar chart with ${values.size} values, total ${values.sum().toInt()}"
    Column(modifier.semantics { contentDescription = label }) {
        Canvas(Modifier.fillMaxWidth().height(barHeight)) {
            if (values.isEmpty()) return@Canvas
            val count = values.size
            val gap = size.width / (count * 6f).coerceAtLeast(1f)
            val barWidth = (size.width - gap * (count + 1)) / count
            val targetY = target?.let { size.height - (it / maxValue) * size.height }
            values.forEachIndexed { index, value ->
                val normalized = (value / maxValue).coerceIn(0f, 1f)
                val h = (size.height - 6f) * normalized * reveal
                val left = gap + index * (barWidth + gap)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(accent, accent.copy(alpha = 0.55f)),
                        startY = size.height - h,
                        endY = size.height,
                    ),
                    topLeft = Offset(left, size.height - h),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(barWidth / 2.5f, barWidth / 2.5f),
                )
            }
            if (targetY != null) {
                drawLine(
                    color = targetColor,
                    start = Offset(0f, targetY),
                    end = Offset(size.width, targetY),
                    strokeWidth = 1.5f,
                )
            }
        }
        if (labels != null && labels.size == values.size) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                labels.forEach { label ->
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** Dot strip used for habit/heatmap style data. */
@Composable
fun HeatStrip(
    values: List<Int>,
    modifier: Modifier = Modifier,
    maxValue: Int = values.maxOrNull()?.coerceAtLeast(1) ?: 1,
    accent: Color = MaterialTheme.colorScheme.primary,
    accessibilityLabel: String? = null,
) {
    val label = accessibilityLabel ?: "Activity strip, ${values.count { it > 0 }} active of ${values.size} days"
    Row(
        modifier
            .fillMaxWidth()
            .semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        values.forEach { value ->
            val ratio = (value.toFloat() / maxValue).coerceIn(0f, 1f)
            Box(
                Modifier
                    .weight(1f)
                    .height(26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (ratio <= 0f) MaterialTheme.colorScheme.surfaceContainerHigh
                        else accent.copy(alpha = 0.18f + 0.82f * ratio)
                    )
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Celebration
// ---------------------------------------------------------------------------

/**
 * One-shot confetti burst. Particle geometry is generated once and animated by
 * a single [Animatable], so there is no per-particle state and no layout work.
 * Skipped entirely when Reduce motion is enabled.
 */
@Composable
fun ConfettiBurst(
    visible: Boolean,
    modifier: Modifier = Modifier,
    onFinished: () -> Unit = {},
    colors: List<Color> = listOf(
        Color(0xFFF5C542), Color(0xFFE9BE55), Color(0xFF6FAF7A),
        Color(0xFF7FA7D9), Color(0xFFE08A7A),
    ),
) {
    val motion = LocalCoreMotion.current
    if (!motion.enabled) return
    val progress = remember { Animatable(0f) }
    val particles = remember {
        val random = Random(7)
        List(44) {
            Particle(
                angle = random.nextFloat() * 6.28318f,
                speed = 140f + random.nextFloat() * 300f,
                size = 3f + random.nextFloat() * 5f,
                color = colors[random.nextInt(colors.size)],
                spin = random.nextFloat() * 540f - 270f,
            )
        }
    }
    LaunchedEffect(visible) {
        if (visible) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(1500, easing = LinearEasing))
            onFinished()
        }
    }
    Canvas(modifier.fillMaxWidth().height(220.dp)) {
        if (progress.value <= 0f || progress.value >= 1f) return@Canvas
        val cx = size.width / 2f
        val cy = size.height * 0.38f
        val p = progress.value
        particles.forEach { particle ->
            val distance = particle.speed * p
            val x = cx + cos(particle.angle) * distance
            val y = cy + sin(particle.angle) * distance + 260f * p * p
            val alpha = (1f - p).coerceIn(0f, 1f)
            rotate(particle.spin * p, Offset(x, y)) {
                drawRoundRect(
                    color = particle.color.copy(alpha = alpha),
                    topLeft = Offset(x - particle.size, y - particle.size / 2f),
                    size = Size(particle.size * 2f, particle.size),
                    cornerRadius = CornerRadius(2f, 2f),
                )
            }
        }
    }
}

private data class Particle(
    val angle: Float,
    val speed: Float,
    val size: Float,
    val color: Color,
    val spin: Float,
)

/** Full-screen milestone celebration with confetti and a short message. */
@Composable
fun MilestoneCelebration(
    visible: Boolean,
    milestone: Int,
    message: String,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = coreHairline(),
        ) {
            Box {
                ConfettiBurst(visible = true)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "MILESTONE",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 3.sp,
                    )
                    Text(
                        "$milestone",
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text("days of discipline", style = MaterialTheme.typography.titleMedium)
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    androidx.compose.material3.Button(
                        onClick = onDismiss,
                        modifier = Modifier.padding(top = 8.dp),
                    ) { Text("Keep going") }
                }
            }
        }
    }
}

/** Pulsing orb used by the CORE AI voice screen. */
@Composable
fun PulseOrb(
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val motion = LocalCoreMotion.current
    val scale = if (active && motion.enabled) {
        val transition = rememberInfiniteTransition(label = "orb")
        val pulse by transition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800, easing = LinearEasing),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "orbPulse",
        )
        pulse
    } else if (active) {
        1f
    } else {
        0.94f
    }
    Box(
        modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            drawCircle(accent.copy(alpha = 0.10f), radius = this.size.minDimension / 2f)
            drawCircle(accent.copy(alpha = 0.18f), radius = this.size.minDimension / 2.8f)
            drawCircle(accent.copy(alpha = 0.30f), radius = this.size.minDimension / 4.6f)
        }
    }
}
