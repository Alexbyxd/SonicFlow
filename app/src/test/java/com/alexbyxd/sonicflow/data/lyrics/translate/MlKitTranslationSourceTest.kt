package com.alexbyxd.sonicflow.data.lyrics.translate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MlKitTranslationSourceTest {

    @Test
    fun `a failed model status check is a typed failure instead of a download`() {
        val engine = FakeMlKitTranslationEngine().apply {
            identifyHandler = { "en" }
            statusCheckFailure = IllegalStateException("status check exploded")
        }
        val source = MlKitTranslationSource(engine)
        val events = mutableListOf<Boolean>()
        source.setModelDownloadListener { events += it }

        val outcome = source.translate("Midnight static", "es")

        assertEquals(
            SourceTranslationOutcome.Failure(
                TranslationFailureReason.SERVICE_ERROR,
                "ML Kit model status check failed: status check exploded"
            ),
            outcome
        )
        assertTrue(engine.downloadCalls.isEmpty())
        assertTrue(engine.translateCalls.isEmpty())
        assertTrue(events.isEmpty())
    }

    @Test
    fun `an interrupted model status check restores the interrupt and surfaces a typed failure`() {
        val engine = FakeMlKitTranslationEngine().apply {
            identifyHandler = { "en" }
            statusCheckFailure = InterruptedException("status check interrupted")
        }
        val source = MlKitTranslationSource(engine)
        val events = mutableListOf<Boolean>()
        source.setModelDownloadListener { events += it }

        val outcome = source.translate("Midnight static", "es")
        val wasInterrupted = Thread.currentThread().isInterrupted
        Thread.interrupted()

        assertTrue(wasInterrupted)
        assertEquals(
            SourceTranslationOutcome.Failure(
                TranslationFailureReason.SERVICE_ERROR,
                "ML Kit model status check was interrupted"
            ),
            outcome
        )
        assertTrue(engine.downloadCalls.isEmpty())
        assertTrue(engine.translateCalls.isEmpty())
        assertTrue(events.isEmpty())
    }

    @Test
    fun `a missing model reports the download window so the UI can show it`() {
        val engine = FakeMlKitTranslationEngine(downloaded = mutableSetOf("es")).apply {
            identifyHandler = { "en" }
            translateHandler = { text, _, _ -> "ES:$text" }
        }
        val source = MlKitTranslationSource(engine)
        val events = mutableListOf<Boolean>()
        source.setModelDownloadListener { events += it }

        val outcome = source.translate("Midnight static", "es")

        assertTrue(outcome is SourceTranslationOutcome.Translated)
        assertEquals(listOf(true, false), events)
    }

    @Test
    fun `a failed download still closes the download window`() {
        val engine = FakeMlKitTranslationEngine(downloaded = mutableSetOf("es")).apply {
            identifyHandler = { "en" }
            downloadSucceeds = false
        }
        val source = MlKitTranslationSource(engine)
        val events = mutableListOf<Boolean>()
        source.setModelDownloadListener { events += it }

        val outcome = source.translate("Midnight static", "es")

        assertTrue(outcome is SourceTranslationOutcome.Failure)
        assertEquals(listOf(true, false), events)
    }

    @Test
    fun `a successful translation keeps the line count and maps es-419 onto ML Kit Spanish`() {
        val engine = FakeMlKitTranslationEngine().apply {
            identifyHandler = { "en" }
            translateHandler = { text, _, _ ->
                text.replace("Midnight static", "Estática de medianoche")
                    .replace("On the radio", "En la radio")
            }
        }
        val source = MlKitTranslationSource(engine)

        val outcome = source.translate("Midnight static\nOn the radio", "es-419")

        assertEquals(
            SourceTranslationOutcome.Translated(
                text = "Estática de medianoche\nEn la radio",
                sourceLanguage = "en"
            ),
            outcome
        )
        assertEquals(
            listOf(Triple("Midnight static\nOn the radio", "en", "es")),
            engine.translateCalls
        )
    }

    @Test
    fun `a chunk that loses a line is retried line by line`() {
        val engine = FakeMlKitTranslationEngine().apply {
            identifyHandler = { "en" }
            translateHandler = { text, _, _ ->
                // A whole-chunk call collapses both lines into one; a single line works.
                if (text.contains('\n')) "Estática de medianoche"
                else "ES:$text"
            }
        }
        val source = MlKitTranslationSource(engine)

        val outcome = source.translate("Midnight static\nOn the radio", "es")

        assertEquals(
            SourceTranslationOutcome.Translated(
                text = "ES:Midnight static\nES:On the radio",
                sourceLanguage = "en"
            ),
            outcome
        )
    }

    @Test
    fun `blank lines dropped by the engine are restored so the line count survives`() {
        val engine = FakeMlKitTranslationEngine().apply {
            identifyHandler = { "en" }
            translateHandler = { text, _, _ ->
                text.split('\n').filter { it.isNotBlank() }.joinToString("\n") { "ES:$it" }
            }
        }
        val source = MlKitTranslationSource(engine)

        val outcome = source.translate("Midnight static\n\nOn the radio", "es")

        assertEquals(
            SourceTranslationOutcome.Translated(
                text = "ES:Midnight static\n\nES:On the radio",
                sourceLanguage = "en"
            ),
            outcome
        )
    }

    @Test
    fun `an engine that returns nothing for a line is a clean malformed response`() {
        val engine = FakeMlKitTranslationEngine().apply {
            identifyHandler = { "en" }
            translateHandler = { _, _, _ -> "" }
        }
        val source = MlKitTranslationSource(engine)

        val outcome = source.translate("Midnight static", "es")

        assertEquals(
            SourceTranslationOutcome.Failure(
                TranslationFailureReason.MALFORMED_RESPONSE,
                "ML Kit returned a translation that could not be aligned with the source lines"
            ),
            outcome
        )
    }

    @Test
    fun `missing models are downloaded before translating`() {
        val engine = FakeMlKitTranslationEngine(downloaded = mutableSetOf("es")).apply {
            identifyHandler = { "en" }
            translateHandler = { text, _, _ -> text.uppercase() }
        }
        val source = MlKitTranslationSource(engine)

        val outcome = source.translate("Midnight static", "es")

        assertEquals(
            SourceTranslationOutcome.Translated(
                text = "MIDNIGHT STATIC",
                sourceLanguage = "en"
            ),
            outcome
        )
        assertEquals(listOf("en"), engine.downloadCalls)
        assertEquals(listOf("en", "es"), engine.isDownloadedCalls)
    }

    @Test
    fun `a model that cannot be downloaded is a typed failure before any translation`() {
        val engine = FakeMlKitTranslationEngine(downloaded = mutableSetOf("es")).apply {
            identifyHandler = { "en" }
            downloadSucceeds = false
        }
        val source = MlKitTranslationSource(engine)

        val outcome = source.translate("Midnight static", "es")

        assertEquals(
            SourceTranslationOutcome.Failure(
                TranslationFailureReason.SERVICE_ERROR,
                "ML Kit model for en is not available"
            ),
            outcome
        )
        assertEquals(listOf("en"), engine.downloadCalls)
        assertTrue(engine.translateCalls.isEmpty())
    }

    @Test
    fun `lyrics already in the target language are recognized without downloading or translating`() {
        val engine = FakeMlKitTranslationEngine(downloaded = mutableSetOf()).apply {
            identifyHandler = { "es" }
        }
        val source = MlKitTranslationSource(engine)

        val outcome = source.translate("No puedo dormir esta noche", "es-419")

        assertEquals(SourceTranslationOutcome.AlreadyInLanguage("es"), outcome)
        assertTrue(engine.downloadCalls.isEmpty())
        assertTrue(engine.translateCalls.isEmpty())
    }

    @Test
    fun `ML Kit reporting the same language pair maps to already in language`() {
        val engine = FakeMlKitTranslationEngine().apply {
            identifyHandler = { "en" }
            translateHandler = { _, _, _ -> throw MlKitSameLanguageException() }
        }
        val source = MlKitTranslationSource(engine)

        val outcome = source.translate("Midnight static", "es-419")

        assertEquals(SourceTranslationOutcome.AlreadyInLanguage("es"), outcome)
    }

    @Test
    fun `an exception from the translator never escapes the source`() {
        val engine = FakeMlKitTranslationEngine().apply {
            identifyHandler = { "en" }
            translateHandler = { _, _, _ -> throw IllegalStateException("engine exploded") }
        }
        val source = MlKitTranslationSource(engine)

        val outcome = source.translate("Midnight static", "es")

        assertEquals(
            SourceTranslationOutcome.Failure(
                TranslationFailureReason.SERVICE_ERROR,
                "engine exploded"
            ),
            outcome
        )
    }

    @Test
    fun `supported language tags are reported and an uncovered target is a typed failure`() {
        val engine = FakeMlKitTranslationEngine(supported = setOf("es", "en"))
        val source = MlKitTranslationSource(engine)

        assertEquals(setOf("es", "en"), source.supportedLanguages)

        val outcome = source.translate("Midnight static", "ja")

        assertEquals(
            SourceTranslationOutcome.Failure(
                TranslationFailureReason.SERVICE_ERROR,
                "ML Kit does not support target language: ja"
            ),
            outcome
        )
        assertTrue(engine.translateCalls.isEmpty())
    }

    @Test
    fun `an undetermined source language is a typed failure so the fallback runs`() {
        val engine = FakeMlKitTranslationEngine().apply {
            identifyHandler = { "und" }
        }
        val source = MlKitTranslationSource(engine)

        val outcome = source.translate("Midnight static", "es")

        assertEquals(
            SourceTranslationOutcome.Failure(
                TranslationFailureReason.SERVICE_ERROR,
                "ML Kit could not identify the lyric language"
            ),
            outcome
        )
        assertTrue(engine.translateCalls.isEmpty())
    }
}
