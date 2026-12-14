package com.alexbyxd.sonicflow.data.lyrics.translate

import android.content.Context
import androidx.core.content.edit

/**
 * Shared preference for the configurable LibreTranslate-compatible endpoint,
 * kept in the same `AppSettings` file as the rest of the app preferences so
 * backup/restore already carries it.
 *
 * The out-of-the-box source is the keyless MyMemory API; this endpoint is only
 * consulted as an alternate source when the user explicitly sets one.
 */
object TranslationSettings {
    const val PREFS_NAME = "AppSettings"
    const val KEY_TRANSLATION_ENDPOINT = "lyrics_translation_endpoint"

    /** The endpoint the user configured, or `null` when none is set. */
    fun configuredEndpoint(context: Context): String? {
        val stored = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TRANSLATION_ENDPOINT, null)
            ?.trim()
            .orEmpty()
        return stored.ifEmpty { null }
    }

    fun endpoint(context: Context): String =
        TranslationEndpoint.normalize(configuredEndpoint(context))

    fun setEndpoint(context: Context, endpoint: String?) {
        val trimmed = endpoint?.trim().orEmpty()
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                if (trimmed.isEmpty()) {
                    remove(KEY_TRANSLATION_ENDPOINT)
                } else {
                    putString(KEY_TRANSLATION_ENDPOINT, trimmed)
                }
            }
    }
}
