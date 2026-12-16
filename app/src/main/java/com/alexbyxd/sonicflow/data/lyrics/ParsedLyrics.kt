package com.alexbyxd.sonicflow.data.lyrics

/**
 * Result of parsing lyric content, with an explicit timing signal for karaoke UI.
 *
 * [isSynced] is true only when the source carried real timestamps (LRC line or word sync).
 * Plain text lyrics are returned with [isSynced] false and [isUntimed] true so the player
 * can show them as static lyrics with manual scroll.
 */
data class ParsedLyrics(
    val lines: List<LyricLine> = emptyList(),
    val isSynced: Boolean = false,
    val isWordByWord: Boolean = false
) {
    val isUntimed: Boolean get() = !isSynced
    val isEmpty: Boolean get() = lines.isEmpty()

    companion object {
        val EMPTY = ParsedLyrics()
    }
}
