package com.alexbyxd.sonicflow.data.lyrics.translate

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * Request/response mapping for a keyless LibreTranslate-compatible service.
 *
 * `/translate` takes a JSON POST with `q`, `source`, `target` and `format`;
 * `/detect` takes `q` and answers with an array carrying `language`. Every
 * failure is returned as a typed outcome — nothing here throws.
 */
class LibreTranslateClient(
    private val http: TranslationHttp
) {

    fun translate(
        endpoint: String,
        text: String,
        source: String,
        target: String
    ): TranslationOutcome {
        val body = JsonObject().apply {
            addProperty("q", text)
            addProperty("source", source)
            addProperty("target", target)
            addProperty("format", "text")
        }.toString()
        val raw = postOrNull(TranslationEndpoint.translateUrl(endpoint), body)
            ?: return TranslationOutcome.Failure(TranslationFailureReason.NETWORK)
        return parseTranslateResponse(raw)
    }

    fun detect(endpoint: String, text: String): DetectionOutcome {
        val body = JsonObject().apply {
            addProperty("q", text)
        }.toString()
        val raw = postOrNull(TranslationEndpoint.detectUrl(endpoint), body)
            ?: return DetectionOutcome.Failure(TranslationFailureReason.NETWORK)
        return parseDetectResponse(raw)
    }

    private fun postOrNull(url: String, body: String): String? {
        return try {
            http.post(url, body)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        fun parseTranslateResponse(body: String?): TranslationOutcome {
            val root = parseJsonObject(body)
                ?: return TranslationOutcome.Failure(TranslationFailureReason.MALFORMED_RESPONSE)
            root.stringOrNull("error")?.let { error ->
                return TranslationOutcome.Failure(TranslationFailureReason.SERVICE_ERROR, error)
            }
            val translated = root.stringOrNull("translatedText")
                ?: return TranslationOutcome.Failure(TranslationFailureReason.MALFORMED_RESPONSE)
            return TranslationOutcome.Success(translated)
        }

        fun parseDetectResponse(body: String?): DetectionOutcome {
            if (body.isNullOrBlank()) {
                return DetectionOutcome.Failure(TranslationFailureReason.MALFORMED_RESPONSE)
            }
            val parsed = try {
                JsonParser.parseString(body)
            } catch (_: Exception) {
                return DetectionOutcome.Failure(TranslationFailureReason.MALFORMED_RESPONSE)
            }
            if (parsed.isJsonObject) {
                val error = parsed.asJsonObject.stringOrNull("error")
                return if (error != null) {
                    DetectionOutcome.Failure(TranslationFailureReason.SERVICE_ERROR, error)
                } else {
                    DetectionOutcome.Failure(TranslationFailureReason.MALFORMED_RESPONSE)
                }
            }
            if (!parsed.isJsonArray) {
                return DetectionOutcome.Failure(TranslationFailureReason.MALFORMED_RESPONSE)
            }
            val item = parsed.asJsonArray.firstOrNull { it.isJsonObject }?.asJsonObject
                ?: return DetectionOutcome.Failure(TranslationFailureReason.MALFORMED_RESPONSE)
            val language = item.stringOrNull("language")
                ?: return DetectionOutcome.Failure(TranslationFailureReason.MALFORMED_RESPONSE)
            return DetectionOutcome.Detected(language)
        }

        private fun parseJsonObject(body: String?): JsonObject? {
            if (body.isNullOrBlank()) return null
            return try {
                JsonParser.parseString(body).takeIf { it.isJsonObject }?.asJsonObject
            } catch (_: Exception) {
                null
            }
        }

        private fun JsonObject.stringOrNull(name: String): String? {
            val element: JsonElement = get(name) ?: return null
            if (element.isJsonNull || !element.isJsonPrimitive) return null
            return element.asString.takeIf { it.isNotBlank() }
        }
    }
}
