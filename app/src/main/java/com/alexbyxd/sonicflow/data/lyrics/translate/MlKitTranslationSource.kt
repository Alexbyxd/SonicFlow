package com.alexbyxd.sonicflow.data.lyrics.translate

/**
 * Primary on-device translation source backed by ML Kit.
 *
 * Once its models are on the device, ML Kit translates offline, without quota
 * and without the lyrics leaving the device. The flow is:
 *
 * 1. Map the requested target tag onto an ML Kit language tag (`es-419` and
 *    `es` both map to `es`). Targets ML Kit does not cover fail cleanly so the
 *    provider can fall back to MyMemory.
 * 2. Identify the lyric language with ML Kit language identification. When it
 *    already matches the target, return [SourceTranslationOutcome.AlreadyInLanguage]
 *    without downloading a model or translating anything.
 * 3. Make sure both the source and target models are downloaded. Missing models
 *    are downloaded (with a Wi-Fi-required condition in the real engine); when
 *    the download is not possible — no Play Services, offline, model
 *    unavailable — the outcome is a typed failure and the provider falls
 *    through to MyMemory.
 * 4. Translate newline-joined chunks of lines. Every chunk must come back with
 *    the same line count it went in with; losing or gaining a line is a
 *    [TranslationFailureReason.MALFORMED_RESPONSE] failure, never a corrupt
 *    mapping onto the original timings.
 *
 * Every exception from the engine is caught and reported as a typed failure;
 * nothing escapes this source.
 */
class MlKitTranslationSource(
    private val engine: MlKitTranslationEngine
) : LyricsTranslationSource {

    private var modelDownloadListener: (Boolean) -> Unit = {}

    override fun setModelDownloadListener(listener: (Boolean) -> Unit) {
        modelDownloadListener = listener
    }

    /**
     * Language tags ML Kit can translate to, so callers know when it is not
     * covered and a fallback source is needed.
     */
    val supportedLanguages: Set<String>
        get() = try {
            engine.supportedLanguageTags()
        } catch (_: Exception) {
            emptySet()
        }

    override fun translate(text: String, targetLanguage: String): SourceTranslationOutcome {
        return try {
            translateOrFail(text, targetLanguage)
        } catch (e: MlKitSameLanguageException) {
            SourceTranslationOutcome.AlreadyInLanguage(TranslationLanguages.base(targetLanguage))
        } catch (e: Exception) {
            SourceTranslationOutcome.Failure(TranslationFailureReason.SERVICE_ERROR, e.message)
        }
    }

    private fun translateOrFail(text: String, targetLanguage: String): SourceTranslationOutcome {
        val supported = engine.supportedLanguageTags()
        val targetTag = engineTagFor(targetLanguage, supported)
            ?: return SourceTranslationOutcome.Failure(
                TranslationFailureReason.SERVICE_ERROR,
                "ML Kit does not support target language: $targetLanguage"
            )

        val detected = identifyLanguage(text)
            ?: return SourceTranslationOutcome.Failure(
                TranslationFailureReason.SERVICE_ERROR,
                "ML Kit could not identify the lyric language"
            )
        val sourceTag = engineTagFor(detected, supported)
            ?: return SourceTranslationOutcome.Failure(
                TranslationFailureReason.SERVICE_ERROR,
                "ML Kit does not support source language: $detected"
            )

        if (sourceTag == targetTag) {
            return SourceTranslationOutcome.AlreadyInLanguage(TranslationLanguages.base(detected))
        }

        val missingModel = try {
            firstMissingModel(sourceTag, targetTag)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            return SourceTranslationOutcome.Failure(
                TranslationFailureReason.SERVICE_ERROR,
                "ML Kit model status check was interrupted"
            )
        } catch (e: Exception) {
            return SourceTranslationOutcome.Failure(
                TranslationFailureReason.SERVICE_ERROR,
                "ML Kit model status check failed: ${e.message}"
            )
        }
        if (missingModel != null) {
            return SourceTranslationOutcome.Failure(
                TranslationFailureReason.SERVICE_ERROR,
                "ML Kit model for $missingModel is not available"
            )
        }

        val chunks = chunkLines(text.split('\n'))
        val translatedChunks = ArrayList<String>(chunks.size)
        for (chunk in chunks) {
            val aligned = translateChunkAligned(chunk, sourceTag, targetTag)
            if (aligned != null) {
                translatedChunks += aligned
                continue
            }
            val perLine = translateLineByLine(chunk, sourceTag, targetTag)
                ?: return SourceTranslationOutcome.Failure(
                    TranslationFailureReason.MALFORMED_RESPONSE,
                    "ML Kit returned a translation that could not be aligned with the source lines"
                )
            translatedChunks += perLine
        }

        return SourceTranslationOutcome.Translated(
            text = translatedChunks.joinToString("\n"),
            sourceLanguage = TranslationLanguages.base(detected)
        )
    }

    private fun identifyLanguage(text: String): String? {
        val sample = text.trim().take(DETECTION_SAMPLE_CHARS)
        if (sample.isEmpty()) return null
        val detected = engine.identifyLanguage(sample)?.trim().orEmpty()
        val base = TranslationLanguages.base(detected)
        return if (base.isEmpty() || base == UNDETERMINED) null else detected
    }

    private fun engineTagFor(languageTag: String, supported: Set<String>): String? {
        val wanted = TranslationLanguages.base(languageTag)
        if (wanted.isBlank()) return null
        return supported.firstOrNull { it.equals(wanted, ignoreCase = true) }
            ?: supported.firstOrNull { TranslationLanguages.base(it) == wanted }
    }

    private fun firstMissingModel(sourceTag: String, targetTag: String): String? {
        for (tag in listOf(sourceTag, targetTag).distinct()) {
            if (isDownloaded(tag)) continue
            if (!download(tag)) return tag
        }
        return null
    }

    private fun isDownloaded(languageTag: String): Boolean =
        engine.isModelDownloaded(languageTag)

    /**
     * S28: the download window is reported to the listener around the engine
     * call, so the UI can show a notice while the model is being fetched. The
     * window always closes, even when the engine throws.
     */
    private fun download(languageTag: String): Boolean {
        modelDownloadListener(true)
        return try {
            engine.downloadModel(languageTag)
        } catch (_: Exception) {
            false
        } finally {
            modelDownloadListener(false)
        }
    }

        /**
     * Translates a whole chunk and puts the result back onto the source lines. The
     * engine is allowed to reflow blank lines (it happens with real lyrics), so the
     * alignment compares only the non-blank lines and restores the blank ones, which
     * keeps the mapper's one-translated-line-per-source-line contract. Returns null
     * when the engine lost or added real lines, so the caller can retry line by line.
     */
    private fun translateChunkAligned(chunk: String, sourceTag: String, targetTag: String): String? {
        val sourceLines = chunk.split('\n')
        val translated = engine.translate(chunk, sourceTag, targetTag)
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        val translatedLines = translated.split('\n').filter { it.isNotBlank() }
        val sourceNonBlank = sourceLines.count { it.isNotBlank() }
        if (translatedLines.size != sourceNonBlank) return null
        var index = 0
        return sourceLines.joinToString("\n") { line ->
            if (line.isBlank()) line else translatedLines[index++]
        }
    }

    /**
     * Last resort for a chunk the engine reflowed: translate each non-blank line on
     * its own. An empty answer for a line is a real failure, not something to paper
     * over with an empty lyric.
     */
    private fun translateLineByLine(chunk: String, sourceTag: String, targetTag: String): String? {
        val sourceLines = chunk.split('\n')
        val output = ArrayList<String>(sourceLines.size)
        for (line in sourceLines) {
            if (line.isBlank()) {
                output += line
                continue
            }
            val translated = engine.translate(line, sourceTag, targetTag)
                .replace("\r\n", " ")
                .replace('\r', ' ')
                .replace('\n', ' ')
                .trim()
            if (translated.isEmpty()) return null
            output += translated
        }
        return output.joinToString("\n")
    }

    companion object {
        /** Enough lyric text for a confident detection without scanning the whole song. */
        const val DETECTION_SAMPLE_CHARS = 512

        /** Lines are batched into chunks of at most this many raw characters. */
        const val MAX_CHUNK_CHARS = 480

        private const val UNDETERMINED = "und"

        private fun chunkLines(lines: List<String>): List<String> {
            val chunks = ArrayList<String>()
            var current = ArrayList<String>()
            var currentLength = 0
            lines.forEach { line ->
                val separator = if (current.isEmpty()) 0 else 1
                if (current.isNotEmpty() &&
                    currentLength + separator + line.length > MAX_CHUNK_CHARS
                ) {
                    chunks += current.joinToString("\n")
                    current = ArrayList()
                    currentLength = 0
                }
                val nextSeparator = if (current.isEmpty()) 0 else 1
                currentLength += nextSeparator + line.length
                current += line
            }
            if (current.isNotEmpty() || chunks.isEmpty()) chunks += current.joinToString("\n")
            return chunks
        }
    }
}
