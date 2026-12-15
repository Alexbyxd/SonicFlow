package com.alexbyxd.sonicflow.ui.player

import com.alexbyxd.sonicflow.ui.color.AlbumColorMapper
import com.alexbyxd.sonicflow.ui.color.AlbumColorRoles
import com.alexbyxd.sonicflow.ui.color.ArtworkPalette
import com.alexbyxd.sonicflow.ui.color.contrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * S21 — every chip shares the same container; selection is carried by the
 * accent content colour and an outline, kept readable on every cover palette.
 */
class PlayerChipPaletteTest {

    private val schemes: List<AlbumColorRoles> = buildList {
        add(AlbumColorMapper.base(dark = true))
        add(AlbumColorMapper.base(dark = false))
        for (seed in listOf(0xFF050505, 0xFFFDFDFB, 0xFFFF2D55, 0xFF00A0FF, 0xFF7F3F00)) {
            val palette = ArtworkPalette(dominant = seed.toInt())
            add(AlbumColorMapper.fromCover(palette, dark = true))
            add(AlbumColorMapper.fromCover(palette, dark = false))
        }
    }

    @Test
    fun `selection never repaints the chip container`() {
        for (roles in schemes) {
            assertEquals(
                roles.surfaceContainerHigh,
                PlayerChipPalette.container(roles, selected = false)
            )
            assertEquals(
                PlayerChipPalette.container(roles, selected = false),
                PlayerChipPalette.container(roles, selected = true)
            )
        }
    }

    @Test
    fun `selected and unselected content and the selected outline stay readable`() {
        for (roles in schemes) {
            val container = PlayerChipPalette.container(roles, selected = false)
            val unselected = PlayerChipPalette.content(roles, selected = false)
            val selected = PlayerChipPalette.content(roles, selected = true)
            val outline = PlayerChipPalette.outline(roles, selected = true)

            assertTrue(
                "unselected content contrast ${contrastRatio(unselected, container)}",
                contrastRatio(unselected, container) >= PlayerChipPalette.MinimumContentContrast - 0.01
            )
            assertTrue(
                "selected content contrast ${contrastRatio(selected, container)}",
                contrastRatio(selected, container) >= PlayerChipPalette.MinimumContentContrast - 0.01
            )
            assertTrue(outline != null)
            assertTrue(
                "selected outline contrast ${contrastRatio(outline!!, container)}",
                contrastRatio(outline, container) >= PlayerChipPalette.MinimumOutlineContrast - 0.01
            )
            assertNull(PlayerChipPalette.outline(roles, selected = false))
        }
    }

    @Test
    fun `the compose bridge applies the same contrast rule`() {
        for (roles in schemes) {
            val container = roles.surfaceContainerHigh
            assertEquals(
                PlayerChipPalette.content(roles, selected = true),
                PlayerChipPalette.contentColor(
                    container = container,
                    content = roles.onSurface,
                    accent = roles.primary,
                    selected = true
                )
            )
            assertEquals(
                PlayerChipPalette.outline(roles, selected = true),
                PlayerChipPalette.outlineColor(
                    container = container,
                    accent = roles.primary,
                    selected = true
                )
            )
        }
    }
}
