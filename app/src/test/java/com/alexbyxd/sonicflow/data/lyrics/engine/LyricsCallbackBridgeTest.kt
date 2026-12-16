package com.alexbyxd.sonicflow.data.lyrics.engine

import com.alexbyxd.sonicflow.data.lyrics.LyricsFetchMessage
import com.alexbyxd.sonicflow.data.lyrics.LyricsResult
import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsCallbackBridgeTest {

    @Test
    fun `legacy string only callback still receives the canonical english text`() {
        val reasons = mutableListOf<String>()
        val statuses = mutableListOf<String>()
        val legacy = object : LyricsFetchManager.LyricsCallback {
            override fun onLyricsFound(result: LyricsResult) = Unit
            override fun onLyricsUpgraded(betterResult: LyricsResult) = Unit
            override fun onLyricsNotFound(reason: String) { reasons += reason }
            override fun onInstrumental() = Unit
            override fun onSearchStatus(message: String) { statuses += message }
        }

        legacy.onLyricsNotFound(LyricsFetchMessage.RECENTLY_SEARCHED)
        legacy.onSearchStatus(LyricsFetchMessage.SEARCHING)

        assertEquals(listOf("Recently searched, no lyrics available"), reasons)
        assertEquals(listOf("Searching multiple sources…"), statuses)
    }
}
