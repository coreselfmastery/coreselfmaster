package com.core.selfmastery.core.design.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Central motion tokens for the whole app.
 *
 * Two reasons this exists instead of sprinkling durations everywhere:
 *  1. Consistency — every animation shares the same expressive curve, so the app
 *     feels like one product instead of thirty screens.
 *  2. Accessibility / low-end devices — when the owner enables "Reduce motion",
 *     [enabled] becomes false and every duration collapses to zero. Compose then
 *     jumps straight to the end state, which costs no frames on a Galaxy A23.
 *
 * Compose already honours the system "Remove animations" developer/accessibility
 * setting through its [androidx.compose.ui.MotionDurationScale]; this class adds an
 * explicit in-app switch on top of that.
 */
data class CoreMotion(
    val enabled: Boolean = true,
    /** Reserved for instant state changes (colour swaps, selection). */
    val instant: Int = 0,
    /** Small feedback: chip selection, press, icon fades. */
    val short: Int = 150,
    /** Default enter/exit of content and cards. */
    val medium: Int = 260,
    /** Hero and progress animations that should feel deliberate. */
    val long: Int = 480,
    /** Material 3 "emphasized" curve: quick off the mark, gentle landing. */
    val emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f),
    /** Standard curve for symmetric enter/exit. */
    val standard: Easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f),
) {
    /** Returns [base] milliseconds, or 0 when motion is disabled. */
    fun ms(base: Int): Int = if (enabled) base else 0

    /** A tween that automatically collapses to an instant snap when motion is off. */
    fun <T> tweenOf(base: Int, easing: Easing = standard): FiniteAnimationSpec<T> =
        if (enabled) tween(durationMillis = base, easing = easing) else snap()
}

/**
 * Provides the active [CoreMotion] to every composable. [CoreTheme] installs the
 * real value; the default keeps previews and tests animating normally.
 */
val LocalCoreMotion = staticCompositionLocalOf { CoreMotion() }
