package com.alexbyxd.sonicflow.ui.color

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * T1 — the cover palette must be able to paint the whole interface (S1) with
 * readable text on any surface it derives (S5), including covers that are
 * almost white or almost black, and must fall back to the app base theme when
 * no cover is available (S2).
 */
class AlbumColorMapperTest {

    private val minimumTextContrast = 4.5

    /**
     * Every text role against the surface it is written on. A cover palette is
     * only acceptable when all of these stay readable.
     */
    private fun textPairs(roles: AlbumColorRoles): List<Pair<String, Pair<Int, Int>>> = listOf(
        "onSurface/surface" to (roles.onSurface to roles.surface),
        "onSurface/background" to (roles.onSurface to roles.background),
        "onSurface/surfaceContainerLowest" to (roles.onSurface to roles.surfaceContainerLowest),
        "onSurface/surfaceContainerLow" to (roles.onSurface to roles.surfaceContainerLow),
        "onSurface/surfaceContainer" to (roles.onSurface to roles.surfaceContainer),
        "onSurface/surfaceContainerHigh" to (roles.onSurface to roles.surfaceContainerHigh),
        "onSurface/surfaceContainerHighest" to (roles.onSurface to roles.surfaceContainerHighest),
        "onBackground/background" to (roles.onBackground to roles.background),
        "onSurfaceVariant/surfaceVariant" to (roles.onSurfaceVariant to roles.surfaceVariant),
        "onSurfaceVariant/surface" to (roles.onSurfaceVariant to roles.surface),
        "onPrimary/primary" to (roles.onPrimary to roles.primary),
        "onPrimaryContainer/primaryContainer" to (roles.onPrimaryContainer to roles.primaryContainer),
        "onSecondary/secondary" to (roles.onSecondary to roles.secondary),
        "onSecondaryContainer/secondaryContainer" to (roles.onSecondaryContainer to roles.secondaryContainer),
        "onTertiary/tertiary" to (roles.onTertiary to roles.tertiary),
        "onTertiaryContainer/tertiaryContainer" to (roles.onTertiaryContainer to roles.tertiaryContainer)
    )

    private fun assertReadable(label: String, roles: AlbumColorRoles) {
        for ((name, pair) in textPairs(roles)) {
            val ratio = contrastRatio(pair.first, pair.second)
            assertTrue(
                "$label: $name has ${"%.2f".format(ratio)}:1, below the readable $minimumTextContrast:1",
                ratio >= minimumTextContrast
            )
        }
    }

    private fun assertEveryRoleOpaque(label: String, roles: AlbumColorRoles) {
        for ((name, argb) in roles.asMap()) {
            assertEquals("$label: $name must be an opaque colour", 255, alphaOf(argb))
        }
    }

    @Test
    fun `a near black cover still produces readable text`() {
        for (dark in listOf(true, false)) {
            val roles = AlbumColorMapper.fromCover(ArtworkPalette(dominant = 0xFF050505.toInt()), dark)
            assertReadable("near black cover dark=$dark", roles)
            assertEveryRoleOpaque("near black cover dark=$dark", roles)
        }
    }

    @Test
    fun `a near white cover still produces readable text`() {
        for (dark in listOf(true, false)) {
            val roles = AlbumColorMapper.fromCover(ArtworkPalette(dominant = 0xFFFDFDFB.toInt()), dark)
            assertReadable("near white cover dark=$dark", roles)
            assertEveryRoleOpaque("near white cover dark=$dark", roles)
        }
    }

    @Test
    fun `the light theme stays light and the dark theme stays dark on any cover`() {
        for (seed in listOf(0xFF050505.toInt(), 0xFFFDFDFB.toInt(), 0xFFFF2D55.toInt(), 0xFF00A0FF.toInt())) {
            val light = AlbumColorMapper.fromCover(ArtworkPalette(dominant = seed), dark = false)
            val dark = AlbumColorMapper.fromCover(ArtworkPalette(dominant = seed), dark = true)

            assertTrue("light surface for seed $seed must stay light", relativeLuminance(light.surface) > 0.5)
            assertTrue("dark surface for seed $seed must stay dark", relativeLuminance(dark.surface) < 0.2)
            assertReadable("light seed $seed", light)
            assertReadable("dark seed $seed", dark)
        }
    }

    @Test
    fun `a saturated mid tone cover keeps its hue in the primary role`() {
        val seed = 0xFFFF2D55.toInt()
        val seedHue = argbToHsl(seed)[0]

        for (dark in listOf(true, false)) {
            val roles = AlbumColorMapper.fromCover(ArtworkPalette(dominant = seed), dark)
            val primaryHue = argbToHsl(roles.primary)[0]
            val distance = abs(primaryHue - seedHue).let { minOf(it, 360f - it) }
            assertTrue("dark=$dark: primary hue $primaryHue drifted from the cover hue $seedHue", distance < 15f)
            assertReadable("saturated mid tone dark=$dark", roles)
        }
    }

    @Test
    fun `a vibrant swatch drives the accent hue when the dominant one is achromatic`() {
        val roles = AlbumColorMapper.fromCover(
            ArtworkPalette(dominant = 0xFF101010.toInt(), vibrant = 0xFF1E90FF.toInt()),
            dark = true
        )
        val vibrantHue = argbToHsl(0xFF1E90FF.toInt())[0]
        val primaryHue = argbToHsl(roles.primary)[0]
        val distance = abs(primaryHue - vibrantHue).let { minOf(it, 360f - it) }
        assertTrue("primary hue $primaryHue must follow the vibrant swatch $vibrantHue", distance < 15f)
    }

    @Test
    fun `a cover tone that would otherwise be unreadable is corrected`() {
        // Pure component-level extremes: every one of these makes a naive
        // tone-on-tone scheme fail on at least one text pair.
        val hostileSeeds = listOf(
            0xFF0000FF.toInt(), // saturated blue: the darkest primary tone
            0xFFFFF200.toInt(), // saturated yellow: the lightest text tone
            0xFF808080.toInt(), // mid grey: neither light nor dark
            0xFF7F3F00.toInt()  // muddy brown
        )
        for (seed in hostileSeeds) {
            for (dark in listOf(true, false)) {
                val roles = AlbumColorMapper.fromCover(ArtworkPalette(dominant = seed), dark)
                assertReadable("hostile seed $seed dark=$dark", roles)
            }
        }
    }

    @Test
    fun `every hue and saturation keeps text readable`() {
        var hue = 0
        while (hue < 360) {
            for (saturation in listOf(0f, 0.2f, 0.55f, 1f)) {
                for (lightness in listOf(0f, 0.03f, 0.5f, 0.97f, 1f)) {
                    val seed = hslToArgb(hue.toFloat(), saturation, lightness)
                    for (dark in listOf(true, false)) {
                        val roles = AlbumColorMapper.fromCover(ArtworkPalette(dominant = seed), dark)
                        assertReadable("h=$hue s=$saturation l=$lightness dark=$dark", roles)
                        assertTrue(
                            "outline must be visible on the surface (h=$hue l=$lightness dark=$dark)",
                            contrastRatio(roles.outline, roles.surface) >= 3.0
                        )
                    }
                }
            }
            hue += 15
        }
    }

    @Test
    fun `no cover falls back to the app base roles`() {
        for (dark in listOf(true, false)) {
            val fallback = AlbumColorMapper.fromCover(ArtworkPalette(), dark)
            assertEquals(AlbumColorMapper.base(dark), fallback)
            assertReadable("base roles dark=$dark", fallback)
            assertEveryRoleOpaque("base roles dark=$dark", fallback)
        }
        assertNotEquals(AlbumColorMapper.base(dark = true), AlbumColorMapper.base(dark = false))
    }

    @Test
    fun `the base roles keep the app base scheme instead of the cover`() {
        val baseDark = AlbumColorMapper.base(dark = true)
        val coverDark = AlbumColorMapper.fromCover(ArtworkPalette(dominant = 0xFFFF2D55.toInt()), dark = true)
        assertNotEquals(baseDark.primary, coverDark.primary)
        assertNotEquals(baseDark.surface, coverDark.surface)
    }

    @Test
    fun `blending the base into the cover follows the animation weight`() {
        val base = AlbumColorMapper.base(dark = true)
        val cover = AlbumColorMapper.fromCover(ArtworkPalette(dominant = 0xFF1E90FF.toInt()), dark = true)

        assertEquals(base, base.blend(cover, 0f))
        assertEquals(cover, base.blend(cover, 1f))
        val half = base.blend(cover, 0.5f)
        assertNotEquals(base.primary, half.primary)
        assertNotEquals(cover.primary, half.primary)
        assertReadable("half blended roles", half)
    }

    @Test
    fun `the accent colour of a cover palette is the vibrant swatch`() {
        assertEquals(0xFF1E90FF.toInt(), ArtworkPalette(0xFF101010.toInt(), 0xFF1E90FF.toInt()).accent)
        assertEquals(0xFF101010.toInt(), ArtworkPalette(0xFF101010.toInt()).accent)
        assertEquals(null, ArtworkPalette().accent)
        assertTrue(ArtworkPalette(0xFF101010.toInt()).hasCover)
        assertTrue(!ArtworkPalette().hasCover)
    }
}
