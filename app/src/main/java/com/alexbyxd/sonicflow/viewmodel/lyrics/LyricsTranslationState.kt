package com.alexbyxd.sonicflow.viewmodel.lyrics

import com.alexbyxd.sonicflow.data.lyrics.translate.TranslationFailureReason

enum class LyricsTranslationStatus {
    IDLE,
    TRANSLATING,

    /** S28: the on-device model is being downloaded before translating. */
    DOWNLOADING_MODEL,
    TRANSLATED,
    ALREADY_IN_LANGUAGE,
    FAILED
}

/**
 * UI-facing state of the on-demand lyric translation.
 *
 * [isShowingTranslation] is independent of [status] because after a successful
 * translation the user can go back to the original lyric and return to the
 * cached translation without touching the network again.
 */
data class LyricsTranslationState(
    val status: LyricsTranslationStatus = LyricsTranslationStatus.IDLE,
    val isShowingTranslation: Boolean = false,
    val sourceLanguage: String? = null,
    val failureReason: TranslationFailureReason? = null
)
