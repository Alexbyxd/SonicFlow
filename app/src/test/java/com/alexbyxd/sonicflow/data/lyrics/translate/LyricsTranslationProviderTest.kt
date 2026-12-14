package com.alexbyxd.sonicflow.data.lyrics.translate

import com.alexbyxd.sonicflow.data.lyrics.ParsedLyrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class LyricsTranslationProviderTest {

    private fun sourceLyrics() = ParsedLyrics(
        lines = listOf(
            com.alexbyxd.sonicflow.data.lyrics.LyricLine(
                startTimeMs = 1000L,
                content = "Midnight static",
                endTimeMs = 2500L
            ),
            com.alexbyxd.sonicflow.data.lyrics.LyricLine(
                startTimeMs = 3000L,
                content = "On the radio",
                endTimeMs = 4500L
            )
        ),
        isSynced = true,
        isWordByWord = false
    )

    @Test
    fun `a translated song is cached and the service is only hit once`() {
        val http = FakeTranslationHttp { url, _ ->
            if (url.endsWith("/detect")) {
                TranslationFixtures.DETECT_HIT
            } else {
                """{"translatedText":"Estática de medianoche\nEn la radio"}"""
            }
        }
        val provider = LyricsTranslationProvider(
            http = http,
            endpointProvider = { "https://mirror.example" }
        )

        val first = provider.translate("song-1", sourceLyrics(), "es-419")
        val second = provider.translate("song-1", sourceLyrics(), "es")

        assertTrue(first is LyricsTranslationResult.Translated)
        val firstTranslated = first as LyricsTranslationResult.Translated
        assertEquals(listOf("Estática de medianoche", "En la radio"), firstTranslated.lyrics.lines.map { it.content })
        assertEquals("en", firstTranslated.sourceLanguage)
        assertEquals(first, second)
        assertEquals(2, http.requests.size)
        assertEquals("https://mirror.example/detect", http.requests[0].url)
        assertEquals("https://mirror.example/translate", http.requests[1].url)
    }

    @Test
    fun `already in target language does no translate request and is cached`() {
        val http = FakeTranslationHttp { url, _ ->
            if (url.endsWith("/detect")) {
                """[{"confidence":99.0,"language":"es"}]"""
            } else {
                error("translate must not be called when lyrics are already in the target language")
            }
        }
        val cache = LyricsTranslationCache()
        val provider = LyricsTranslationProvider(
            http = http,
            endpointProvider = { "https://mirror.example" },
            cache = cache
        )

        val first = provider.translate("song-2", sourceLyrics(), "es-419")
        val second = provider.translate("song-2", sourceLyrics(), "es")

        assertEquals(LyricsTranslationResult.AlreadyInLanguage("es"), first)
        assertEquals(LyricsTranslationResult.AlreadyInLanguage("es"), second)
        assertEquals(1, http.requests.size)
        assertTrue(http.requests.single().url.endsWith("/detect"))
        assertEquals(CachedTranslation.AlreadyInLanguage("es"), cache.get("song-2", "es"))
    }

    @Test
    fun `cache stores a hit and an already outcome separately by song and target`() {
        val cache = LyricsTranslationCache()
        val translated = CachedTranslation.Translated(sourceLyrics(), "en")
        val already = CachedTranslation.AlreadyInLanguage("es")

        cache.put("song-a", "es", translated)
        cache.put("song-b", "es", already)
        cache.put("song-a", "en", CachedTranslation.AlreadyInLanguage("en"))

        assertEquals(translated, cache.get("song-a", "es"))
        assertEquals(translated, cache.get("SONG-A", "es-419"))
        assertEquals(already, cache.get("song-b", "es"))
        assertEquals(CachedTranslation.AlreadyInLanguage("en"), cache.get("song-a", "en"))
        assertEquals(null, cache.get("song-a", "fr"))

        cache.clear()
        assertEquals(null, cache.get("song-a", "es"))
    }

    @Test
    fun `a failed translation is not cached so retry can ask again`() {
        var calls = 0
        val http = FakeTranslationHttp { url, _ ->
            calls++
            if (url.endsWith("/detect") && calls == 1) {
                throw IOException("offline")
            }
            if (url.endsWith("/detect")) {
                TranslationFixtures.DETECT_HIT
            } else {
                """{"translatedText":"Estática de medianoche\nEn la radio"}"""
            }
        }
        val provider = LyricsTranslationProvider(http = http, endpointProvider = { "https://mirror.example" })

        val first = provider.translate("song-3", sourceLyrics(), "es")
        val second = provider.translate("song-3", sourceLyrics(), "es")

        assertTrue(first is LyricsTranslationResult.Failure)
        assertEquals(TranslationFailureReason.NETWORK, (first as LyricsTranslationResult.Failure).reason)
        assertTrue(second is LyricsTranslationResult.Translated)
        assertEquals(3, http.requests.size)
    }
}
