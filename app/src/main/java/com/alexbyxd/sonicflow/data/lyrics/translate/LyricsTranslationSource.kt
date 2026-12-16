package com.alexbyxd.sonicflow.data.lyrics.translate

/**
 * Outcome of asking one translation source for a whole lyric text. Never thrown.
 *
 * [Translated] carries the detected (or assumed) source language so the provider
 * can record it with the cached translation; [AlreadyInLanguage] is the language
 * gate hit and costs the provider no further request.
 */
sealed interface SourceTranslationOutcome {
    data class Translated(
        val text: String,
        val sourceLanguage: String
    ) : SourceTranslationOutcome

    data class AlreadyInLanguage(val language: String) : SourceTranslationOutcome

    data class Failure(
        val reason: TranslationFailureReason,
        val detail: String? = null
    ) : SourceTranslationOutcome
}

/**
 * One translation backend speaking the whole-lyric contract.
 *
 * Sources are tried in order by [LyricsTranslationProvider], like the artwork
 * provider's sources: the first usable answer wins, later sources are only
 * consulted when an earlier one fails. Implementations must never throw.
 */
fun interface LyricsTranslationSource {
    /**
     * Translates [text] (sung lyric lines separated by newlines) into
     * [targetLanguage], which may be a regional tag such as `es-419`.
     */
    fun translate(text: String, targetLanguage: String): SourceTranslationOutcome

    /**
     * S28: sources that must download an on-device model report the window so
     * the UI can tell the user a download is happening: `true` when it starts,
     * `false` when it ends (successfully or not). Sources that never download
     * keep this no-op.
     */
    fun setModelDownloadListener(listener: (Boolean) -> Unit) {}
}
