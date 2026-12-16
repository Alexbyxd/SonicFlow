package com.alexbyxd.sonicflow.data.lyrics.translate

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.URLEncoder

/**
 * Keyless default translation source backed by the public MyMemory API.
 *
 * `GET https://api.mymemory.translated.net/get?q=<text>&langpair=<src>|<tgt>`
 * answers with `responseData.translatedText` and, when the source is
 * `autodetect`, `responseData.detectedLanguage`.
 *
 * Request strategy:
 * - MyMemory caps `q` at 500 characters, so the sung lines are batched into
 *   newline-joined chunks of at most [MAX_CHUNK_CHARS] raw characters. A whole
 *   song is therefore a handful of requests instead of one per line or word,
 *   and newlines survive the round trip so the translated line count still maps
 *   onto the original timings.
 * - The first chunk asks for `autodetect|target`, which returns the detected
 *   language together with the translation in a single request. Later chunks
 *   reuse that detected source. When the lyrics already are in the target
 *   language MyMemory rejects the pair with `403 PLEASE SELECT TWO DISTINCT
 *   LANGUAGES`, which is mapped to [SourceTranslationOutcome.AlreadyInLanguage]
 *   — the language gate therefore costs one request and no separate detect call.
 * - A song needing more than [MAX_REQUESTS_PER_SONG] chunks fails cleanly before
 *   any request is sent, so the per-song budget is never exceeded.
 *
 * Every failure — HTTP null, thrown exception, non-200 `responseStatus`,
 * `quotaFinished`, malformed body, lost line alignment — is a typed outcome.
 */
class MyMemoryTranslationSource(
    private val http: TranslationHttp,
    private val endpoint: String = ENDPOINT
) : LyricsTranslationSource {

    override fun translate(text: String, targetLanguage: String): SourceTranslationOutcome {
        val target = TranslationLanguages.base(targetLanguage)
        if (target.isBlank()) {
            return SourceTranslationOutcome.Failure(
                TranslationFailureReason.SERVICE_ERROR,
                "Unsupported target language: $targetLanguage"
            )
        }

        val chunks = chunk(text.split('\n'))
        if (chunks.size > MAX_REQUESTS_PER_SONG) {
            return SourceTranslationOutcome.Failure(
                TranslationFailureReason.SERVICE_ERROR,
                "Translation needs ${chunks.size} requests, budget is $MAX_REQUESTS_PER_SONG"
            )
        }

        var sourceLanguage: String? = null
        val translatedChunks = ArrayList<String>(chunks.size)

        chunks.forEach { chunk ->
            val requestSource = sourceLanguage ?: AUTODETECT
            val raw = getOrNull(requestUrl(endpoint, chunk, requestSource, target))
                ?: return SourceTranslationOutcome.Failure(TranslationFailureReason.NETWORK)
            when (val outcome = parseResponse(raw, target)) {
                is SourceTranslationOutcome.Failure -> return outcome
                is SourceTranslationOutcome.AlreadyInLanguage -> {
                    if (sourceLanguage != null) {
                        return SourceTranslationOutcome.Failure(
                            TranslationFailureReason.SERVICE_ERROR,
                            "Service rejected the detected language pair on a later chunk"
                        )
                    }
                    return outcome
                }
                is SourceTranslationOutcome.Translated -> {
                    val expectedLines = chunk.count { it == '\n' } + 1
                    if (outcome.text.count { it == '\n' } + 1 != expectedLines) {
                        return SourceTranslationOutcome.Failure(
                            TranslationFailureReason.MALFORMED_RESPONSE,
                            "Translated line count did not match the source chunk"
                        )
                    }
                    if (sourceLanguage == null && outcome.sourceLanguage.isNotBlank()) {
                        sourceLanguage = outcome.sourceLanguage
                    }
                    translatedChunks += outcome.text
                }
            }
        }

        return SourceTranslationOutcome.Translated(
            text = translatedChunks.joinToString("\n"),
            sourceLanguage = sourceLanguage.orEmpty()
        )
    }

    private fun getOrNull(url: String): String? {
        return try {
            http.get(url)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val ENDPOINT = "https://api.mymemory.translated.net/get"

        /** MyMemory rejects `q` over 500 characters; stayed well below it. */
        const val MAX_CHUNK_CHARS = 480

        /** Sane per-song request budget for a public, anonymous service. */
        const val MAX_REQUESTS_PER_SONG = 8

        const val AUTODETECT = "autodetect"
        private const val DISTINCT_LANGUAGES_MARKER = "SELECT TWO DISTINCT LANGUAGES"
        private const val WARNING_MARKER = "MYMEMORY WARNING"

        fun requestUrl(baseUrl: String, text: String, source: String, target: String): String =
            "$baseUrl?q=${encode(text)}&langpair=${encode("$source|$target")}"

        /**
         * Maps a MyMemory `/get` body to an outcome. Public so response mapping
         * stays testable without the network.
         */
        fun parseResponse(body: String?, target: String): SourceTranslationOutcome {
            val root = parseJsonObject(body)
                ?: return SourceTranslationOutcome.Failure(TranslationFailureReason.MALFORMED_RESPONSE)

            if (root.booleanOrFalse("quotaFinished")) {
                return SourceTranslationOutcome.Failure(
                    TranslationFailureReason.SERVICE_ERROR,
                    "Daily translation quota finished"
                )
            }

            val status = root.stringOrNull("responseStatus")
                ?: return SourceTranslationOutcome.Failure(TranslationFailureReason.MALFORMED_RESPONSE)
            val details = root.stringOrNull("responseDetails")
            if (status != "200") {
                if (status == "403" &&
                    details?.contains(DISTINCT_LANGUAGES_MARKER, ignoreCase = true) == true
                ) {
                    return SourceTranslationOutcome.AlreadyInLanguage(TranslationLanguages.base(target))
                }
                return SourceTranslationOutcome.Failure(
                    TranslationFailureReason.SERVICE_ERROR,
                    details ?: "responseStatus=$status"
                )
            }

            val data = root.get("responseData")
                ?.takeIf { it.isJsonObject }
                ?.asJsonObject
                ?: return SourceTranslationOutcome.Failure(TranslationFailureReason.MALFORMED_RESPONSE)
            val translated = data.stringOrNull("translatedText")
                ?: return SourceTranslationOutcome.Failure(TranslationFailureReason.MALFORMED_RESPONSE)
            if (translated.startsWith(WARNING_MARKER, ignoreCase = true)) {
                return SourceTranslationOutcome.Failure(
                    TranslationFailureReason.SERVICE_ERROR,
                    translated
                )
            }

            val detected = TranslationLanguages.base(data.stringOrNull("detectedLanguage"))
            if (detected.isNotBlank() && detected == TranslationLanguages.base(target)) {
                return SourceTranslationOutcome.AlreadyInLanguage(detected)
            }
            return SourceTranslationOutcome.Translated(
                text = translated,
                sourceLanguage = detected
            )
        }

        private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

        private fun chunk(lines: List<String>): List<String> {
            val chunks = ArrayList<String>()
            val current = StringBuilder()
            lines.forEach { line ->
                val candidateLength =
                    if (current.isEmpty()) line.length else current.length + 1 + line.length
                if (current.isNotEmpty() && candidateLength > MAX_CHUNK_CHARS) {
                    chunks += current.toString()
                    current.setLength(0)
                }
                if (current.isNotEmpty()) current.append('\n')
                current.append(line)
            }
            if (current.isNotEmpty() || chunks.isEmpty()) chunks += current.toString()
            return chunks
        }

        private fun parseJsonObject(body: String?): JsonObject? {
            if (body.isNullOrBlank()) return null
            return try {
                JsonParser.parseString(body).takeIf { it.isJsonObject }?.asJsonObject
            } catch (_: Exception) {
                null
            }
        }

        private fun JsonObject.booleanOrFalse(name: String): Boolean {
            val element = get(name) ?: return false
            if (element.isJsonNull || !element.isJsonPrimitive) return false
            val primitive = element.asJsonPrimitive
            return primitive.isBoolean && primitive.asBoolean
        }

        private fun JsonObject.stringOrNull(name: String): String? {
            val element: JsonElement = get(name) ?: return null
            if (element.isJsonNull || !element.isJsonPrimitive) return null
            return element.asString.takeIf { it.isNotBlank() }
        }
    }
}
