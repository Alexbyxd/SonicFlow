package com.alexbyxd.sonicflow

import com.alexbyxd.sonicflow.data.lyrics.LyricsFetchMessage
import com.alexbyxd.sonicflow.viewmodel.lyrics.LyricsMessageResources
import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsMessageResourcesTest {

    @Test
    fun `every typed reason resolves to its own string resource`() {
        val reasons = LyricsFetchMessage.values().toList()
        val ids = reasons.map { LyricsMessageResources.resourceIdFor(it) }

        assertEquals(4, reasons.size)
        assertEquals(reasons.joinToString(), ids.size, ids.distinct().size)
    }

    @Test
    fun `typed reasons map to the lyrics message resources`() {
        assertEquals(
            R.string.lyrics_error_no_lyrics,
            LyricsMessageResources.resourceIdFor(LyricsFetchMessage.NO_LYRICS)
        )
        assertEquals(
            R.string.lyrics_error_no_match,
            LyricsMessageResources.resourceIdFor(LyricsFetchMessage.NO_MATCH)
        )
        assertEquals(
            R.string.lyrics_error_recently_searched,
            LyricsMessageResources.resourceIdFor(LyricsFetchMessage.RECENTLY_SEARCHED)
        )
        assertEquals(
            R.string.lyrics_status_searching_sources,
            LyricsMessageResources.resourceIdFor(LyricsFetchMessage.SEARCHING)
        )
    }

    @Test
    fun `legacy english text maps to the same resource as its typed reason`() {
        LyricsFetchMessage.values().forEach { message ->
            assertEquals(
                "legacy text for $message",
                LyricsMessageResources.resourceIdFor(message),
                LyricsMessageResources.resourceIdForLegacyText(message.legacyText)
            )
        }
    }

    @Test
    fun `unknown legacy text falls back to the generic not found resource`() {
        assertEquals(
            R.string.lyrics_not_found,
            LyricsMessageResources.resourceIdForLegacyText("Some brand new message")
        )
        assertEquals(
            R.string.lyrics_not_found,
            LyricsMessageResources.resourceIdForLegacyText(null)
        )
    }
}
