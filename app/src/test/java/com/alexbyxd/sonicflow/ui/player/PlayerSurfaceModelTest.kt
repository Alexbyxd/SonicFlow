package com.alexbyxd.sonicflow.ui.player

import com.alexbyxd.sonicflow.data.lyrics.ParsedLyrics
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * S21/S23/S24 — the player surface metadata is pure so the chip row, the
 * overflow menu and the lyric status caption can be pinned by JVM tests.
 */
class PlayerSurfaceModelTest {

    @Test
    fun `the lyric status caption collapses to one state per situation`() {
        assertEquals(
            LyricStatusCaption.SYNCED,
            resolveLyricStatusCaption(
                parsed = ParsedLyrics(isSynced = true),
                hasSyncedLines = false,
                hasPlainLyrics = false,
                isLoading = false
            )
        )
        assertEquals(
            LyricStatusCaption.UNTIMED,
            resolveLyricStatusCaption(
                parsed = ParsedLyrics(isSynced = false),
                hasSyncedLines = false,
                hasPlainLyrics = false,
                isLoading = false
            )
        )
        assertEquals(
            LyricStatusCaption.SYNCED,
            resolveLyricStatusCaption(
                parsed = null,
                hasSyncedLines = true,
                hasPlainLyrics = false,
                isLoading = false
            )
        )
        assertEquals(
            LyricStatusCaption.UNTIMED,
            resolveLyricStatusCaption(
                parsed = null,
                hasSyncedLines = false,
                hasPlainLyrics = true,
                isLoading = false
            )
        )
        assertEquals(
            LyricStatusCaption.LOADING,
            resolveLyricStatusCaption(
                parsed = null,
                hasSyncedLines = false,
                hasPlainLyrics = false,
                isLoading = true
            )
        )
        assertEquals(
            LyricStatusCaption.NONE,
            resolveLyricStatusCaption(
                parsed = null,
                hasSyncedLines = false,
                hasPlainLyrics = false,
                isLoading = false
            )
        )
    }

    @Test
    fun `real lyrics win over the loading state and untimed is the existing notice`() {
        assertEquals(
            LyricStatusCaption.SYNCED,
            resolveLyricStatusCaption(
                parsed = null,
                hasSyncedLines = true,
                hasPlainLyrics = false,
                isLoading = true
            )
        )
        assertEquals(
            LyricStatusCaption.UNTIMED,
            resolveLyricStatusCaption(
                parsed = null,
                hasSyncedLines = false,
                hasPlainLyrics = true,
                isLoading = true
            )
        )
    }

    @Test
    fun `the chip row is exactly Letras Like Cola Ecualizador Editar etiquetas`() {
        assertEquals(
            listOf(
                PlayerChipKind.LYRICS,
                PlayerChipKind.LIKE,
                PlayerChipKind.QUEUE,
                PlayerChipKind.EQUALIZER,
                PlayerChipKind.EDIT_TAGS
            ),
            PlayerChipOrder
        )
    }

    @Test
    fun `the overflow menu is exactly the six requested items in order`() {
        assertEquals(
            listOf(
                PlayerOverflowItem.LYRICS_SOURCES,
                PlayerOverflowItem.EQUALIZER,
                PlayerOverflowItem.SLEEP_TIMER,
                PlayerOverflowItem.EDIT_TAGS,
                PlayerOverflowItem.SHARE,
                PlayerOverflowItem.APP_DETAILS
            ),
            PlayerOverflowOrder
        )
    }
}
