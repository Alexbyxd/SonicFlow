package com.alexbyxd.sonicflow.viewmodel.lyrics

import androidx.annotation.StringRes
import com.alexbyxd.sonicflow.R
import com.alexbyxd.sonicflow.data.lyrics.LyricsFetchMessage

/**
 * Resolves the typed messages of the lyrics pipeline against string resources.
 *
 * The exhaustive `when` makes a new [LyricsFetchMessage] a compile error until
 * it is mapped, so a message can never ship untranslated.
 */
object LyricsMessageResources {

    @StringRes
    fun resourceIdFor(message: LyricsFetchMessage): Int = when (message) {
        LyricsFetchMessage.NO_LYRICS -> R.string.lyrics_error_no_lyrics
        LyricsFetchMessage.NO_MATCH -> R.string.lyrics_error_no_match
        LyricsFetchMessage.RECENTLY_SEARCHED -> R.string.lyrics_error_recently_searched
        LyricsFetchMessage.SEARCHING -> R.string.lyrics_status_searching_sources
    }

    /**
     * Resolves a legacy free-text message received through the String callbacks.
     * Unknown text never reaches the UI: it falls back to the generic localized
     * "lyrics not found" message.
     */
    @StringRes
    fun resourceIdForLegacyText(text: String?): Int =
        LyricsFetchMessage.fromLegacyText(text)?.let(::resourceIdFor)
            ?: R.string.lyrics_not_found
}
