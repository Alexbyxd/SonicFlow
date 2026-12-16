package com.alexbyxd.sonicflow.data.lyrics.translate

/** Why a translate/detect call could not produce a usable result. */
enum class TranslationFailureReason {
    NETWORK,
    SERVICE_ERROR,
    MALFORMED_RESPONSE,
    EMPTY_LYRICS
}

/** Result of a LibreTranslate `/translate` call. Never thrown. */
sealed interface TranslationOutcome {
    data class Success(val text: String) : TranslationOutcome
    data class Failure(
        val reason: TranslationFailureReason,
        val detail: String? = null
    ) : TranslationOutcome
}

/** Result of a LibreTranslate `/detect` call. Never thrown. */
sealed interface DetectionOutcome {
    data class Detected(val language: String) : DetectionOutcome
    data class Failure(
        val reason: TranslationFailureReason,
        val detail: String? = null
    ) : DetectionOutcome
}
