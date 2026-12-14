package com.alexbyxd.sonicflow.data.lyrics.translate

import com.alexbyxd.sonicflow.data.lyrics.ParsedLyrics

/** A remembered translation outcome for one song + target language. */
sealed interface CachedTranslation {
    data class Translated(
        val lyrics: ParsedLyrics,
        val sourceLanguage: String
    ) : CachedTranslation

    data class AlreadyInLanguage(val language: String) : CachedTranslation
}

/**
 * Bounded, thread-safe LRU of lyric translation outcomes for the session.
 *
 * Both a translated result and the "already in this language" outcome are
 * stored, so the service is never asked twice for the same song + target
 * language. Failures are deliberately not stored, so the user can retry.
 */
class LyricsTranslationCache(private val maxEntries: Int = DEFAULT_MAX_ENTRIES) {

    private val entries = object : LinkedHashMap<String, CachedTranslation>(16, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, CachedTranslation>?
        ): Boolean = size > maxEntries
    }

    @Synchronized
    fun get(songKey: String, targetLanguage: String): CachedTranslation? =
        entries[cacheKey(songKey, targetLanguage)]

    @Synchronized
    fun put(songKey: String, targetLanguage: String, entry: CachedTranslation) {
        entries[cacheKey(songKey, targetLanguage)] = entry
    }

    @Synchronized
    fun size(): Int = entries.size

    @Synchronized
    fun clear() {
        entries.clear()
    }

    private fun cacheKey(songKey: String, targetLanguage: String): String =
        songKey.trim().lowercase() +
            '\u0000' +
            TranslationLanguages.base(targetLanguage)

    companion object {
        const val DEFAULT_MAX_ENTRIES = 256
    }
}
