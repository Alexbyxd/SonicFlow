package com.alexbyxd.sonicflow.ui.artwork

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * S19 — a catalogue row draws a 54 dp thumbnail. Decoding the full-size cover
 * for every row that scrolls into the viewport is what kept the decoders and
 * the GPU busy during the scroll, so the decode is bounded to the thumbnail
 * size by subsampling down to the smallest power of two that still covers it
 * and scaling the remainder.
 */
class SongArtworkDownscaleTest {

    @Test
    fun `a cover smaller than the thumbnail is decoded as it is`() {
        assertEquals(1, SongArtworkDownscale.sampleSizeFor(120, 120, 192))
        assertNull(SongArtworkDownscale.scaledSizeFor(120, 120, 192))
    }

    @Test
    fun `a square cover samples down to the largest power of two that still covers the target`() {
        // 1000 -> 500 -> 250 -> 125: 125 is below 192, so 4 is the last good step.
        assertEquals(4, SongArtworkDownscale.sampleSizeFor(1000, 1000, 192))
        assertEquals(192 to 192, SongArtworkDownscale.scaledSizeFor(250, 250, 192))
    }

    @Test
    fun `a wide cover subsamples on its longest side and keeps its aspect ratio`() {
        assertEquals(16, SongArtworkDownscale.sampleSizeFor(4000, 3000, 192))

        // 4000x3000 sampled by 16 is 250x188: scaled down to 192x144.
        assertEquals(192 to 144, SongArtworkDownscale.scaledSizeFor(250, 188, 192))
    }

    @Test
    fun `a cover exactly on the target is neither subsampled nor scaled`() {
        assertEquals(1, SongArtworkDownscale.sampleSizeFor(192, 192, 192))
        assertNull(SongArtworkDownscale.scaledSizeFor(192, 192, 192))
    }

    @Test
    fun `the sample size never drops the longest side below the target`() {
        val samples = listOf(1, 2, 3, 64, 191, 192, 193, 384, 385, 5000)
        val targets = listOf(1, 32, 64, 96, 192, 288)

        for (longest in samples) {
            for (target in targets) {
                val sample = SongArtworkDownscale.sampleSizeFor(longest, longest / 2, target)
                assertEquals("$longest/$target", 0, sample and (sample - 1))
                if (longest > target) {
                    assert(sample > 1 || longest / 2 < target) { "$longest/$target -> $sample" }
                    assert(longest / sample >= target) { "$longest/$target -> $sample" }
                } else {
                    assertEquals(1, sample)
                }
            }
        }
    }

    @Test
    fun `an image with no bounds is left to the decoder`() {
        assertEquals(1, SongArtworkDownscale.sampleSizeFor(0, 0, 192))
        assertEquals(1, SongArtworkDownscale.sampleSizeFor(-1, 500, 192))
        assertNull(SongArtworkDownscale.scaledSizeFor(0, 500, 192))
        assertNull(SongArtworkDownscale.scaledSizeFor(500, -1, 192))
    }

    @Test
    fun `a nonsense target still decodes a usable single pixel`() {
        // The target is clamped to one pixel instead of dividing by zero.
        assertEquals(64, SongArtworkDownscale.sampleSizeFor(64, 64, 0))

        val scaled = SongArtworkDownscale.scaledSizeFor(64, 32, 0)
        assertEquals(1 to 1, scaled)
    }
}
