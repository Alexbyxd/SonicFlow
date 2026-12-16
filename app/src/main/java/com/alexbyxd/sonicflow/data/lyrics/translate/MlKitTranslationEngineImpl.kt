package com.alexbyxd.sonicflow.data.lyrics.translate

import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.MlKitException
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import java.util.concurrent.TimeUnit

/**
 * Real ML Kit implementation of [MlKitTranslationEngine].
 *
 * Models come through Google Play Services, so this adapter cannot run in JVM
 * unit tests; it keeps every platform call behind the seam and turns failures
 * (no Play Services, offline, model unavailable) into `false`, `null` or
 * exceptions that [MlKitTranslationSource] converts into typed outcomes.
 */
class MlKitTranslationEngineImpl(
    private val timeoutSeconds: Long = DEFAULT_TIMEOUT_SECONDS,
    private val downloadTimeoutSeconds: Long = DEFAULT_DOWNLOAD_TIMEOUT_SECONDS
) : MlKitTranslationEngine {

    // Lazy so constructing the adapter never touches ML Kit or Play Services.
    private val modelManager: RemoteModelManager by lazy { RemoteModelManager.getInstance() }

    override fun supportedLanguageTags(): Set<String> =
        TranslateLanguage.getAllLanguages().toSet()

    override fun isModelDownloaded(languageTag: String): Boolean {
        return try {
            val model = TranslateRemoteModel.Builder(languageTag).build()
            Tasks.await(
                modelManager.isModelDownloaded(model),
                timeoutSeconds,
                TimeUnit.SECONDS
            )
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "isModelDownloaded($languageTag) failed", e)
            throw e
        }
    }

    override fun downloadModel(languageTag: String): Boolean {
        return try {
            val model = TranslateRemoteModel.Builder(languageTag).build()
            val conditions = DownloadConditions.Builder().requireWifi().build()
            Tasks.await(
                modelManager.download(model, conditions),
                downloadTimeoutSeconds,
                TimeUnit.SECONDS
            )
            Tasks.await(
                modelManager.isModelDownloaded(model),
                timeoutSeconds,
                TimeUnit.SECONDS
            ) == true
        } catch (e: Exception) {
            Log.w(TAG, "downloadModel($languageTag) failed", e)
            false
        }
    }

    override fun identifyLanguage(text: String): String? {
        val identifier = LanguageIdentification.getClient()
        return try {
            val language = Tasks.await(
                identifier.identifyLanguage(text),
                timeoutSeconds,
                TimeUnit.SECONDS
            )
            language.takeIf { it.isNotBlank() && it != "und" }
        } catch (e: Exception) {
            Log.w(TAG, "identifyLanguage failed", e)
            null
        } finally {
            identifier.close()
        }
    }

    override fun translate(
        text: String,
        sourceLanguage: String,
        targetLanguage: String
    ): String {
        if (sourceLanguage.equals(targetLanguage, ignoreCase = true)) {
            throw MlKitSameLanguageException()
        }
        val translator = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(sourceLanguage)
                .setTargetLanguage(targetLanguage)
                .build()
        )
        return try {
            Tasks.await(translator.translate(text), timeoutSeconds, TimeUnit.SECONDS)
        } catch (e: MlKitException) {
            if (e.message.orEmpty().contains("same language", ignoreCase = true)) {
                throw MlKitSameLanguageException()
            }
            Log.w(TAG, "translate($sourceLanguage->$targetLanguage) failed", e)
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "translate($sourceLanguage->$targetLanguage) failed", e)
            throw e
        } finally {
            translator.close()
        }
    }

    companion object {
        private const val TAG = "MlKitTranslation"

        const val DEFAULT_TIMEOUT_SECONDS = 30L
        const val DEFAULT_DOWNLOAD_TIMEOUT_SECONDS = 180L
    }
}
