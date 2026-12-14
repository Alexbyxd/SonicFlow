package com.alexbyxd.sonicflow.data.lyrics.translate

import com.alexbyxd.sonicflow.data.lyrics.LyricLine
import com.alexbyxd.sonicflow.data.lyrics.ParsedLyrics

/**
 * Maps translated text back onto the source lyric lines.
 *
 * Timings belong to the original song, so every translated line keeps its
 * `startTimeMs` and `endTimeMs` and the active line still advances. Word-level
 * timings cannot survive a translation, so a translated result is line-synced
 * only: `isWordByWord` is false and `words` is empty.
 */
object LyricTranslationMapper {

    /** Sung lines (no interludes) joined with newlines for a single request. */
    fun sourceText(lyrics: ParsedLyrics): String =
        lyrics.lines
            .filterNot { it.isInterlude }
            .joinToString("\n") { it.content }

    /**
     * Applies [translatedText] to [lyrics], or returns `null` when the service
     * changed the line count and the mapping would be ambiguous.
     */
    fun apply(lyrics: ParsedLyrics, translatedText: String): ParsedLyrics? {
        val translatable = lyrics.lines.filterNot { it.isInterlude }
        if (translatable.isEmpty()) return lyrics

        val normalized = translatedText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim('\n')
        val parts = if (normalized.isEmpty()) emptyList() else normalized.split('\n')
        if (parts.size != translatable.size) return null

        var translatedIndex = 0
        val resultLines = lyrics.lines.map { line ->
            if (line.isInterlude) {
                line
            } else {
                val translated = parts[translatedIndex++].trim()
                line.copy(
                    content = translated.ifEmpty { line.content },
                    isWordByWord = false,
                    words = emptyList()
                )
            }
        }
        return ParsedLyrics(
            lines = resultLines,
            isSynced = lyrics.isSynced,
            isWordByWord = false
        )
    }
}
