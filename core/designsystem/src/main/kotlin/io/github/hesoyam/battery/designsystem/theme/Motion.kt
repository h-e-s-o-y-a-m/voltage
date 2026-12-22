package io.github.hesoyam.battery.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween

/**
 * One set of durations and curves for the whole app. Every animation is finite: this is a battery
 * app, so a screen at rest must not keep the display pipeline busy.
 */
object Motion {
    const val SHORT = 150
    const val MEDIUM = 250
    const val LONG = 450
    const val REVEAL = 600

    /** Material 3 "emphasized decelerate": things that enter or change value. */
    val Enter = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** Material 3 "emphasized accelerate": things that leave. */
    val Exit = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /** Gentle at both ends. */
    val Page = CubicBezierEasing(0.35f, 0f, 0.15f, 1f)

    /** A page sliding over the screen it was opened from, or off it. */
    fun <T> page(): FiniteAnimationSpec<T> = tween(340, 0, Page)

    /** The same page under a finger: it has to keep pace with the gesture. */
    fun <T> drag(): FiniteAnimationSpec<T> = tween(340, 0, LinearEasing)

    fun <T> enter(durationMs: Int = MEDIUM, delayMs: Int = 0): FiniteAnimationSpec<T> = tween(durationMs, delayMs, Enter)
    fun <T> exit(durationMs: Int = SHORT): FiniteAnimationSpec<T> = tween(durationMs, 0, Exit)
}
