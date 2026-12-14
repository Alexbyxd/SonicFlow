package com.alexbyxd.sonicflow.data.lyrics.translate

import com.alexbyxd.sonicflow.data.lyrics.ParsedLyrics

/** Outcome of an on-demand lyric translation request. Never thrown. */
sealed interface LyricsTranslationResult {
    data class Translated(
        val lyrics: ParsedLyrics,
        val sourceLanguage: String
    ) : LyricsTranslationResult

    data class AlreadyInLanguage(val language: String) : LyricsTranslationResult

    data class Failure(
        val reason: TranslationFailureReason,
        val detail: String? = null
    ) : LyricsTranslationResult
}

/**
 * Fetches an on-demand lyric translation through the keyless translation
 * service and caches every non-failure outcome per song + target language.
 *
 * The flow mirrors the artwork provider: blocking lookups, a seam ([TranslationHttp])
 * that is unit-testable without a network, and typed failures instead of exceptions.
 * Before any translation request is spent, the lyric language is detected; if it
 * already equals [targetLanguage] the call returns [LyricsTranslationResult.AlreadyInLanguage]
 * without hitting `/translate`.
 */
class LyricsTranslationProvider(
    http: TranslationHttp,
    private val endpointProvider: () -> String = { TranslationEndpoint.DEFAULT_BASE_URL },
    private val cache: LyricsTranslationCache = LyricsTranslationCache()
) {
    private val client = LibreTranslateClient(http)

    fun translate(
        songKey: String,
        lyrics: ParsedLyrics,
        targetLanguage: String
    ): LyricsTranslationResult {
        if (lyrics.isEmpty) {
            return LyricsTranslationResult.Failure(TranslationFailureReason.EMPTY_LYRICS)
        }
        val target = TranslationLanguages.base(targetLanguage)
        val cleanSongKey = songKey.trim()

        cache.get(cleanSongKey, target)?.let { cached ->
            return when (cached) {
                is CachedTranslation.Translated ->
                    LyricsTranslationResult.Translated(cached.lyrics, cached.sourceLanguage)
                is CachedTranslation.AlreadyInLanguage ->
                    LyricsTranslationResult.AlreadyInLanguage(cached.language)
            }
        }

        val sourceText = LyricTranslationMapper.sourceText(lyrics)
        if (sourceText.isBlank()) {
            return LyricsTranslationResult.Failure(TranslationFailureReason.EMPTY_LYRICS)
        }
        val endpoint = endpointProvider()

        val detectedLanguage = when (val detection = client.detect(endpoint, sourceText)) {
            is DetectionOutcome.Detected -> TranslationLanguages.base(detection.language)
            is DetectionOutcome.Failure ->
                return LyricsTranslationResult.Failure(detection.reason, detection.detail)
        }

        if (detectedLanguage.isNotBlank() && detectedLanguage == target) {
            val entry = CachedTranslation.AlreadyInLanguage(detectedLanguage)
            cache.put(cleanSongKey, target, entry)
            return LyricsTranslationResult.AlreadyInLanguage(detectedLanguage)
        }

        val translatedText = when (
            val translation = client.translate(
                endpoint = endpoint,
                text = sourceText,
                source = detectedLanguage.ifBlank { "auto" },
                target = target
            )
        ) {
            is TranslationOutcome.Success -> translation.text
            is TranslationOutcome.Failure ->
                return LyricsTranslationResult.Failure(translation.reason, translation.detail)
        }

        val translatedLyrics = LyricTranslationMapper.apply(lyrics, translatedText)
            ?: return LyricsTranslationResult.Failure(
                TranslationFailureReason.MALFORMED_RESPONSE,
                "Translated line count did not match the source lyrics"
            )

        val entry = CachedTranslation.Translated(
            lyrics = translatedLyrics,
            sourceLanguage = detectedLanguage.ifBlank { "auto" }
        )
        cache.put(cleanSongKey, target, entry)
        return LyricsTranslationResult.Translated(translatedLyrics, entry.sourceLanguage)
    }

    fun clearCache() {
        cache.clear()
    }
}
