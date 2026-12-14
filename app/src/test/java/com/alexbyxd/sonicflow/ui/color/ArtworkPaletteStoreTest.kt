package com.alexbyxd.sonicflow.ui.color

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The API the media notification and the three widgets consume (S4): one accent
 * per cover, readable from plain Java, and no colour at all until a cover is
 * known so those surfaces can keep their own default.
 */
class ArtworkPaletteStoreTest {

    @After
    fun tearDown() {
        ArtworkPaletteStore.reset()
    }

    @Test
    fun `no cover exposes no accent and asks for the base theme`() {
        assertNull(ArtworkPaletteStore.accentArgb())
        assertFalse(ArtworkPaletteStore.current().hasCover)
        assertEquals(ArtworkPalette.Empty, ArtworkPaletteStore.palette.value)
    }

    @Test
    fun `a published cover exposes its vibrant swatch as the accent`() {
        ArtworkPaletteStore.publish(ArtworkPalette(dominant = 0xFF101010.toInt(), vibrant = 0xFF1E90FF.toInt()))

        assertEquals(0xFF1E90FF.toInt(), ArtworkPaletteStore.accentArgb())
        assertTrue(ArtworkPaletteStore.current().hasCover)
        assertEquals(0xFF101010.toInt(), ArtworkPaletteStore.current().dominant)
    }

    @Test
    fun `a cover without a vibrant swatch uses its dominant colour as the accent`() {
        ArtworkPaletteStore.publish(ArtworkPalette(dominant = 0xFF3B5998.toInt()))

        assertEquals(0xFF3B5998.toInt(), ArtworkPaletteStore.accentArgb())
    }

    @Test
    fun `resetting drops the accent so the notification can fall back`() {
        ArtworkPaletteStore.publish(ArtworkPalette(dominant = 0xFF3B5998.toInt()))

        ArtworkPaletteStore.reset()

        assertNull(ArtworkPaletteStore.accentArgb())
        assertFalse(ArtworkPaletteStore.palette.value.hasCover)
    }
}
