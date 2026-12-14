package com.alexbyxd.sonicflow.ui.player

import com.alexbyxd.sonicflow.ui.color.contrastRatio
import com.alexbyxd.sonicflow.ui.color.lerpArgb

/**
 * S18 — the three visual states a line of synced lyrics can be in: already
 * sung, being sung right now, and still to come.
 */
enum class LyricLineState {
    PAST,
    ACTIVE,
    UPCOMING
}

/** State of [index] for the line the player is currently on ([activeIndex]). */
fun lyricLineState(index: Int, activeIndex: Int): LyricLineState = when {
    index < activeIndex -> LyricLineState.PAST
    index == activeIndex -> LyricLineState.ACTIVE
    else -> LyricLineState.UPCOMING
}

/**
 * S18 colour rules for the lyric states, pure ARGB so they run in plain JVM
 * tests. Nothing here touches size, weight or padding: the three states are a
 * wash of the theme's own text colour towards the surface it sits on, which is
 * what keeps the list from re-laying out when the active line changes (S12).
 *
 * How the hierarchy is built:
 *
 * - [LyricLineState.ACTIVE] keeps the role untouched, so the line being sung is
 *   the brightest text the theme has (a near-white in the dark scheme, the
 *   strongest ink in the light one).
 * - The other two states wash the colour a share of the way towards the
 *   surface. The shares are taken from the *readable headroom* of the role —
 *   the largest wash that still clears AA on that surface — instead of from a
 *   fixed alpha. A fixed alpha collapses the two states on a theme whose
 *   secondary ink is already close to the limit (the light scheme), while
 *   scaling by the headroom keeps `active > upcoming > past` in every theme and
 *   every cover palette, and keeps all three readable.
 * - The result is opaque: the blurred cover behind the lyrics can no longer
 *   shift the text's contrast the way a translucent colour would.
 */
object LyricLinePalette {

    /** WCAG AA for body text: the floor no state is allowed to sink below. */
    const val MinimumContrastRatio: Double = 4.5

    /** Share of the headroom a line still to come gives up. */
    const val UpcomingWashShare: Float = 0.45f

    /** Colour of an original lyric line in [state]. */
    fun original(contentColor: Int, surfaceColor: Int, state: LyricLineState): Int =
        stateColor(contentColor, surfaceColor, state)

    /** Colour of the translation line under an original in [state]. */
    fun translation(contentSecondary: Int, surfaceColor: Int, state: LyricLineState): Int =
        stateColor(contentSecondary, surfaceColor, state)

    /**
     * [base] washed towards [surface] by the share its [state] gives up, never
     * past the AA floor. [LyricLineState.ACTIVE] returns [base] untouched.
     */
    fun stateColor(base: Int, surface: Int, state: LyricLineState): Int {
        if (state == LyricLineState.ACTIVE) return base
        val headroom = readableWashHeadroom(base, surface)
        val share = if (state == LyricLineState.PAST) 1f else UpcomingWashShare
        val wash = headroom * share
        return if (wash <= 0f) base else lerpArgb(base, surface, wash)
    }

    /**
     * Largest fraction of the way from [base] to [surface] that still leaves
     * the colour at [minimumRatio] against [surface]. Zero when [base] is
     * already at or below the floor: there is no room to wash it further
     * without making it unreadable, so the caller must leave it alone.
     */
    fun readableWashHeadroom(
        base: Int,
        surface: Int,
        minimumRatio: Double = MinimumContrastRatio
    ): Float {
        if (contrastRatio(base, surface) <= minimumRatio) return 0f
        var low = 0f
        var high = 1f
        repeat(24) {
            val mid = (low + high) / 2f
            if (contrastRatio(lerpArgb(base, surface, mid), surface) >= minimumRatio) {
                low = mid
            } else {
                high = mid
            }
        }
        return low
    }
}
