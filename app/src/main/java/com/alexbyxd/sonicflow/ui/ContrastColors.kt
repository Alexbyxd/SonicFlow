package com.alexbyxd.sonicflow.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance

/** Blends two theme colours channel-wise, like CSS `color-mix`. */
internal fun blendColors(from: Color, to: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = from.red + (to.red - from.red) * t,
        green = from.green + (to.green - from.green) * t,
        blue = from.blue + (to.blue - from.blue) * t,
        alpha = from.alpha + (to.alpha - from.alpha) * t
    )
}

/**
 * Resolves a pill/check/badge/tab background that keeps white text at WCAG AA
 * (4.5:1) for any cover palette. Candidates are tried in this order:
 * 1. The first candidate blends the accent 38% of the way toward the
 *    background (`blendColors(accent, background, 0.38f)`, i.e. 62% accent).
 * 2. If contrast with white is still below 4.5:1, blend the accent 55%..100%
 *    of the way into `scrim` in 0.05 steps and take the first passing candidate.
 * 3. If none pass, darken the opaque scrim toward black until white text
 *    reaches 4.5:1.
 */
internal fun accentForWhiteText(accent: Color, background: Color, scrim: Color): Color {
    val opaqueBackground = background.compositeOver(Color.Black)
    fun contrastWithWhite(color: Color): Float {
        val opaqueColor = color.compositeOver(opaqueBackground)
        return 1.05f / (opaqueColor.luminance() + 0.05f)
    }
    val initial = blendColors(accent, background, 0.38f)
    if (contrastWithWhite(initial) >= 4.5f) return initial
    var step = 0.55f
    while (step <= 1f) {
        val candidate = blendColors(accent, scrim, step)
        if (contrastWithWhite(candidate) >= 4.5f) return candidate
        step += 0.05f
    }
    val opaqueScrim = scrim.compositeOver(opaqueBackground)
    var darken = 0.05f
    var fallback = opaqueScrim
    while (contrastWithWhite(fallback) < 4.5f) {
        fallback = if (darken >= 1f) {
            Color.Black
        } else {
            blendColors(opaqueScrim, Color.Black, darken)
        }
        darken += 0.05f
    }
    return fallback
}
