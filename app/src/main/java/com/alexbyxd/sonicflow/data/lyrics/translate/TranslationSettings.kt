package com.alexbyxd.sonicflow.data.lyrics.translate

import android.content.Context
import androidx.core.content.edit

/**
 * Shared preference for the configurable translation endpoint. Kept in the
 * same `AppSettings` file as the rest of the app preferences so backup/restore
 * already carries it.
 */
object TranslationSettings {
    const val PREFS_NAME = "AppSettings"
    const val KEY_TRANSLATION_ENDPOINT = "lyrics_translation_endpoint"

    fun endpoint(context: Context): String {
        val stored = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TRANSLATION_ENDPOINT, null)
        return TranslationEndpoint.normalize(stored)
    }

    fun setEndpoint(context: Context, endpoint: String?) {
        val normalized = TranslationEndpoint.normalize(endpoint)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putString(KEY_TRANSLATION_ENDPOINT, normalized) }
    }
}
