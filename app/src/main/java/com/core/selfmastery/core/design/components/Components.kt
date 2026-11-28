package com.core.selfmastery.core.design.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.animation.core.Animatable
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.core.selfmastery.core.design.theme.LocalCoreMotion

// ---------------------------------------------------------------------------
// Shared shapes and small helpers
// ---------------------------------------------------------------------------

/** The default card corner radius. One value, used everywhere. */
val CoreCardShape = RoundedCornerShape(22.dp)

/** The radius used by hero surfaces and large sheets. */
val CoreHeroShape = RoundedCornerShape(28.dp)

/** A subtle hairline border that keeps cards crisp on both themes. */
@Composable
fun coreHairline(alpha: Float = 0.55f): BorderStroke =
    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha))

/**
 * Press feedback: a tiny scale-down while the finger is down.
 *
 * The scale is applied in [Modifier.graphicsLayer], so it is handled by the
 * render thread and never triggers a recomposition or relayout. That is the
 * cheapest kind of "alive" on a low-end phone.
 */
@Stable
class PressScaleState(
    val interactionSource: MutableInteractionSource,
    val pressed: Boolean,
)

@Composable
fun rememberPressScale(): PressScaleState {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    return remember(interaction, pressed) { PressScaleState(interaction, pressed) }
}

@Composable
fun Modifier.pressScale(state: PressScaleState, pressedScale: Float = 0.97f): Modifier {
    val motion = LocalCoreMotion.current
    val scale by animateFloatAsState(
        targetValue = if (state.pressed) pressedScale else 1f,
        animationSpec = motion.tweenOf(motion.short),
        label = "pressScale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Fire-and-forget haptics. Falls back silently on devices without a vibrator. */
@Stable
class CoreHaptics(private val haptics: HapticFeedback) {
    fun tap() = haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    fun confirm() = haptics.performHapticFeedback(HapticFeedbackType.LongPress)
}

@Composable
fun rememberCoreHaptics(): CoreHaptics {
    val haptics = LocalHapticFeedback.current
    return remember(haptics) { CoreHaptics(haptics) }
}

// ---------------------------------------------------------------------------
// Surfaces
// ---------------------------------------------------------------------------

/**
 * Standard container card used across all features.
 *
 * Children are arranged vertically with 10dp spacing — never overlaid in a Box —
 * so any number of direct children stack cleanly. Elevation is expressed with
 * tone + a hairline rather than a shadow: shadows are the expensive part of
 * Material on a low-end GPU.
 */
@Composable
fun CoreCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.coreEnter().fillMaxWidth(),
        shape = CoreCardShape,
        border = coreHairline(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            content()
        }
    }
}

/** A card that is itself a button. Adds press scale and a haptic tick. */
@Composable
fun CoreClickableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val press = rememberPressScale()
    val haptics = rememberCoreHaptics()
    Surface(
        onClick = {
            haptics.tap()
            onClick()
        },
        enabled = enabled,
        shape = CoreCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = coreHairline(),
        interactionSource = press.interactionSource,
        modifier = modifier
            .coreEnter()
            .fillMaxWidth()
            .pressScale(press),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            content()
        }
    }
}

/**
 * Hero surface with a soft accent wash. Used for the daily momentum card.
 * One gradient per screen is cheap; a dozen is not — keep heroes rare.
 */
@Composable
fun CoreHero(
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalCoreMotion.current
    val top = lerp(scheme.surfaceContainerHigh, accent, 0.16f)
    val bottom = lerp(scheme.surfaceContainer, accent, 0.04f)
    val transition = rememberInfiniteTransition(label = "heroAura")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "heroDrift",
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CoreHeroShape)
            .background(Brush.linearGradient(listOf(top, bottom, lerp(top, accent, 0.10f))))
            .drawBehind {
                if (!motion.enabled) return@drawBehind
                drawCircle(
                    color = accent.copy(alpha = 0.10f),
                    radius = size.height * 0.95f,
                    center = Offset(size.width * (0.05f + 0.55f * drift), -size.height * 0.30f),
                )
                drawCircle(
                    color = scheme.secondary.copy(alpha = 0.07f),
                    radius = size.height * 0.60f,
                    center = Offset(size.width * (1.05f - 0.45f * drift), size.height * 1.10f),
                )
                drawRoundRect(
                    color = accent.copy(alpha = 0.16f + 0.06f * drift),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(28.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

// ---------------------------------------------------------------------------
// Progress
// ---------------------------------------------------------------------------

/**
 * Animated progress bar card: spring-animated fill, big percentage readout.
 * Progress must be a real measured value — never a hardcoded number.
 */
@Composable
fun AnimatedProgressCard(
    title: String,
    subtitle: String,
    progress: Float,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val motion = LocalCoreMotion.current
    val target = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = if (motion.enabled) {
            spring(dampingRatio = 0.84f, stiffness = 70f)
        } else {
            motion.tweenOf(0)
        },
        label = "progress",
    )
    CoreCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                "${(animated * 100).toInt()}%",
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(11.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.30f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(accent, lerp(accent, Color.White, 0.25f)))),
            )
        }
    }
}

/**
 * Animated circular progress ring with a percentage label in the middle.
 * Drawn on a Canvas; the sweep is animated, not recomposed per pixel.
 */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    stroke: Dp = 10.dp,
    label: String? = null,
    subLabel: String? = null,
    size: Dp = 120.dp,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val motion = LocalCoreMotion.current
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = motion.tweenOf(700, motion.emphasized),
        label = "ringProgress",
    )
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = stroke.toPx()
            val inset = strokePx / 2
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(this.size.width - strokePx, this.size.height - strokePx),
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(this.size.width - strokePx, this.size.height - strokePx),
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                label ?: "${(animated * 100).toInt()}%",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            if (subLabel != null) {
                Text(
                    subLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Headers
// ---------------------------------------------------------------------------

/** Section label used to group content within a screen, with an accent tick. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 2.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 3.dp, height = 14.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            letterSpacing = 0.6.sp,
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/**
 * Screen title row with optional subtitle, back button and trailing content.
 * The back arrow is only shown when [onBack] is supplied, so top-level tabs stay
 * clean while secondary screens get an obvious way out.
 */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    eyebrow: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.padding(end = 4.dp)) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Column(Modifier.weight(1f)) {
            if (eyebrow != null) {
                Text(
                    eyebrow.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 2.4.sp,
                )
                Spacer(Modifier.height(2.dp))
            }
            Text(title, style = MaterialTheme.typography.headlineMedium)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (trailing != null) trailing()
    }
}

// ---------------------------------------------------------------------------
// Small pieces
// ---------------------------------------------------------------------------

/** Circular icon badge with a soft accent wash. */
@Composable
fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 42.dp,
    contentDescription: String? = null,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

/** Small statistic tile (icon + value + caption). */
@Composable
fun StatTile(
    icon: ImageVector,
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = coreHairline(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
            Icon(icon, contentDescription = caption, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(10.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                caption,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Rounded filled pill used for chips and tags, with an animated selection. */
@Composable
fun PillChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = LocalCoreMotion.current
    val press = rememberPressScale()
    val haptics = rememberCoreHaptics()
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = motion.tweenOf(motion.short),
        label = "chipBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = motion.tweenOf(motion.short),
        label = "chipFg",
    )
    Surface(
        onClick = {
            haptics.tap()
            onClick()
        },
        shape = RoundedCornerShape(50),
        color = bg,
        interactionSource = press.interactionSource,
        modifier = modifier.pressScale(press),
    ) {
        Text(
            text,
            color = fg,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

/** Friendly empty-state block. */
@Composable
fun EmptyState(icon: ImageVector, title: String, hint: String? = null) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 30.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconBadge(icon, size = 62.dp)
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (hint != null) {
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Horizontal row of quick action buttons. */
@Composable
fun QuickActionRow(actions: List<Pair<ImageVector, String>>, onItemClick: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        actions.forEachIndexed { index, (icon, label) ->
            val press = rememberPressScale()
            val haptics = rememberCoreHaptics()
            Surface(
                onClick = {
                    haptics.tap()
                    onItemClick(index)
                },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = coreHairline(),
                interactionSource = press.interactionSource,
                modifier = Modifier
                    .weight(1f)
                    .pressScale(press),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconBadge(icon, size = 38.dp)
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Simple colored dot used in charts and history grids. */
@Composable
fun StatusDot(color: Color, size: Dp = 12.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
    )
}

/** Quiet text button (e.g. "Not right now"). */
@Composable
fun QuietTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick, modifier = modifier) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Thin divider that reads as a design element, not a line. */
@Composable
fun CoreDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    )
}


// ---------------------------------------------------------------------------
// Entrance motion + app-wide feedback
// ---------------------------------------------------------------------------

/**
 * Gentle one-shot entrance: a short fade with a small rise. Runs on the render
 * thread (graphicsLayer) and collapses to nothing when Reduce motion is on.
 */
@Composable
fun Modifier.coreEnter(): Modifier {
    val motion = LocalCoreMotion.current
    val progress = remember { Animatable(if (motion.enabled) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (motion.enabled) {
            progress.animateTo(1f, tween(durationMillis = motion.medium, easing = motion.emphasized))
        }
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 14.dp.toPx()
    }
}

/** The app-wide snackbar host, installed by the app shell. Null in previews. */
val LocalCoreSnackbarHost = staticCompositionLocalOf<SnackbarHostState?> { null }

/** Shows a short confirmation so every action visibly "did something". */
@Composable
fun rememberCoreToast(): (String) -> Unit {
    val host = LocalCoreSnackbarHost.current
    val scope = rememberCoroutineScope()
    return remember(host, scope) {
        { message: String ->
            if (host != null) {
                scope.launch {
                    host.currentSnackbarData?.dismiss()
                    host.showSnackbar(message, duration = SnackbarDuration.Short)
                }
            }
        }
    }
}

/** Like [rememberCoreToast] but offers an action (for example Undo). */
@Composable
fun rememberCoreToastAction(): (String, String, () -> Unit) -> Unit {
    val host = LocalCoreSnackbarHost.current
    val scope = rememberCoroutineScope()
    return remember(host, scope) {
        { message: String, actionLabel: String, onAction: () -> Unit ->
            if (host != null) {
                scope.launch {
                    host.currentSnackbarData?.dismiss()
                    val result = host.showSnackbar(
                        message = message,
                        actionLabel = actionLabel,
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) onAction()
                }
            }
        }
    }
}
