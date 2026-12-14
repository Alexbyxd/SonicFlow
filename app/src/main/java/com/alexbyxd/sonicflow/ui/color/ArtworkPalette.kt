package com.alexbyxd.sonicflow.ui.color

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The colours the cover of the song in playback offers the app: the dominant
 * swatch of the artwork and, when the cover has one, a vibrant swatch.
 *
 * `dominant == null` means "no cover available", which is the single signal the
 * theme uses to fall back to the app base scheme (S2).
 */
data class ArtworkPalette(
    val dominant: Int? = null,
    val vibrant: Int? = null
) {
    val hasCover: Boolean get() = dominant != null

    /**
     * The one accent colour the notification and the widgets paint with (S4).
     * `null` until a cover has been resolved.
     */
    val accent: Int? get() = vibrant ?: dominant

    companion object {
        /** No cover has been decoded yet: the theme shows the app base scheme. */
        val Empty = ArtworkPalette()
    }
}

/**
 * Process-wide single source of truth for the cover palette (S1, S2).
 *
 * It lives outside the ViewModel and outside Compose on purpose: the theme, the
 * media notification and the three widgets all read the same value, so the
 * whole app (and its surfaces outside an activity) follows the same cover. The
 * palette is written once per artist work on a worker thread and is kept when
 * the last song stops, so the interface keeps its colours while paused.
 *
 * Widgets and the notification, which are plain Java/XML consumers, read the
 * accent with [ArtworkPaletteStore.accentArgb].
 */
object ArtworkPaletteStore {

    private val _palette = MutableStateFlow(ArtworkPalette.Empty)

    /** Observable palette: `SonicFlowTheme` collects this and nothing else. */
    val palette: StateFlow<ArtworkPalette> = _palette.asStateFlow()

    /** Latest palette, for non-Compose callers. */
    @JvmStatic
    fun current(): ArtworkPalette = _palette.value

    /** Accent ARGB for the notification and the widgets; `null` while no cover is known. */
    @JvmStatic
    fun accentArgb(): Int? = _palette.value.accent

    /**
     * Publishes the palette of a freshly decoded cover. Called off the main
     * thread; a cover that fails to decode never reaches here, so the previous
     * palette stays in place instead of flashing to the base scheme.
     */
    @JvmStatic
    fun publish(palette: ArtworkPalette) {
        _palette.value = palette
    }

    /** Drops the palette; only for tests and explicit "forget the artwork" flows. */
    fun reset() {
        _palette.value = ArtworkPalette.Empty
    }
}
