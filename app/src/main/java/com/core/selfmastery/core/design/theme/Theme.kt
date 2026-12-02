package com.core.selfmastery.core.design.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

// ---------------------------------------------------------------------------
// Shape language: generous, friendly corners. 32dp for sheets/heroes, 18dp for
// the everyday card. Consistent radii are a cheap way to look designed.
// ---------------------------------------------------------------------------
val CoreShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/**
 * Light backgrounds need a darker accent to keep text and icons readable.
 * Blending toward warm ink instead of pure black keeps the gold "gold".
 */
private fun accentForLight(accent: Color): Color = lerp(accent, Color(0xFF1A1408), 0.42f)

/** A container tint that is visible but never competes with content. */
private fun tintOn(accent: Color, background: Color, amount: Float = 0.82f): Color =
    lerp(accent, background, amount)

private fun buildDarkScheme(accent: Color) = darkColorScheme(
    primary = accent,
    onPrimary = MidnightBlack,
    primaryContainer = tintOn(accent, MidnightBlack, 0.80f),
    onPrimaryContainer = lerp(accent, Color.White, 0.18f),
    inversePrimary = accentForLight(accent),
    secondary = MutedGreen,
    onSecondary = MidnightBlack,
    secondaryContainer = tintOn(MutedGreen, MidnightBlack, 0.78f),
    onSecondaryContainer = lerp(MutedGreen, Color.White, 0.20f),
    tertiary = SlateBlue,
    onTertiary = MidnightBlack,
    tertiaryContainer = tintOn(SlateBlue, MidnightBlack, 0.80f),
    onTertiaryContainer = SlateBlue,
    background = MidnightBlack,
    onBackground = TextNightPrimary,
    surface = NightSurface,
    onSurface = TextNightPrimary,
    surfaceVariant = CardNight,
    onSurfaceVariant = TextNightSecondary,
    surfaceContainerLowest = Color(0xFF0D0E12),
    surfaceContainerLow = Color(0xFF13161B),
    surfaceContainer = CardNight,
    surfaceContainerHigh = NightSurfaceHigh,
    surfaceContainerHighest = NightSurfaceHighest,
    surfaceDim = Color(0xFF0B0C10),
    surfaceBright = Color(0xFF2E3540),
    inverseSurface = TextNightPrimary,
    inverseOnSurface = MidnightBlack,
    outline = NightOutline,
    outlineVariant = NightOutlineSoft,
    error = ErrorRed,
    onError = MidnightBlack,
    errorContainer = Color(0xFF3A1F1E),
    onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color(0xCC000000),
)

private fun buildLightScheme(accent: Color) = lightColorScheme(
    primary = accentForLight(accent),
    onPrimary = Color.White,
    primaryContainer = tintOn(accent, DaySurface, 0.74f),
    onPrimaryContainer = accentForLight(accent),
    inversePrimary = accent,
    secondary = lerp(MutedGreen, Color(0xFF0C1A0E), 0.35f),
    onSecondary = Color.White,
    secondaryContainer = tintOn(MutedGreen, DaySurface, 0.80f),
    onSecondaryContainer = lerp(MutedGreen, Color(0xFF0C1A0E), 0.40f),
    tertiary = SteelBlue,
    onTertiary = Color.White,
    tertiaryContainer = tintOn(SlateBlue, DaySurface, 0.78f),
    onTertiaryContainer = lerp(SteelBlue, Color(0xFF1A1408), 0.20f),
    background = DayBackground,
    onBackground = TextDayPrimary,
    surface = DaySurface,
    onSurface = TextDayPrimary,
    surfaceVariant = DaySurfaceAlt,
    onSurfaceVariant = TextDaySecondary,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = DaySurfaceLow,
    surfaceContainer = DaySurfaceAlt,
    surfaceContainerHigh = DaySurfaceHigh,
    surfaceContainerHighest = DaySurfaceHighest,
    surfaceDim = Color(0xFFE8E1D1),
    surfaceBright = Color(0xFFFFFDF8),
    inverseSurface = Color(0xFF22232A),
    inverseOnSurface = SoftIvory,
    outline = DayOutline,
    outlineVariant = DayOutlineSoft,
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    scrim = Color(0x66000000),
)

/**
 * Applies the CORE colour scheme, typography, shapes and motion tokens.
 *
 * @param darkTheme resolved theme (the caller maps SYSTEM/DARK/LIGHT).
 * @param accentColorHex the owner's chosen accent, as `#RRGGBB`.
 * @param reducedMotion when true, every animation collapses to an instant state
 *   change. Compose also respects the system "Remove animations" scale, so this
 *   is a second, explicit switch for the owner.
 */
@Composable
fun CoreTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentColorHex: String = "#2DD4BF",
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val accent = runCatching { Color(android.graphics.Color.parseColor(accentColorHex)) }
        .getOrDefault(CoreTeal)
    val scheme = if (darkTheme) buildDarkScheme(accent) else buildLightScheme(accent)
    val motion = CoreMotion(enabled = !reducedMotion)

    CompositionLocalProvider(LocalCoreMotion provides motion) {
        MaterialTheme(
            colorScheme = scheme,
            typography = CoreTypography,
            shapes = CoreShapes,
            content = content,
        )
    }
}
