package com.alexbyxd.sonicflow.ui.player

import com.alexbyxd.sonicflow.ui.color.AlbumColorMapper
import com.alexbyxd.sonicflow.ui.color.AlbumColorRoles
import com.alexbyxd.sonicflow.ui.color.ArtworkPalette
import com.alexbyxd.sonicflow.ui.color.alphaOf
import com.alexbyxd.sonicflow.ui.color.contrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * S18 — a synced lyric list reads as three states at a glance: the line being
 * sung is the strongest, the lines still to come sit in between and the ones
 * already sung are the dimmest. Every state keeps AA on the theme surface, so
 * the step between them is a legible wash and never unreadable text.
 */
class LyricLinePaletteTest {

    private val darkScheme = AlbumColorMapper.base(dark = true)
    private val lightScheme = AlbumColorMapper.base(dark = false)

    private val schemes: List<AlbumColorRoles> = listOf(darkScheme, lightScheme)

    private fun contrast(color: Int, scheme: AlbumColorRoles): Double =
        contrastRatio(color, scheme.surface)

    @Test
    fun `the line being sung keeps the theme text colour at full strength`() {
        for (scheme in schemes) {
            assertEquals(
                scheme.onSurface,
                LyricLinePalette.original(scheme.onSurface, scheme.surface, LyricLineState.ACTIVE)
            )
            assertEquals(
                scheme.onSurfaceVariant,
                LyricLinePalette.translation(scheme.onSurfaceVariant, scheme.surface, LyricLineState.ACTIVE)
            )
        }
    }

    @Test
    fun `past is dimmer than upcoming and upcoming is dimmer than active`() {
        for (scheme in schemes) {
            for (base in listOf(scheme.onSurface, scheme.onSurfaceVariant)) {
                val active = contrast(
                    LyricLinePalette.stateColor(base, scheme.surface, LyricLineState.ACTIVE), scheme
                )
                val upcoming = contrast(
                    LyricLinePalette.stateColor(base, scheme.surface, LyricLineState.UPCOMING), scheme
                )
                val past = contrast(
                    LyricLinePalette.stateColor(base, scheme.surface, LyricLineState.PAST), scheme
                )

                assertTrue("active $active > upcoming $upcoming", active > upcoming)
                assertTrue("upcoming $upcoming > past $past", upcoming > past)
                // A visible step, not a subtle alpha: each tier is a real jump in contrast.
                assertTrue("upcoming $upcoming vs active $active", upcoming <= active * 0.8)
                assertTrue("past $past vs upcoming $upcoming", past <= upcoming * 0.8)
            }
        }
    }

    @Test
    fun `every state stays AA on the surface for base and cover palettes`() {
        val palettes = listOf(
            ArtworkPalette(dominant = 0xFFFFFFFF.toInt(), vibrant = 0xFFF2F2F2.toInt()),
            ArtworkPalette(dominant = 0xFF0A0A0A.toInt(), vibrant = 0xFF101010.toInt()),
            ArtworkPalette(dominant = 0xFF3B5998.toInt(), vibrant = 0xFFFF6B35.toInt()),
            ArtworkPalette(dominant = 0xFFB3E5FC.toInt(), vibrant = 0xFF00E676.toInt())
        )
        val everyScheme = schemes + palettes.flatMap { palette ->
            listOf(
                AlbumColorMapper.fromCover(palette, dark = true),
                AlbumColorMapper.fromCover(palette, dark = false)
            )
        }

        for (scheme in everyScheme) {
            for (base in listOf(scheme.onSurface, scheme.onSurfaceVariant)) {
                for (state in LyricLineState.entries) {
                    val color = LyricLinePalette.stateColor(base, scheme.surface, state)
                    assertEquals(
                        "state $state must stay opaque so the blurred cover cannot change its contrast",
                        0xFF,
                        alphaOf(color)
                    )
                    assertTrue(
                        "state $state colour ${color.toString(16)} contrast ${contrast(color, scheme)}",
                        contrast(color, scheme) >= LyricLinePalette.MinimumContrastRatio - 0.01
                    )
                }
            }
        }
    }

    @Test
    fun `the state of a line follows the active index`() {
        assertEquals(LyricLineState.PAST, lyricLineState(index = 0, activeIndex = 3))
        assertEquals(LyricLineState.ACTIVE, lyricLineState(index = 3, activeIndex = 3))
        assertEquals(LyricLineState.UPCOMING, lyricLineState(index = 4, activeIndex = 3))
        // Before the first timed line everything is still ahead.
        assertEquals(LyricLineState.UPCOMING, lyricLineState(index = 0, activeIndex = -1))
        // With no timed line at all nothing counts as already sung.
        assertEquals(LyricLineState.UPCOMING, lyricLineState(index = 5, activeIndex = -1))
    }
}
