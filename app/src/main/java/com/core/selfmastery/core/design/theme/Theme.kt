package com.core.selfmastery.core.design.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private fun buildDarkScheme(accent: Color) = darkColorScheme(
    primary = accent,
    onPrimary = MidnightBlack,
    primaryContainer = DeepGold.copy(alpha = 0.18f),
    onPrimaryContainer = accent,
    secondary = MutedGreen,
    onSecondary = MidnightBlack,
    secondaryContainer = MutedGreen.copy(alpha = 0.20f),
    onSecondaryContainer = MutedGreen,
    tertiary = WarmGold,
    onTertiary = MidnightBlack,
    background = MidnightBlack,
    onBackground = TextNightPrimary,
    surface = NightSurface,
    onSurface = TextNightPrimary,
    surfaceVariant = CardNight,
    onSurfaceVariant = TextNightSecondary,
    surfaceContainer = CardNight,
    surfaceContainerHigh = NightSurfaceHigh,
    surfaceContainerHighest = NightSurfaceHigh,
    outline = NightOutline,
    outlineVariant = NightOutline,
    error = ErrorRed,
    onError = MidnightBlack,
    errorContainer = ErrorRed.copy(alpha = 0.16f),
    onErrorContainer = ErrorRed,
)

private fun buildLightScheme(accent: Color) = lightColorScheme(
    primary = if (accent == SoftIvory) DeepGold else accent,
    onPrimary = MidnightBlack,
    primaryContainer = accent.copy(alpha = 0.16f),
    onPrimaryContainer = if (accent == SoftIvory) DeepGold else accent,
    secondary = MutedGreen,
    onSecondary = MidnightBlack,
    secondaryContainer = MutedGreen.copy(alpha = 0.16f),
    onSecondaryContainer = MutedGreen,
    tertiary = DeepGold,
    onTertiary = MidnightBlack,
    background = DayBackground,
    onBackground = TextDayPrimary,
    surface = DaySurface,
    onSurface = TextDayPrimary,
    surfaceVariant = DaySurfaceAlt,
    onSurfaceVariant = TextDaySecondary,
    surfaceContainer = DaySurfaceAlt,
    surfaceContainerHigh = DaySurfaceAlt,
    surfaceContainerHighest = DaySurfaceAlt,
    outline = DayOutline,
    outlineVariant = DayOutline,
    error = ErrorRed,
    onError = MidnightBlack,
    errorContainer = ErrorRed.copy(alpha = 0.14f),
    onErrorContainer = ErrorRed,
)

@Composable
fun CoreTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentColorHex: String = "#F5C542",
    content: @Composable () -> Unit,
) {
    val accent = runCatching { Color(android.graphics.Color.parseColor(accentColorHex)) }
        .getOrDefault(PrimaryYellow)
    val scheme = if (darkTheme) buildDarkScheme(accent) else buildLightScheme(accent)
    MaterialTheme(
        colorScheme = scheme,
        typography = CoreTypography,
        content = content,
    )
}
