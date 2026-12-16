package com.alexbyxd.sonicflow.ui.player

import com.alexbyxd.sonicflow.data.lyrics.ParsedLyrics
import com.alexbyxd.sonicflow.ui.color.AlbumColorRoles
import com.alexbyxd.sonicflow.ui.color.ensureContrast

/** S23 — the chips in the player row, in display order. */
enum class PlayerChipKind {
    LYRICS,
    LIKE,
    QUEUE,
    EQUALIZER,
    EDIT_TAGS
}

val PlayerChipOrder: List<PlayerChipKind> = listOf(
    PlayerChipKind.LYRICS,
    PlayerChipKind.LIKE,
    PlayerChipKind.QUEUE,
    PlayerChipKind.EQUALIZER,
    PlayerChipKind.EDIT_TAGS
)

/** S24 — the items in the header overflow menu, in display order. */
enum class PlayerOverflowItem {
    LYRICS_SOURCES,
    EQUALIZER,
    SLEEP_TIMER,
    EDIT_TAGS,
    SHARE,
    APP_DETAILS
}

val PlayerOverflowOrder: List<PlayerOverflowItem> = listOf(
    PlayerOverflowItem.LYRICS_SOURCES,
    PlayerOverflowItem.EQUALIZER,
    PlayerOverflowItem.SLEEP_TIMER,
    PlayerOverflowItem.EDIT_TAGS,
    PlayerOverflowItem.SHARE,
    PlayerOverflowItem.APP_DETAILS
)

/** S21 — the single lyric-state caption shown above the lyrics block. */
enum class LyricStatusCaption {
    UNTIMED,
    SYNCED,
    LOADING,
    NONE
}

fun resolveLyricStatusCaption(
    parsed: ParsedLyrics?,
    hasSyncedLines: Boolean,
    hasPlainLyrics: Boolean,
    isLoading: Boolean
): LyricStatusCaption = when {
    parsed?.isUntimed == true -> LyricStatusCaption.UNTIMED
    parsed?.isSynced == true || hasSyncedLines -> LyricStatusCaption.SYNCED
    hasPlainLyrics -> LyricStatusCaption.UNTIMED
    isLoading -> LyricStatusCaption.LOADING
    else -> LyricStatusCaption.NONE
}

/**
 * S21 — every chip shares one container; selection is an accent content colour
 * plus an outline, adjusted just enough to stay AA/3:1 on any cover palette.
 */
object PlayerChipPalette {

    const val MinimumContentContrast: Double = 4.5
    const val MinimumOutlineContrast: Double = 3.0

    /**
     * S25: the pill background comes from the artwork palette itself — the soft
     * cover container by default and the full cover accent when selected — and
     * the content colour is the matching on-colour, contrast-checked below.
     */
    fun container(roles: AlbumColorRoles, selected: Boolean): Int =
        if (selected) roles.primary else roles.primaryContainer

    fun content(roles: AlbumColorRoles, selected: Boolean): Int =
        contentOn(
            container = container(roles, selected),
            base = if (selected) roles.onPrimary else roles.onPrimaryContainer
        )

    /** Contrast-adjusts [base] against [container]; shared by the Compose bridge. */
    fun contentOn(container: Int, base: Int): Int =
        ensureContrast(base, container, MinimumContentContrast)

    fun outline(roles: AlbumColorRoles, selected: Boolean): Int? =
        outlineColor(
            container = container(roles, selected),
            accent = roles.primary,
            selected = selected
        )

    fun contentColor(container: Int, content: Int, accent: Int, selected: Boolean): Int =
        if (selected) {
            ensureContrast(accent, container, MinimumContentContrast)
        } else {
            content
        }

    fun outlineColor(container: Int, accent: Int, selected: Boolean): Int? =
        if (selected) {
            ensureContrast(accent, container, MinimumOutlineContrast)
        } else {
            null
        }
}
