package com.alexbyxd.sonicflow.data.lyrics.translate

/**
 * Configurable alternate source speaking the LibreTranslate `/detect` +
 * `/translate` protocol, used when the user points the app at their own
 * LibreTranslate-compatible instance.
 *
 * The language gate needs a `/detect` request here because LibreTranslate
 * cannot report the source language alongside a translation; when the lyrics
 * already match the target language no `/translate` request is spent.
 */
class LibreTranslateSource(
    private val client: LibreTranslateClient,
    private val endpointProvider: () -> String
) : LyricsTranslationSource {

    override fun translate(text: String, targetLanguage: String): SourceTranslationOutcome {
        val target = TranslationLanguages.base(targetLanguage)
        val endpoint = endpointProvider()

        val detectedLanguage = when (val detection = client.detect(endpoint, text)) {
            is DetectionOutcome.Detected -> TranslationLanguages.base(detection.language)
            is DetectionOutcome.Failure ->
                return SourceTranslationOutcome.Failure(detection.reason, detection.detail)
        }

        if (detectedLanguage.isNotBlank() && detectedLanguage == target) {
            return SourceTranslationOutcome.AlreadyInLanguage(detectedLanguage)
        }

        return when (
            val translation = client.translate(
                endpoint = endpoint,
                text = text,
                source = detectedLanguage.ifBlank { "auto" },
                target = target
            )
        ) {
            is TranslationOutcome.Success -> SourceTranslationOutcome.Translated(
                text = translation.text,
                sourceLanguage = detectedLanguage.ifBlank { "auto" }
            )
            is TranslationOutcome.Failure ->
                SourceTranslationOutcome.Failure(translation.reason, translation.detail)
        }
    }
}
