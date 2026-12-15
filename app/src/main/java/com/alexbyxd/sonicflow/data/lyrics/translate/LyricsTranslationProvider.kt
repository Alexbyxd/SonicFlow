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
 * Fetches an on-demand lyric translation and caches every non-failure outcome
 * per song + target language.
 *
 * The flow mirrors the artwork provider: blocking lookups, a seam ([TranslationHttp])
 * behind typed [LyricsTranslationSource]s, and typed failures instead of
 * exceptions. Sources are asked in order — ML Kit on-device first, then the
 * keyless MyMemory API, then the user's configured LibreTranslate-compatible
 * instance when there is one — and the first usable answer wins. Each source owns its own language gate, so the
 * lyrics being already in the target language is detected without an extra
 * request when the source can report it.
 */
class LyricsTranslationProvider(
    private val sourcesProvider: () -> List<LyricsTranslationSource>,
    private val cache: LyricsTranslationCache = LyricsTranslationCache()
) {

    fun translate(
        songKey: String,
        lyrics: ParsedLyrics,
        targetLanguage: String,
        onModelDownload: (Boolean) -> Unit = {}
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

        val sources = sourcesProvider()
        if (sources.isEmpty()) {
            return LyricsTranslationResult.Failure(
                TranslationFailureReason.SERVICE_ERROR,
                "No translation source available"
            )
        }

        var lastFailure: LyricsTranslationResult.Failure? = null
        for (source in sources) {
            val outcome = try {
                source.setModelDownloadListener(onModelDownload)
                source.translate(sourceText, target)
            } catch (e: Exception) {
                SourceTranslationOutcome.Failure(TranslationFailureReason.NETWORK, e.message)
            } finally {
                source.setModelDownloadListener {}
            }
            when (outcome) {
                is SourceTranslationOutcome.AlreadyInLanguage -> {
                    val language = TranslationLanguages.base(outcome.language).ifBlank { target }
                    val entry = CachedTranslation.AlreadyInLanguage(language)
                    cache.put(cleanSongKey, target, entry)
                    return LyricsTranslationResult.AlreadyInLanguage(language)
                }
                is SourceTranslationOutcome.Failure -> {
                    lastFailure = LyricsTranslationResult.Failure(outcome.reason, outcome.detail)
                }
                is SourceTranslationOutcome.Translated -> {
                    val translatedLyrics = LyricTranslationMapper.apply(lyrics, outcome.text)
                    if (translatedLyrics == null) {
                        lastFailure = LyricsTranslationResult.Failure(
                            TranslationFailureReason.MALFORMED_RESPONSE,
                            "Translated line count did not match the source lyrics"
                        )
                    } else {
                        val sourceLanguage = outcome.sourceLanguage.ifBlank { "auto" }
                        val entry = CachedTranslation.Translated(
                            lyrics = translatedLyrics,
                            sourceLanguage = sourceLanguage
                        )
                        cache.put(cleanSongKey, target, entry)
                        return LyricsTranslationResult.Translated(translatedLyrics, sourceLanguage)
                    }
                }
            }
        }

        return lastFailure ?: LyricsTranslationResult.Failure(
            TranslationFailureReason.SERVICE_ERROR,
            "No translation source produced a result"
        )
    }

    fun clearCache() {
        cache.clear()
    }
}
