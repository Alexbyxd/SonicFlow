package com.alexbyxd.sonicflow.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun `lrc with line timestamps is synced and exposes start and end times`() {
        val lrc = """
            [00:01.00] First line
            [00:03.50] Second line
            [00:06.00] Third line
        """.trimIndent()

        val parsed = LrcParser.parseResult(lrc)

        assertTrue(parsed.isSynced)
        assertFalse(parsed.isUntimed)
        assertFalse(parsed.isWordByWord)
        assertEquals(listOf("First line", "Second line", "Third line"), parsed.lines.map { it.content })
        assertEquals(listOf(1000L, 3500L, 6000L), parsed.lines.map { it.startTimeMs })
        assertEquals(3499L, parsed.lines[0].endTimeMs)
        assertEquals(5999L, parsed.lines[1].endTimeMs)
        assertTrue(parsed.lines[2].endTimeMs >= 6000L)
        assertTrue(parsed.lines.all { !it.isWordByWord && it.words.isEmpty() })
    }

    @Test
    fun `enhanced lrc exposes per-word timings and char ranges`() {
        val lrc = "[00:01.00] <00:01.00>Hello <00:01.50>world <00:03.00>"

        val parsed = LrcParser.parseResult(lrc)

        assertTrue(parsed.isSynced)
        assertTrue(parsed.isWordByWord)
        assertEquals(1, parsed.lines.size)

        val line = parsed.lines.single()
        assertEquals("Hello world", line.content)
        assertEquals(1000L, line.startTimeMs)
        assertEquals(2999L, line.endTimeMs)
        assertTrue(line.isWordByWord)
        assertEquals(listOf("Hello", "world"), line.words.map { it.text })
        assertEquals(listOf(1000L, 1500L), line.words.map { it.absoluteStartTimeMs })
        assertEquals(listOf(499L, 1499L), line.words.map { it.durationMs })
        assertEquals(0..4, line.words[0].charRange)
        assertEquals(6..10, line.words[1].charRange)
    }

    @Test
    fun `plain text without timestamps is reported as untimed`() {
        val plain = "First line\nSecond line\nThird line"

        val parsed = LrcParser.parseResult(plain)

        assertFalse(parsed.isSynced)
        assertTrue(parsed.isUntimed)
        assertFalse(parsed.isWordByWord)
        assertEquals(listOf("First line", "Second line", "Third line"), parsed.lines.map { it.content })
        assertTrue(parsed.lines.all {
            it.startTimeMs == 0L && it.endTimeMs == 0L && !it.isWordByWord && it.words.isEmpty()
        })
    }

    @Test
    fun `empty and null input produce an empty untimed result without throwing`() {
        for (input in listOf<String?>(null, "", "   \n\t  ")) {
            val parsed = LrcParser.parseResult(input)

            assertTrue(parsed.isEmpty)
            assertTrue(parsed.lines.isEmpty())
            assertFalse(parsed.isSynced)
            assertTrue(parsed.isUntimed)
            assertFalse(parsed.isWordByWord)
            assertTrue(LrcParser.parse(input).isEmpty())
        }
    }

    @Test
    fun `malformed lines mixed with valid ones keep the valid timed lines safely`() {
        val lrc = """
            [00:01.00] Good line
            [00:xx.yy] broken timestamp
            [00:03.00] Another good line
        """.trimIndent()

        val parsed = LrcParser.parseResult(lrc)

        assertTrue(parsed.isSynced)
        assertTrue(parsed.lines.any { it.startTimeMs == 1000L && it.content.contains("Good line") })
        assertTrue(parsed.lines.any { it.startTimeMs == 3000L && it.content == "Another good line" })
    }

    @Test
    fun `unsorted timestamps are returned in chronological order with derived end times`() {
        val lrc = """
            [00:05.00] Third
            [00:01.00] First
            [00:03.00] Second
        """.trimIndent()

        val parsed = LrcParser.parseResult(lrc)

        assertTrue(parsed.isSynced)
        assertEquals(listOf("First", "Second", "Third"), parsed.lines.map { it.content })
        assertEquals(listOf(1000L, 3000L, 5000L), parsed.lines.map { it.startTimeMs })
        assertEquals(2999L, parsed.lines[0].endTimeMs)
        assertEquals(4999L, parsed.lines[1].endTimeMs)
    }

    @Test
    fun `legacy parse keeps returning lines and still inserts long-gap interludes`() {
        val lrc = "[00:01.00] Start\n[00:20.00] End"

        val lines = LrcParser.parse(lrc)

        assertEquals(1000L, lines.first().startTimeMs)
        assertEquals(20000L, lines.last().startTimeMs)
        assertTrue(lines.any { it.isInterlude })
    }
}
