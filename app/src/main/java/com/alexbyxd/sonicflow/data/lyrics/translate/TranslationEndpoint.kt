package com.alexbyxd.sonicflow.data.lyrics.translate

/**
 * Resolves the configurable LibreTranslate endpoint into the concrete
 * `/translate` and `/detect` URLs.
 *
 * The user setting may be a base URL (`https://host`) or a full translate URL
 * (`https://host/translate`); both forms work and a blank value falls back to
 * the keyless public default.
 */
object TranslationEndpoint {
    const val DEFAULT_BASE_URL = "https://translate.argosopentech.com"

    fun normalize(base: String?): String {
        val trimmed = base?.trim().orEmpty().trimEnd('/')
        return trimmed.ifEmpty { DEFAULT_BASE_URL }
    }

    fun translateUrl(base: String?): String {
        val normalized = normalize(base)
        return if (normalized.endsWith("/translate")) normalized else "$normalized/translate"
    }

    fun detectUrl(base: String?): String {
        var normalized = normalize(base)
        if (normalized.endsWith("/translate")) {
            normalized = normalized.removeSuffix("/translate")
        }
        return "$normalized/detect"
    }
}
