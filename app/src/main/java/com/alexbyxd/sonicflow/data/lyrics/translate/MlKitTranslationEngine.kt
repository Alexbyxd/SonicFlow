package com.alexbyxd.sonicflow.data.lyrics.translate

/**
 * Thrown by [MlKitTranslationEngine.translate] when ML Kit refuses to
 * translate a language into itself. [MlKitTranslationSource] maps it to
 * [SourceTranslationOutcome.AlreadyInLanguage] instead of a failure.
 */
class MlKitSameLanguageException : Exception("Source and target languages are the same")

/**
 * Seam over ML Kit's on-device translation and language identification so
 * [MlKitTranslationSource]'s line handling, model gate and same-language rule
 * stay testable on the JVM without Play Services. The real implementation is
 * [MlKitTranslationEngineImpl]; tests use a fake.
 */
interface MlKitTranslationEngine {

    /** BCP-47 language tags the on-device engine can translate to. */
    fun supportedLanguageTags(): Set<String>

    /**
     * Whether the on-device model for [languageTag] is already downloaded.
     *
     * Throwing means the model status is unknown: callers must not treat a
     * throw as a missing model and must not trigger a download because of it.
     */
    fun isModelDownloaded(languageTag: String): Boolean

    /**
     * Downloads the model for [languageTag] with a Wi-Fi-required condition and
     * returns whether it is available afterwards. Never throws.
     */
    fun downloadModel(languageTag: String): Boolean

    /**
     * Detects the language of [text] with ML Kit's language identification.
     * Returns `null` or `"und"` when the language cannot be determined.
     */
    fun identifyLanguage(text: String): String?

    /**
     * Translates [text] from [sourceLanguage] to [targetLanguage]. Throws
     * [MlKitSameLanguageException] for the API's same-language case and any
     * other exception on an engine failure.
     */
    fun translate(text: String, sourceLanguage: String, targetLanguage: String): String
}
