package com.alexbyxd.sonicflow.data.lyrics.translate

/**
 * Resolves the configurable LibreTranslate-compatible endpoint into the
 * concrete `/translate` and `/detect` URLs used by [LibreTranslateSource].
 *
 * Out of the box the app translates through the keyless MyMemory API; this
 * endpoint only becomes an alternate source when the user configures their own
 * LibreTranslate-style host. The setting may be a base URL (`https://host`) or
 * a full translate URL (`https://host/translate`); both forms work and a blank
 * value falls back to [DEFAULT_BASE_URL].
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
