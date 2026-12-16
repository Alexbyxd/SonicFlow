package com.alexbyxd.sonicflow.data.lyrics.translate

import com.alexbyxd.sonicflow.data.lyrics.LrcParser
import com.alexbyxd.sonicflow.data.lyrics.LyricLine
import com.alexbyxd.sonicflow.data.lyrics.LyricWord
import com.alexbyxd.sonicflow.data.lyrics.ParsedLyrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricTranslationMapperTest {

    @Test
    fun `a synced translation keeps start and end times and loses word timings`() {
        val source = ParsedLyrics(
            lines = listOf(
                LyricLine(
                    startTimeMs = 1000L,
                    content = "Midnight static",
                    isWordByWord = true,
                    words = listOf(
                        LyricWord("Midnight", 1000L, 400L, 0..7),
                        LyricWord("static", 1500L, 500L, 9..14)
                    ),
                    endTimeMs = 2500L
                ),
                LyricLine(
                    startTimeMs = 3000L,
                    content = "On the radio",
                    isWordByWord = true,
                    words = listOf(
                        LyricWord("On", 3000L, 100L, 0..1),
                        LyricWord("the", 3150L, 100L, 3..5),
                        LyricWord("radio", 3300L, 600L, 7..11)
                    ),
                    endTimeMs = 4500L
                )
            ),
            isSynced = true,
            isWordByWord = true
        )

        val translated = LyricTranslationMapper.apply(
            source,
            "Estática de medianoche\nEn la radio"
        )

        requireNotNull(translated)
        assertTrue(translated.isSynced)
        assertFalse(translated.isWordByWord)
        assertEquals(listOf("Estática de medianoche", "En la radio"), translated.lines.map { it.content })
        assertEquals(listOf(1000L, 3000L), translated.lines.map { it.startTimeMs })
        assertEquals(listOf(2500L, 4500L), translated.lines.map { it.endTimeMs })
        assertTrue(translated.lines.all { !it.isWordByWord && it.words.isEmpty() })
    }

    @Test
    fun `interludes are preserved unchanged while sung lines are translated`() {
        val source = ParsedLyrics(
            lines = listOf(
                LyricLine(1000L, "First line", endTimeMs = 2000L),
                LyricLine(2500L, "♪", isInterlude = true, endTimeMs = 2999L),
                LyricLine(3000L, "Second line", endTimeMs = 4000L)
            ),
            isSynced = true
        )

        val translated = LyricTranslationMapper.apply(source, "Primera línea\nSegunda línea")

        requireNotNull(translated)
        assertEquals(listOf("Primera línea", "♪", "Segunda línea"), translated.lines.map { it.content })
        assertEquals(listOf(1000L, 2500L, 3000L), translated.lines.map { it.startTimeMs })
        assertTrue(translated.lines[1].isInterlude)
        assertEquals(listOf(2000L, 2999L, 4000L), translated.lines.map { it.endTimeMs })
    }

    @Test
    fun `source text skips interludes and joins sung lines with newlines`() {
        val source = ParsedLyrics(
            lines = listOf(
                LyricLine(1000L, "First line", endTimeMs = 2000L),
                LyricLine(2500L, "♪", isInterlude = true, endTimeMs = 2999L),
                LyricLine(3000L, "Second line", endTimeMs = 4000L)
            ),
            isSynced = true
        )

        assertEquals("First line\nSecond line", LyricTranslationMapper.sourceText(source))
    }

    @Test
    fun `a translation with a mismatched line count is rejected`() {
        val source = ParsedLyrics(
            lines = listOf(
                LyricLine(1000L, "First line", endTimeMs = 2000L),
                LyricLine(3000L, "Second line", endTimeMs = 4000L)
            ),
            isSynced = true
        )

        assertNull(LyricTranslationMapper.apply(source, "Solo una línea"))
    }

    @Test
    fun `plain parsed lyrics keep their untimed shape after translation`() {
        val source = LrcParser.parseResult("First line\nSecond line")
        val translated = LyricTranslationMapper.apply(source, "Primera línea\nSegunda línea")

        requireNotNull(translated)
        assertTrue(translated.isUntimed)
        assertEquals(listOf("Primera línea", "Segunda línea"), translated.lines.map { it.content })
    }
}
