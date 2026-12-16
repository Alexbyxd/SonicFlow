package com.alexbyxd.sonicflow.ui.home

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.alexbyxd.sonicflow.ui.accentForWhiteText
import com.alexbyxd.sonicflow.ui.blendColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T15 — the single shared accentForWhiteText must measure contrast on the
 * opaque composite and must never return a color that leaves white text below
 * WCAG AA (4.5:1).
 */
class AccentContrastTest {

    private fun contrastWithWhite(color: Color): Float =
        1.05f / (color.luminance() + 0.05f)

    private fun compositedContrastWithWhite(color: Color, background: Color): Float {
        val opaqueBackground = background.compositeOver(Color.Black)
        return contrastWithWhite(color.compositeOver(opaqueBackground))
    }

    @Test
    fun `opaque theme like colors keep the first candidate when it already passes`() {
        val accent = Color(0xFF2A1A3A)
        val background = Color(0xFF121212)
        val scrim = Color.Black
        val expected = blendColors(accent, background, 0.38f)

        val result = accentForWhiteText(accent, background, scrim)
        assertEquals("should keep the initial 0.38 blend", expected, result)
        assertTrue(
            "returned $result with contrast ${contrastWithWhite(result)}",
            contrastWithWhite(result) >= 4.5f
        )
    }

    @Test
    fun `a failing scrim still returns a color with at least 4_5 to 1 against white`() {
        val accent = Color(0xFFFFE082)
        val background = Color.White
        val scrims = listOf(
            Color(0xFF9E9E9E),
            Color.White.copy(alpha = 0.1f)
        )

        for (scrim in scrims) {
            val result = accentForWhiteText(accent, background, scrim)
            val ratio = compositedContrastWithWhite(result, background)
            assertTrue(
                "with scrim $scrim returned $result with contrast $ratio",
                ratio >= 4.5f
            )
        }
    }

    private data class TranslucentCase(
        val label: String,
        val accent: Color,
        val background: Color,
        val scrim: Color
    )

    @Test
    fun `translucent accent and background are measured on their opaque composite`() {
        val cases = listOf(
            TranslucentCase("translucent accent", Color.Black.copy(alpha = 0f), Color.White, Color(0xFF101010)),
            TranslucentCase(
                "translucent background",
                Color.Black.copy(alpha = 0f),
                Color.White.copy(alpha = 0.6f),
                Color(0xFF101010)
            )
        )

        for ((label, accent, background, scrim) in cases) {
            val result = accentForWhiteText(accent, background, scrim)
            val ratio = compositedContrastWithWhite(result, background)
            assertTrue(
                "$label returned $result with contrast $ratio",
                ratio >= 4.5f
            )
        }
    }
}
