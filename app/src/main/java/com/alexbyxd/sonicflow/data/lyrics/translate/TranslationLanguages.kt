package com.alexbyxd.sonicflow.data.lyrics.translate

/**
 * Normalizes BCP-47-ish language tags between the app language setting, the
 * song's detected language and the service's bare codes (`es`, `en`, ...).
 */
object TranslationLanguages {
    fun base(tag: String?): String =
        tag.orEmpty().trim().substringBefore('-').substringBefore('_').lowercase()

    /**
     * Target language for lyric translation: the user's app language, falling
     * back to the system locale when the app follows the system.
     */
    fun targetFor(mode: String?, systemLanguageTag: String?): String = when (mode) {
        "es-419", "es" -> "es"
        "en" -> "en"
        else -> base(systemLanguageTag).ifBlank { "en" }
    }
}
