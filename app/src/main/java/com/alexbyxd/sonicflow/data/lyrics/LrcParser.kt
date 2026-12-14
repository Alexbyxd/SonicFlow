package com.alexbyxd.sonicflow.data.lyrics

import org.akanework.gramophone.logic.utils.LrcUtils
import org.akanework.gramophone.logic.utils.SemanticLyrics
import org.akanework.gramophone.logic.utils.parseLrc

/**
 * Parses lyrics content into a list of [LyricLine]s.
 * Delegate parsing to Gramophone's high-fidelity LrcUtils parser.
 */
object LrcParser {
    // Minimum gap (ms) between two lyric lines to insert an interlude marker
    private const val INTERLUDE_THRESHOLD_MS = 5000L

    // TTML/SRT content is still routed through LrcUtils; LRC and plain text go directly to
    // parseLrc so parsing stays pure Kotlin and testable on the JVM.
    private val TTML_START = Regex("^<(?:\\?xml|tt(?:\\s|:|>))", RegexOption.IGNORE_CASE)

    @JvmStatic
    fun parse(lrcContent: String?): List<LyricLine> = parseResult(lrcContent).lines

    /**
     * Parses lyric content into a timing-explicit [ParsedLyrics].
     * Never throws: malformed or blank input yields an empty (untimed) result.
     */
    @JvmStatic
    fun parseResult(lrcContent: String?): ParsedLyrics {
        if (lrcContent.isNullOrBlank()) {
            return ParsedLyrics.EMPTY
        }

        val semanticLyrics = try {
            parseSemantic(lrcContent)
        } catch (_: Exception) {
            null
        } ?: return ParsedLyrics.EMPTY

        return when (semanticLyrics) {
            is SemanticLyrics.SyncedLyrics -> parseSynced(semanticLyrics)
            is SemanticLyrics.UnsyncedLyrics -> parseUnsynced(semanticLyrics)
        }
    }

    private fun parseSemantic(content: String): SemanticLyrics? {
        val trimmed = content.trimStart()
        val isTtml = TTML_START.containsMatchIn(trimmed)
        val isSrt = content.contains("-->")
        if (isTtml || isSrt) {
            val options = LrcUtils.LrcParserOptions(trim = true, multiLine = true, errorText = null)
            return LrcUtils.parseLyrics(content, null, options, null)
        }
        return parseLrc(content, trimEnabled = true, multiLineEnabled = true)
    }

    private fun parseSynced(semanticLyrics: SemanticLyrics.SyncedLyrics): ParsedLyrics {
        val parsedLines = mutableListOf<LyricLine>()
        for (line in semanticLyrics.text) {
            val startTimeMs = line.start.toLong()
            val endTimeMs = line.end.toLong().let { if (it > startTimeMs) it else startTimeMs }
            val words = line.words?.map { word ->
                val wordText = if (word.charRange.first in 0 until line.text.length &&
                    word.charRange.last in 0 until line.text.length &&
                    word.charRange.first <= word.charRange.last) {
                    line.text.substring(word.charRange)
                } else {
                    ""
                }
                val begin = word.begin.toLong()
                val duration = word.endInclusive?.toLong()?.minus(begin)?.coerceAtLeast(0L) ?: 0L
                LyricWord(
                    text = wordText,
                    absoluteStartTimeMs = begin,
                    durationMs = duration,
                    charRange = word.charRange
                )
            } ?: emptyList()

            parsedLines.add(
                LyricLine(
                    startTimeMs = startTimeMs,
                    content = line.text,
                    isInterlude = false,
                    isWordByWord = words.isNotEmpty(),
                    words = words,
                    endTimeMs = endTimeMs
                )
            )
        }

        parsedLines.sort()

        // Insert interlude markers for instrumental gaps
        val lines = insertInterludes(parsedLines)
        return ParsedLyrics(
            lines = lines,
            isSynced = true,
            isWordByWord = lines.any { it.isWordByWord && it.words.isNotEmpty() }
        )
    }

    private fun parseUnsynced(semanticLyrics: SemanticLyrics.UnsyncedLyrics): ParsedLyrics {
        val parsedLines = semanticLyrics.unsyncedText.map { (content, _) ->
            LyricLine(
                startTimeMs = 0L,
                content = content,
                isInterlude = false,
                isWordByWord = false,
                words = emptyList(),
                endTimeMs = 0L
            )
        }.toMutableList()

        parsedLines.sort()
        val lines = insertInterludes(parsedLines)
        return ParsedLyrics(
            lines = lines,
            isSynced = false,
            isWordByWord = false
        )
    }

    private fun insertInterludes(sorted: List<LyricLine>): List<LyricLine> {
        if (sorted.size < 2) return sorted

        val result = mutableListOf<LyricLine>()

        for (i in sorted.indices) {
            val current = sorted[i]

            // Skip empty lines (they're essentially interludes already in LRC)
            if (current.content.isEmpty() && i > 0) {
                val nextTime = if (i + 1 < sorted.size) sorted[i + 1].startTimeMs else current.startTimeMs
                val prevTime = sorted[i - 1].startTimeMs
                if (nextTime - prevTime > INTERLUDE_THRESHOLD_MS) {
                    result.add(
                        LyricLine(
                            startTimeMs = current.startTimeMs,
                            content = "♪",
                            isInterlude = true,
                            endTimeMs = if (nextTime > current.startTimeMs) nextTime - 1L else current.endTimeMs
                        )
                    )
                    continue
                }
                continue
            }

            result.add(current)

            // Check gap to next line
            if (i + 1 < sorted.size) {
                val next = sorted[i + 1]
                val gap = next.startTimeMs - current.startTimeMs
                if (gap > INTERLUDE_THRESHOLD_MS && next.content.isNotEmpty()) {
                    val padding = (gap / 3).coerceAtMost(3500)
                    val interludeTime = current.startTimeMs + padding
                    result.add(
                        LyricLine(
                            startTimeMs = interludeTime,
                            content = "♪",
                            isInterlude = true,
                            endTimeMs = (next.startTimeMs - 1L).coerceAtLeast(interludeTime)
                        )
                    )
                }
            }
        }

        return result
    }
}
