package com.alexbyxd.sonicflow.ui.widget

import com.alexbyxd.sonicflow.ui.color.ArtworkPalette
import com.alexbyxd.sonicflow.ui.color.ArtworkPaletteStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T4 (S4) — the media notification and the three widgets are RemoteViews/plain
 * Java consumers: they cannot read Compose colours, so they all ask this one
 * helper which colour to paint from the cover accent. The read-back below is
 * the structural stand-in for the emulator walkthrough: feed the store, then
 * check every out-of-app surface gets a real colour out of it.
 */
class AccentColorsTest {

    @After
    fun tearDown() {
        ArtworkPaletteStore.reset()
    }

    @Test
    fun `with no cover the widgets keep the colours they painted before`() {
        assertNull(ArtworkPaletteStore.accentArgb())

        assertEquals(AccentColors.FallbackWidgetIcon, AccentColors.controlIcon(null))
        assertEquals(AccentColors.FallbackWidgetIcon, AccentColors.progressFill(null))
        assertNull(AccentColors.highlightColor(null))
        assertNull(AccentColors.notificationColor(null))
    }

    @Test
    fun `a cover accent that is already visible is painted unchanged`() {
        val accent = 0xFF4FC3F7.toInt()

        assertEquals(accent, AccentColors.controlIcon(accent))
        assertEquals(accent, AccentColors.progressFill(accent))
        assertEquals(accent, AccentColors.notificationColor(accent))
    }

    @Test
    fun `the accent glow is the accent at partial opacity`() {
        val accent = 0xFF4FC3F7.toInt()

        val glow = AccentColors.highlightColor(accent)

        assertNotNull(glow)
        assertEquals(AccentColors.HighlightAlpha, glow!! ushr 24)
        assertEquals(accent and 0x00FFFFFF, glow and 0x00FFFFFF)
    }

    @Test
    fun `a dark cover accent is lifted so the widgets stay readable`() {
        val nearBlack = 0xFF0A0A14.toInt()

        val painted = AccentColors.controlIcon(nearBlack)

        assertTrue(
            "controls stay visible on the dark widget card",
            AccentColors.relativeLuminance(painted) >= AccentColors.MinimumWidgetIconLuminance
        )
        assertEquals(0xFF, painted ushr 24)
        assertTrue("the cover colour still drives the result", painted != nearBlack)
    }

    @Test
    fun `white and translucent accents come out opaque`() {
        assertEquals(-0x1, AccentColors.controlIcon(0xFFFFFFFF.toInt()))
        assertEquals(-0x1, AccentColors.progressFill(0x80FFFFFF.toInt()))
        assertEquals(
            0xFF4FC3F7.toInt(),
            AccentColors.notificationColor(0x804FC3F7.toInt())
        )
    }

    @Test
    fun `every out-of-app surface paints the accent the store holds`() {
        ArtworkPaletteStore.publish(
            ArtworkPalette(dominant = 0xFF202020.toInt(), vibrant = 0xFF4FC3F7.toInt())
        )

        val accent = ArtworkPaletteStore.accentArgb()

        assertNotNull(accent)
        assertEquals(0xFF4FC3F7.toInt(), AccentColors.notificationColor(accent))
        assertEquals(0xFF4FC3F7.toInt(), AccentColors.progressFill(accent))
        assertEquals(0xFF4FC3F7.toInt(), AccentColors.controlIcon(accent))
        assertEquals(AccentColors.HighlightAlpha, AccentColors.highlightColor(accent)!! ushr 24)
    }
}
