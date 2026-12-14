package com.alexbyxd.sonicflow.data.lyrics

/**
 * Locale-neutral messages emitted by the lyrics fetch pipeline.
 *
 * The data layer reports these typed values; the UI resolves them against
 * string resources so every message ships translated in every language.
 *
 * [legacyText] exists only to keep the pre-typed String callbacks working for
 * consumers outside the lyrics pipeline. Never render it in the UI.
 */
enum class LyricsFetchMessage {
    /** All providers were exhausted without a usable result. */
    NO_LYRICS,

    /** Providers answered but no candidate passed the confidence threshold. */
    NO_MATCH,

    /** Negative cache hit: this track was searched moments ago. */
    RECENTLY_SEARCHED,

    /** Status update while the providers are being queried. */
    SEARCHING,
    ;

    /** Canonical English text for the legacy String callbacks. */
    val legacyText: String
        get() = when (this) {
            NO_LYRICS -> "No lyrics available"
            NO_MATCH -> "No matching lyrics found"
            RECENTLY_SEARCHED -> "Recently searched, no lyrics available"
            SEARCHING -> "Searching multiple sources…"
        }

    companion object {
        /** Maps a legacy String message back to its typed value, or `null` when unknown. */
        fun fromLegacyText(text: String?): LyricsFetchMessage? =
            entries.firstOrNull { it.legacyText == text }
    }
}
