package com.alexbyxd.sonicflow.data.lyrics.translate

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class LibreTranslateClientTest {

    @Test
    fun `a successful translate body maps to the translated text`() {
        val client = LibreTranslateClient(
            FakeTranslationHttp { _, _ -> TranslationFixtures.TRANSLATE_HIT }
        )

        val outcome = client.translate(
            endpoint = TranslationEndpoint.DEFAULT_BASE_URL,
            text = "Midnight static on the radio",
            source = "en",
            target = "es"
        )

        assertEquals(
            TranslationOutcome.Success("Estática de medianoche en la radio"),
            outcome
        )
    }

    @Test
    fun `translate posts q source target and format to the configured endpoint`() {
        val http = FakeTranslationHttp { _, _ -> TranslationFixtures.TRANSLATE_HIT }
        val client = LibreTranslateClient(http)

        client.translate(
            endpoint = "https://mirror.example/base/",
            text = "Midnight static",
            source = "en",
            target = "es"
        )

        val request = http.requests.single()
        assertEquals("https://mirror.example/base/translate", request.url)
        val json = JsonParser.parseString(request.body).asJsonObject
        assertEquals("Midnight static", json.get("q").asString)
        assertEquals("en", json.get("source").asString)
        assertEquals("es", json.get("target").asString)
        assertEquals("text", json.get("format").asString)
    }

    @Test
    fun `an error body maps to a typed service failure`() {
        val client = LibreTranslateClient(
            FakeTranslationHttp { _, _ -> TranslationFixtures.TRANSLATE_ERROR_BODY }
        )

        val outcome = client.translate(
            endpoint = TranslationEndpoint.DEFAULT_BASE_URL,
            text = "Hello",
            source = "en",
            target = "es"
        )

        assertTrue(outcome is TranslationOutcome.Failure)
        val failure = outcome as TranslationOutcome.Failure
        assertEquals(TranslationFailureReason.SERVICE_ERROR, failure.reason)
        assertTrue(failure.detail.orEmpty().contains("unsupported language pair"))
    }

    @Test
    fun `a malformed body maps to a malformed response failure`() {
        val client = LibreTranslateClient(
            FakeTranslationHttp { _, _ -> TranslationFixtures.TRANSLATE_MALFORMED_BODY }
        )

        val outcome = client.translate(
            endpoint = TranslationEndpoint.DEFAULT_BASE_URL,
            text = "Hello",
            source = "en",
            target = "es"
        )

        assertEquals(
            TranslationOutcome.Failure(TranslationFailureReason.MALFORMED_RESPONSE),
            outcome
        )
    }

    @Test
    fun `an empty body maps to a malformed response failure`() {
        val client = LibreTranslateClient(
            FakeTranslationHttp { _, _ -> TranslationFixtures.TRANSLATE_EMPTY_BODY }
        )

        val outcome = client.translate(
            endpoint = TranslationEndpoint.DEFAULT_BASE_URL,
            text = "Hello",
            source = "en",
            target = "es"
        )

        assertEquals(
            TranslationOutcome.Failure(TranslationFailureReason.MALFORMED_RESPONSE),
            outcome
        )
    }

    @Test
    fun `a thrown IO error maps to a network failure instead of escaping`() {
        val client = LibreTranslateClient(
            FakeTranslationHttp { _, _ -> throw IOException("no route to host") }
        )

        val outcome = client.translate(
            endpoint = TranslationEndpoint.DEFAULT_BASE_URL,
            text = "Hello",
            source = "en",
            target = "es"
        )

        assertTrue(outcome is TranslationOutcome.Failure)
        assertEquals(
            TranslationFailureReason.NETWORK,
            (outcome as TranslationOutcome.Failure).reason
        )
    }

    @Test
    fun `a null http answer maps to a network failure`() {
        val client = LibreTranslateClient(FakeTranslationHttp { _, _ -> null })

        val outcome = client.translate(
            endpoint = TranslationEndpoint.DEFAULT_BASE_URL,
            text = "Hello",
            source = "en",
            target = "es"
        )

        assertEquals(
            TranslationOutcome.Failure(TranslationFailureReason.NETWORK),
            outcome
        )
    }

    @Test
    fun `detect maps a language array hit to the detected language`() {
        val http = FakeTranslationHttp { _, _ -> TranslationFixtures.DETECT_HIT }
        val client = LibreTranslateClient(http)

        val outcome = client.detect(
            endpoint = "https://mirror.example",
            text = "Midnight static on the radio"
        )

        assertEquals(DetectionOutcome.Detected("en"), outcome)
        assertEquals("https://mirror.example/detect", http.requests.single().url)
        val json = JsonParser.parseString(http.requests.single().body).asJsonObject
        assertEquals("Midnight static on the radio", json.get("q").asString)
    }

    @Test
    fun `detect maps an error body and malformed body to failures`() {
        val errorClient = LibreTranslateClient(
            FakeTranslationHttp { _, _ -> TranslationFixtures.DETECT_ERROR_BODY }
        )
        val malformedClient = LibreTranslateClient(
            FakeTranslationHttp { _, _ -> TranslationFixtures.DETECT_MALFORMED_BODY }
        )

        val error = errorClient.detect(TranslationEndpoint.DEFAULT_BASE_URL, "Hello")
        val malformed = malformedClient.detect(TranslationEndpoint.DEFAULT_BASE_URL, "Hello")

        assertTrue(error is DetectionOutcome.Failure)
        assertEquals(
            TranslationFailureReason.SERVICE_ERROR,
            (error as DetectionOutcome.Failure).reason
        )
        assertEquals(
            DetectionOutcome.Failure(TranslationFailureReason.MALFORMED_RESPONSE),
            malformed
        )
    }

    @Test
    fun `endpoint helpers accept a base url or a full translate url`() {
        assertEquals(
            "https://translate.argosopentech.com/translate",
            TranslationEndpoint.translateUrl(null)
        )
        assertEquals(
            "https://translate.argosopentech.com/detect",
            TranslationEndpoint.detectUrl("  https://translate.argosopentech.com/ ")
        )
        assertEquals(
            "https://mirror.example/translate",
            TranslationEndpoint.translateUrl("https://mirror.example/translate")
        )
        assertEquals(
            "https://mirror.example/detect",
            TranslationEndpoint.detectUrl("https://mirror.example/translate")
        )
    }
}
