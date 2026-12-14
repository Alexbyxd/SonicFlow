package com.alexbyxd.sonicflow.ui

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat

/**
 * Per-app language selection (S6).
 *
 * The project already ships `androidx.appcompat:appcompat:1.7.1`:
 * - On API 33+ this calls the platform [LocaleManager] (honouring
 *   `android:localeConfig`), so the system per-app language UI and this app
 *   agree without a custom locale wrapper.
 * - Below API 33 it uses [AppCompatDelegate.setApplicationLocales], persisted by
 *   AppCompat's `AppLocalesMetadataHolderService` (`autoStoreLocales` in the
 *   manifest), so `minSdk 25` keeps working.
 */
object LanguageSettings {
    const val PREFS_NAME = "AppSettings"
    const val KEY_LANGUAGE_MODE = "language_mode"

    const val MODE_SYSTEM = "system"
    const val MODE_SPANISH = "es-419"
    const val MODE_ENGLISH = "en"

    const val DEFAULT_MODE = MODE_SPANISH
    private const val LOCALE_SPANISH = "es-419"
    private const val LOCALE_ENGLISH = "en"

    fun currentMode(context: Context): String =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE_MODE, null)
            ?: DEFAULT_MODE

    /**
     * Called once from [com.alexbyxd.sonicflow.SonicFlowApplication.onCreate].
     *
     * A fresh install has no stored choice, so it is set to Latin American
     * Spanish once and remembered. Later launches respect the stored choice; if
     * the platform per-app language changed outside our Settings screen (API 33+
     * system settings), the platform value wins instead of being overwritten.
     */
    fun initialize(context: Context) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getString(KEY_LANGUAGE_MODE, null)

        if (stored == null) {
            prefs.edit { putString(KEY_LANGUAGE_MODE, DEFAULT_MODE) }
            applyLocales(appContext, DEFAULT_MODE)
            return
        }

        val expectedTag = tagFor(stored)
        val currentTag = currentExplicitTag(appContext)

        // An explicit locale that differs from what we stored was chosen through
        // the system per-app language settings: adopt it and leave it alone.
        if (!currentTag.isNullOrEmpty() && currentTag != expectedTag) {
            val adopted = modeForTag(currentTag)
            if (adopted != null) {
                prefs.edit { putString(KEY_LANGUAGE_MODE, adopted) }
            }
            return
        }

        if (expectedTag != null && currentTag != expectedTag) {
            applyLocales(appContext, stored)
        }
    }

    fun setMode(context: Context, mode: String) {
        val appContext = context.applicationContext
        appContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putString(KEY_LANGUAGE_MODE, mode) }
        applyLocales(appContext, mode)
    }

    private fun applyLocales(context: Context, mode: String) {
        val tag = tagFor(mode)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            val platformLocales = if (tag == null) {
                LocaleList.getEmptyLocaleList()
            } else {
                LocaleList.forLanguageTags(tag)
            }
            localeManager?.applicationLocales = platformLocales
        }
        val compatLocales = if (tag == null) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(tag)
        }
        AppCompatDelegate.setApplicationLocales(compatLocales)
    }

    private fun tagFor(mode: String): String? = when (mode) {
        MODE_SPANISH -> LOCALE_SPANISH
        MODE_ENGLISH -> LOCALE_ENGLISH
        else -> null
    }

    private fun modeForTag(tag: String): String? {
        val normalized = tag.lowercase()
        return when {
            normalized.startsWith("es") -> MODE_SPANISH
            normalized.startsWith("en") -> MODE_ENGLISH
            else -> null
        }
    }

    private fun currentExplicitTag(context: Context): String? {
        val tags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)
                ?.applicationLocales
                ?.toLanguageTags()
        } else {
            AppCompatDelegate.getApplicationLocales().toLanguageTags()
        }
        return tags?.takeIf { it.isNotEmpty() }
    }

    /**
     * Applies the selected app language to plain [android.app.Activity] contexts
     * that do not go through AppCompat on API < 33 (the external-file popup).
     * On API 33+ the platform handles it process-wide, so this is a no-op.
     */
    fun localizePlainActivityContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val tag = tagFor(currentMode(base)) ?: return base
        val configuration = Configuration(base.resources.configuration)
        configuration.setLocales(LocaleList.forLanguageTags(tag))
        return base.createConfigurationContext(configuration)
    }
}
