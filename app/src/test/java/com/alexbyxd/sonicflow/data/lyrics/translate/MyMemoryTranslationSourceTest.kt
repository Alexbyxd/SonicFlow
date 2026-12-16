package com.alexbyxd.sonicflow.data.lyrics.translate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class MyMemoryTranslationSourceTest {

    @Test
    fun `a hit maps responseData translatedText and detectedLanguage to a translated outcome`() {
        val http = FakeTranslationHttp(getHandler = { TranslationFixtures.MYMEMORY_HIT })
        val source = MyMemoryTranslationSource(http)

        val outcome = source.translate("Midnight static on the radio", "es-419")

        assertEquals(
            SourceTranslationOutcome.Translated(
                text = "Interferencias en la radio a medianoche",
                sourceLanguage = "en"
            ),
            outcome
        )
    }

    @Test
    fun `the request URL for a Spanish target is exact and uses the regional tag as bare es`() {
        val http = FakeTranslationHttp(getHandler = { TranslationFixtures.MYMEMORY_HIT })
        val source = MyMemoryTranslationSource(http)

        source.translate("Midnight static on the radio", "es-419")

        assertEquals(
            "https://api.mymemory.translated.net/get" +
                "?q=Midnight+static+on+the+radio&langpair=autodetect%7Ces",
            http.requests.single().url
        )
        assertEquals("GET", http.requests.single().method)
    }

    @Test
    fun `accents and punctuation in a line are URL encoded`() {
        val http = FakeTranslationHttp(getHandler = { TranslationFixtures.MYMEMORY_HIT })
        val source = MyMemoryTranslationSource(http)

        source.translate("Café, ¿qué tal? ¡Sí!", "es")

        assertEquals(
            "https://api.mymemory.translated.net/get" +
                "?q=Caf%C3%A9%2C+%C2%BFqu%C3%A9+tal%3F+%C2%A1S%C3%AD%21&langpair=autodetect%7Ces",
            http.requests.single().url
        )
    }

    @Test
    fun `multi line lyrics travel in one request with newlines encoded and stay line aligned`() {
        val http = FakeTranslationHttp(getHandler = { TranslationFixtures.MYMEMORY_MULTILINE_HIT })
        val source = MyMemoryTranslationSource(http)

        val outcome = source.translate("Midnight static\nOn the radio", "es")

        assertEquals(
            SourceTranslationOutcome.Translated(
                text = "Estática de medianoche\nEn la radio",
                sourceLanguage = "en"
            ),
            outcome
        )
        val request = http.requests.single()
        assertTrue(request.url.contains("q=Midnight+static%0AOn+the+radio&"))
    }

    @Test
    fun `a non 200 responseStatus is a typed service failure`() {
        val http = FakeTranslationHttp(getHandler = { TranslationFixtures.MYMEMORY_SERVER_ERROR })
        val source = MyMemoryTranslationSource(http)

        val outcome = source.translate("Hello", "es")

        assertTrue(outcome is SourceTranslationOutcome.Failure)
        val failure = outcome as SourceTranslationOutcome.Failure
        assertEquals(TranslationFailureReason.SERVICE_ERROR, failure.reason)
        assertTrue(failure.detail.orEmpty().contains("INVALID LANGUAGE PAIR"))
    }

    @Test
    fun `quotaFinished true is a typed service failure`() {
        val http = FakeTranslationHttp(getHandler = { TranslationFixtures.MYMEMORY_QUOTA_FINISHED })
        val source = MyMemoryTranslationSource(http)

        val outcome = source.translate("Hello", "es")

        assertTrue(outcome is SourceTranslationOutcome.Failure)
        assertEquals(
            TranslationFailureReason.SERVICE_ERROR,
            (outcome as SourceTranslationOutcome.Failure).reason
        )
    }

    @Test
    fun `a malformed body maps to a malformed response failure`() {
        val cases = listOf(
            TranslationFixtures.MYMEMORY_MALFORMED_BODY to "html",
            TranslationFixtures.MYMEMORY_MISSING_TEXT to "missing translatedText",
            TranslationFixtures.MYMEMORY_MISSING_DATA to "missing responseData",
            TranslationFixtures.TRANSLATE_EMPTY_BODY to "empty body"
        )
        cases.forEach { (body, label) ->
            val source = MyMemoryTranslationSource(FakeTranslationHttp(getHandler = { body }))

            val outcome = source.translate("Hello", "es")

            assertEquals(
                label,
                SourceTranslationOutcome.Failure(TranslationFailureReason.MALFORMED_RESPONSE),
                outcome
            )
        }
    }

    @Test
    fun `a distinct languages rejection means the lyrics are already in the target language`() {
        val http = FakeTranslationHttp(getHandler = { TranslationFixtures.MYMEMORY_ALREADY_IN_LANGUAGE })
        val source = MyMemoryTranslationSource(http)

        val outcome = source.translate("No puedo dormir esta noche", "es-419")

        assertEquals(SourceTranslationOutcome.AlreadyInLanguage("es"), outcome)
        assertEquals(1, http.requests.size)
    }

    @Test
    fun `a thrown IO error maps to a network failure instead of escaping`() {
        val source = MyMemoryTranslationSource(
            FakeTranslationHttp(getHandler = { throw IOException("no route to host") })
        )

        val outcome = source.translate("Hello", "es")

        assertTrue(outcome is SourceTranslationOutcome.Failure)
        assertEquals(
            TranslationFailureReason.NETWORK,
            (outcome as SourceTranslationOutcome.Failure).reason
        )
    }

    @Test
    fun `a null http answer maps to a network failure`() {
        val source = MyMemoryTranslationSource(FakeTranslationHttp(getHandler = { null }))

        val outcome = source.translate("Hello", "es")

        assertEquals(
            SourceTranslationOutcome.Failure(TranslationFailureReason.NETWORK),
            outcome
        )
    }

    @Test
    fun `a response with a different line count than its chunk is rejected`() {
        val http = FakeTranslationHttp(getHandler = { TranslationFixtures.MYMEMORY_HIT })
        val source = MyMemoryTranslationSource(http)

        val outcome = source.translate("Line one\nLine two", "es")

        assertTrue(outcome is SourceTranslationOutcome.Failure)
        assertEquals(
            TranslationFailureReason.MALFORMED_RESPONSE,
            (outcome as SourceTranslationOutcome.Failure).reason
        )
    }

    @Test
    fun `long lyrics are batched into chunks and later chunks reuse the detected source language`() {
        val lines = listOf("a".repeat(300), "b".repeat(300), "c".repeat(300))
        val responses = ArrayDeque(
            listOf(
                """{"responseStatus":200,"quotaFinished":false,"responseData":{"translatedText":"${"x".repeat(300)}","detectedLanguage":"en"}}""",
                """{"responseStatus":200,"quotaFinished":false,"responseData":{"translatedText":"${"y".repeat(300)}"}}""",
                """{"responseStatus":200,"quotaFinished":false,"responseData":{"translatedText":"${"z".repeat(300)}"}}"""
            )
        )
        val http = FakeTranslationHttp(getHandler = { responses.removeFirst() })
        val source = MyMemoryTranslationSource(http)

        val outcome = source.translate(lines.joinToString("\n"), "es")

        assertEquals(
            SourceTranslationOutcome.Translated(
                text = listOf("x".repeat(300), "y".repeat(300), "z".repeat(300)).joinToString("\n"),
                sourceLanguage = "en"
            ),
            outcome
        )
        assertEquals(3, http.requests.size)
        assertTrue(http.requests[0].url.endsWith("langpair=autodetect%7Ces"))
        assertTrue(http.requests[1].url.endsWith("langpair=en%7Ces"))
        assertTrue(http.requests[2].url.endsWith("langpair=en%7Ces"))
    }

    @Test
    fun `a song needing more requests than the per song budget fails cleanly without any request`() {
        val lines = List(MyMemoryTranslationSource.MAX_REQUESTS_PER_SONG + 1) { "w".repeat(400) }
        val http = FakeTranslationHttp(getHandler = { error("no request may be sent over budget") })
        val source = MyMemoryTranslationSource(http)

        val outcome = source.translate(lines.joinToString("\n"), "es")

        assertTrue(outcome is SourceTranslationOutcome.Failure)
        assertEquals(
            TranslationFailureReason.SERVICE_ERROR,
            (outcome as SourceTranslationOutcome.Failure).reason
        )
        assertTrue(http.requests.isEmpty())
    }
}
