package com.alexbyxd.sonicflow.ui.artwork

import kotlin.math.roundToInt

/**
 * S19: how much a cover has to be subsampled before it is decoded for a
 * catalogue row.
 *
 * A 54 dp thumbnail never needs the full-size cover: decoding it costs ~10 ms
 * of CPU and a hardware-bitmap upload per row, which is what kept the decoders
 * saturated during a fast scroll. [sampleSizeFor] picks the `inSampleSize` the
 * bitmap factory wants (a power of two, the largest one that still leaves the
 * longest side at or above the target) and [scaledSizeFor] the exact size the
 * sampled bitmap is then scaled to, so the cached thumbnail has a bounded and
 * predictable footprint.
 *
 * Pure Kotlin so the rules run in plain JVM unit tests.
 */
object SongArtworkDownscale {

    /**
     * The `inSampleSize` for a source of [sourceWidth] x [sourceHeight] drawn
     * at [targetPx] on its longest side. `1` means "decode as it is".
     */
    fun sampleSizeFor(sourceWidth: Int, sourceHeight: Int, targetPx: Int): Int {
        if (sourceWidth <= 0 || sourceHeight <= 0) return 1
        val target = targetPx.coerceAtLeast(1)
        val longest = maxOf(sourceWidth, sourceHeight)
        if (longest <= target) return 1
        var sample = 1
        while (longest / (sample * 2) >= target) sample *= 2
        return sample
    }

    /**
     * The size the sampled bitmap has to be scaled to so its longest side is
     * [targetPx], keeping the aspect ratio, or `null` when it already fits.
     */
    fun scaledSizeFor(sourceWidth: Int, sourceHeight: Int, targetPx: Int): Pair<Int, Int>? {
        if (sourceWidth <= 0 || sourceHeight <= 0) return null
        val target = targetPx.coerceAtLeast(1)
        val longest = maxOf(sourceWidth, sourceHeight)
        if (longest <= target) return null
        val scale = target.toFloat() / longest
        val width = (sourceWidth * scale).roundToInt().coerceAtLeast(1)
        val height = (sourceHeight * scale).roundToInt().coerceAtLeast(1)
        return width to height
    }
}
