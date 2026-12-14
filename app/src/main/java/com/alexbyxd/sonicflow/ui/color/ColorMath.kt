package com.alexbyxd.sonicflow.ui.color

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/*
 * Pure Kotlin colour maths: no Android framework or Compose types, so the
 * artwork theme can be unit tested on the JVM (`app/src/test`).
 */

/** Alpha channel of an ARGB colour. */
fun alphaOf(argb: Int): Int = (argb ushr 24) and 0xFF

/** Red channel of an ARGB colour. */
fun redOf(argb: Int): Int = (argb ushr 16) and 0xFF

/** Green channel of an ARGB colour. */
fun greenOf(argb: Int): Int = (argb ushr 8) and 0xFF

/** Blue channel of an ARGB colour. */
fun blueOf(argb: Int): Int = argb and 0xFF

/** Packs four 0..255 channels into an ARGB colour. */
fun argbOf(alpha: Int, red: Int, green: Int, blue: Int): Int =
    (alpha.coerceIn(0, 255) shl 24) or
        (red.coerceIn(0, 255) shl 16) or
        (green.coerceIn(0, 255) shl 8) or
        blue.coerceIn(0, 255)

/**
 * HSL of an ARGB colour as `[hue 0..360, saturation 0..1, lightness 0..1]`.
 * An achromatic colour has hue 0 and saturation 0.
 */
fun argbToHsl(argb: Int): FloatArray {
    val red = redOf(argb) / 255f
    val green = greenOf(argb) / 255f
    val blue = blueOf(argb) / 255f
    val maximum = maxOf(red, green, blue)
    val minimum = minOf(red, green, blue)
    val delta = maximum - minimum
    val lightness = (maximum + minimum) / 2f
    if (delta == 0f) return floatArrayOf(0f, 0f, lightness)

    val saturation = delta / (1f - abs(2f * lightness - 1f))
    var hue = when (maximum) {
        red -> ((green - blue) / delta) % 6f
        green -> (blue - red) / delta + 2f
        else -> (red - green) / delta + 4f
    } * 60f
    if (hue < 0f) hue += 360f
    return floatArrayOf(hue, saturation.coerceIn(0f, 1f), lightness)
}

/** Builds an ARGB colour from hue (degrees), saturation and lightness. */
fun hslToArgb(hue: Float, saturation: Float, lightness: Float, alpha: Int = 255): Int {
    val normalizedHue = ((hue % 360f) + 360f) % 360f
    val chroma = (1f - abs(2f * lightness.coerceIn(0f, 1f) - 1f)) * saturation.coerceIn(0f, 1f)
    val second = chroma * (1f - abs((normalizedHue / 60f) % 2f - 1f))
    val offset = lightness.coerceIn(0f, 1f) - chroma / 2f
    val (red, green, blue) = when {
        normalizedHue < 60f -> Triple(chroma, second, 0f)
        normalizedHue < 120f -> Triple(second, chroma, 0f)
        normalizedHue < 180f -> Triple(0f, chroma, second)
        normalizedHue < 240f -> Triple(0f, second, chroma)
        normalizedHue < 300f -> Triple(second, 0f, chroma)
        else -> Triple(chroma, 0f, second)
    }
    return argbOf(
        alpha = alpha,
        red = channel(red + offset),
        green = channel(green + offset),
        blue = channel(blue + offset)
    )
}

private fun channel(value: Float): Int = (value * 255f).roundToInt().coerceIn(0, 255)

/**
 * WCAG 2.1 relative luminance of an ARGB colour, ignoring alpha: the scale the
 * readable-text rule of thumb (4.5:1) is defined on.
 */
fun relativeLuminance(argb: Int): Double {
    fun linear(value: Int): Double {
        val channel = value / 255.0
        return if (channel <= 0.03928) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * linear(redOf(argb)) +
        0.7152 * linear(greenOf(argb)) +
        0.0722 * linear(blueOf(argb))
}

/** WCAG contrast ratio between two colours, always `>= 1`. */
fun contrastRatio(first: Int, second: Int): Double {
    val firstLuminance = relativeLuminance(first)
    val secondLuminance = relativeLuminance(second)
    val lighter = max(firstLuminance, secondLuminance)
    val darker = min(firstLuminance, secondLuminance)
    return (lighter + 0.05) / (darker + 0.05)
}

/** Interpolates two ARGB colours per channel; [fraction] is clamped to `0..1`. */
fun lerpArgb(from: Int, to: Int, fraction: Float): Int {
    val t = fraction.coerceIn(0f, 1f)
    fun blend(fromChannel: Int, toChannel: Int): Int =
        (fromChannel + (toChannel - fromChannel) * t).roundToInt().coerceIn(0, 255)
    return argbOf(
        alpha = blend(alphaOf(from), alphaOf(to)),
        red = blend(redOf(from), redOf(to)),
        green = blend(greenOf(from), greenOf(to)),
        blue = blend(blueOf(from), blueOf(to))
    )
}

/**
 * Returns [foreground] adjusted — same hue, lightness stepped away from
 * [background] — until it reaches [minimumRatio] against it.
 *
 * The extremes are always reachable: white on a dark background and black on a
 * light one each clear 4.5:1 for every background in the other half of the
 * luminance range, and their ranges overlap, so no cover colour can produce
 * unreadable text. Colours that already comply are returned untouched.
 */
fun ensureContrast(foreground: Int, background: Int, minimumRatio: Double): Int {
    if (contrastRatio(foreground, background) >= minimumRatio) return foreground

    val white = argbOf(alpha = alphaOf(foreground), red = 255, green = 255, blue = 255)
    val black = argbOf(alpha = alphaOf(foreground), red = 0, green = 0, blue = 0)
    // 0.18 sits inside the overlap where both extremes clear 4.5:1.
    val lighten = relativeLuminance(background) < 0.18
    val extreme = if (lighten) white else black

    val hsl = argbToHsl(foreground)
    val step = if (lighten) 0.02f else -0.02f
    var lightness = hsl[2]
    while (lightness > 0f && lightness < 1f) {
        lightness = (lightness + step).coerceIn(0f, 1f)
        val candidate = hslToArgb(hsl[0], hsl[1], lightness, alphaOf(foreground))
        if (contrastRatio(candidate, background) >= minimumRatio) return candidate
    }
    return extreme
}
