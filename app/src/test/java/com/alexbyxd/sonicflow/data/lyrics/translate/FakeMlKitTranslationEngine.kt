package com.alexbyxd.sonicflow.data.lyrics.translate

/**
 * JVM stand-in for ML Kit: records every call and lets each test script
 * availability, detection, download and translation without Play Services.
 */
class FakeMlKitTranslationEngine(
    var supported: Set<String> = setOf("es", "en", "fr"),
    var downloaded: MutableSet<String> = mutableSetOf("es", "en")
) : MlKitTranslationEngine {

    var identifyHandler: (String) -> String? = { "en" }
    var downloadSucceeds: Boolean = true
    var statusCheckFailure: Throwable? = null
    var translateHandler: (String, String, String) -> String = { text, _, _ -> text }

    val identifyCalls = mutableListOf<String>()
    val isDownloadedCalls = mutableListOf<String>()
    val downloadCalls = mutableListOf<String>()
    val translateCalls = mutableListOf<Triple<String, String, String>>()

    override fun supportedLanguageTags(): Set<String> = supported

    override fun isModelDownloaded(languageTag: String): Boolean {
        isDownloadedCalls += languageTag
        statusCheckFailure?.let { throw it }
        return languageTag in downloaded
    }

    override fun downloadModel(languageTag: String): Boolean {
        downloadCalls += languageTag
        if (!downloadSucceeds) return false
        downloaded += languageTag
        return true
    }

    override fun identifyLanguage(text: String): String? {
        identifyCalls += text
        return identifyHandler(text)
    }

    override fun translate(
        text: String,
        sourceLanguage: String,
        targetLanguage: String
    ): String {
        translateCalls += Triple(text, sourceLanguage, targetLanguage)
        return translateHandler(text, sourceLanguage, targetLanguage)
    }
}
