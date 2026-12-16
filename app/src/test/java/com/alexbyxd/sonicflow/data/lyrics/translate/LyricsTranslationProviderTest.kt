package com.alexbyxd.sonicflow.data.lyrics.translate

import com.alexbyxd.sonicflow.data.lyrics.LyricLine
import com.alexbyxd.sonicflow.data.lyrics.ParsedLyrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class LyricsTranslationProviderTest {

    private fun sourceLyrics() = ParsedLyrics(
        lines = listOf(
            LyricLine(
                startTimeMs = 1000L,
                content = "Midnight static",
                endTimeMs = 2500L
            ),
            LyricLine(
                startTimeMs = 3000L,
                content = "On the radio",
                endTimeMs = 4500L
            )
        ),
        isSynced = true,
        isWordByWord = false
    )

    private fun myMemorySources(http: TranslationHttp): () -> List<LyricsTranslationSource> =
        { listOf(MyMemoryTranslationSource(http)) }

    @Test
    fun `the provider forwards the model download window of the source that downloads`() {
        val events = mutableListOf<Boolean>()
        val source = object : LyricsTranslationSource {
            private var listener: (Boolean) -> Unit = {}
            override fun setModelDownloadListener(listener: (Boolean) -> Unit) {
                this.listener = listener
            }
            override fun translate(text: String, targetLanguage: String): SourceTranslationOutcome {
                listener(true)
                listener(false)
                return SourceTranslationOutcome.Translated(
                    text = "Estática de medianoche\nEn la radio",
                    sourceLanguage = "en"
                )
            }
        }
        val provider = LyricsTranslationProvider(sourcesProvider = { listOf(source) })

        val result = provider.translate(
            "song-download-window",
            sourceLyrics(),
            "es-419",
            onModelDownload = { events += it }
        )

        assertTrue(result is LyricsTranslationResult.Translated)
        assertEquals(listOf(true, false), events)
    }

    @Test
    fun `ML Kit is tried first and MyMemory takes over when the ML Kit model is unavailable`() {
        val engine = FakeMlKitTranslationEngine(downloaded = mutableSetOf("es")).apply {
            identifyHandler = { "en" }
            downloadSucceeds = false
        }
        val http = FakeTranslationHttp(
            getHandler = { TranslationFixtures.MYMEMORY_MULTILINE_HIT }
        )
        val provider = LyricsTranslationProvider(
            sourcesProvider = {
                listOf(
                    MlKitTranslationSource(engine),
                    MyMemoryTranslationSource(http)
                )
            }
        )

        val result = provider.translate("song-ml-fallback", sourceLyrics(), "es-419")

        assertTrue(result is LyricsTranslationResult.Translated)
        val translated = result as LyricsTranslationResult.Translated
        assertEquals(
            listOf("Estática de medianoche", "En la radio"),
            translated.lyrics.lines.map { it.content }
        )
        assertEquals("en", translated.sourceLanguage)
        assertEquals(listOf("en"), engine.downloadCalls)
        assertTrue(engine.translateCalls.isEmpty())
        assertEquals(1, http.requests.size)
        assertTrue(http.requests.single().url.startsWith(MyMemoryTranslationSource.ENDPOINT))
    }

    @Test
    fun `an ML Kit hit is returned without touching MyMemory`() {
        val engine = FakeMlKitTranslationEngine().apply {
            identifyHandler = { "en" }
            translateHandler = { text, _, _ ->
                text.replace("Midnight static", "Estática de medianoche")
                    .replace("On the radio", "En la radio")
            }
        }
        val http = FakeTranslationHttp(
            getHandler = { error("MyMemory must not be called when ML Kit succeeds") }
        )
        val provider = LyricsTranslationProvider(
            sourcesProvider = {
                listOf(
                    MlKitTranslationSource(engine),
                    MyMemoryTranslationSource(http)
                )
            }
        )

        val result = provider.translate("song-ml-hit", sourceLyrics(), "es-419")

        assertTrue(result is LyricsTranslationResult.Translated)
        assertEquals(
            listOf("Estática de medianoche", "En la radio"),
            (result as LyricsTranslationResult.Translated).lyrics.lines.map { it.content }
        )
        assertEquals(1, engine.translateCalls.size)
        assertTrue(http.requests.isEmpty())
    }

    @Test
    fun `MyMemory is tried first and a hit never touches the LibreTranslate endpoint`() {
        val http = FakeTranslationHttp(
            postHandler = { _, _ ->
                error("LibreTranslate must not be called when MyMemory succeeds")
            },
            getHandler = { TranslationFixtures.MYMEMORY_MULTILINE_HIT }
        )
        val provider = LyricsTranslationProvider(
            sourcesProvider = {
                listOf(
                    MyMemoryTranslationSource(http),
                    LibreTranslateSource(LibreTranslateClient(http)) { "https://mirror.example" }
                )
            }
        )

        val result = provider.translate("song-1", sourceLyrics(), "es-419")

        assertTrue(result is LyricsTranslationResult.Translated)
        val translated = result as LyricsTranslationResult.Translated
        assertEquals(
            listOf("Estática de medianoche", "En la radio"),
            translated.lyrics.lines.map { it.content }
        )
        assertEquals("en", translated.sourceLanguage)
        assertEquals(1, http.requests.size)
        assertEquals("GET", http.requests.single().method)
        assertTrue(http.requests.single().url.startsWith(MyMemoryTranslationSource.ENDPOINT))
    }

    @Test
    fun `a MyMemory failure falls back to the configured LibreTranslate endpoint`() {
        val http = FakeTranslationHttp(
            postHandler = { url, _ ->
                if (url.endsWith("/detect")) {
                    TranslationFixtures.DETECT_HIT
                } else {
                    """{"translatedText":"Estática de medianoche\nEn la radio"}"""
                }
            },
            getHandler = { TranslationFixtures.MYMEMORY_SERVER_ERROR }
        )
        val provider = LyricsTranslationProvider(
            sourcesProvider = {
                listOf(
                    MyMemoryTranslationSource(http),
                    LibreTranslateSource(LibreTranslateClient(http)) { "https://mirror.example" }
                )
            }
        )

        val result = provider.translate("song-1", sourceLyrics(), "es")

        assertTrue(result is LyricsTranslationResult.Translated)
        assertEquals(3, http.requests.size)
        assertTrue(http.requests[0].url.startsWith(MyMemoryTranslationSource.ENDPOINT))
        assertEquals("https://mirror.example/detect", http.requests[1].url)
        assertEquals("https://mirror.example/translate", http.requests[2].url)
    }

    @Test
    fun `a MyMemory failure with no configured endpoint reports the failure cleanly and is not cached`() {
        var fail = true
        val http = FakeTranslationHttp(
            getHandler = {
                if (fail) {
                    TranslationFixtures.MYMEMORY_QUOTA_FINISHED
                } else {
                    TranslationFixtures.MYMEMORY_MULTILINE_HIT
                }
            }
        )
        val provider = LyricsTranslationProvider(sourcesProvider = myMemorySources(http))

        val first = provider.translate("song-3", sourceLyrics(), "es")
        fail = false
        val second = provider.translate("song-3", sourceLyrics(), "es")

        assertTrue(first is LyricsTranslationResult.Failure)
        assertEquals(
            TranslationFailureReason.SERVICE_ERROR,
            (first as LyricsTranslationResult.Failure).reason
        )
        assertTrue(second is LyricsTranslationResult.Translated)
        assertEquals(2, http.requests.size)
    }

    @Test
    fun `a translated song is cached and the service is only hit once`() {
        val http = FakeTranslationHttp(
            getHandler = { TranslationFixtures.MYMEMORY_MULTILINE_HIT }
        )
        val provider = LyricsTranslationProvider(sourcesProvider = myMemorySources(http))

        val first = provider.translate("song-1", sourceLyrics(), "es-419")
        val second = provider.translate("song-1", sourceLyrics(), "es")

        assertTrue(first is LyricsTranslationResult.Translated)
        assertEquals(first, second)
        assertEquals(1, http.requests.size)
    }

    @Test
    fun `MyMemory already in the target language costs one request and is cached`() {
        val http = FakeTranslationHttp(
            getHandler = { TranslationFixtures.MYMEMORY_ALREADY_IN_LANGUAGE }
        )
        val cache = LyricsTranslationCache()
        val provider = LyricsTranslationProvider(
            sourcesProvider = myMemorySources(http),
            cache = cache
        )

        val first = provider.translate("song-2", sourceLyrics(), "es-419")
        val second = provider.translate("song-2", sourceLyrics(), "es")

        assertEquals(LyricsTranslationResult.AlreadyInLanguage("es"), first)
        assertEquals(LyricsTranslationResult.AlreadyInLanguage("es"), second)
        assertEquals(1, http.requests.size)
        assertEquals(CachedTranslation.AlreadyInLanguage("es"), cache.get("song-2", "es"))
    }

    @Test
    fun `LibreTranslate already in target language does no translate request and is cached`() {
        val http = FakeTranslationHttp(postHandler = { url, _ ->
            if (url.endsWith("/detect")) {
                """[{"confidence":99.0,"language":"es"}]"""
            } else {
                error("translate must not be called when lyrics are already in the target language")
            }
        })
        val provider = LyricsTranslationProvider(
            sourcesProvider = {
                listOf(LibreTranslateSource(LibreTranslateClient(http)) { "https://mirror.example" })
            }
        )

        val first = provider.translate("song-2", sourceLyrics(), "es-419")

        assertEquals(LyricsTranslationResult.AlreadyInLanguage("es"), first)
        assertEquals(1, http.requests.size)
        assertTrue(http.requests.single().url.endsWith("/detect"))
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
        val http = FakeTranslationHttp(getHandler = {
            calls++
            if (calls == 1) {
                throw IOException("offline")
            }
            TranslationFixtures.MYMEMORY_MULTILINE_HIT
        })
        val provider = LyricsTranslationProvider(sourcesProvider = myMemorySources(http))

        val first = provider.translate("song-3", sourceLyrics(), "es")
        val second = provider.translate("song-3", sourceLyrics(), "es")

        assertTrue(first is LyricsTranslationResult.Failure)
        assertEquals(
            TranslationFailureReason.NETWORK,
            (first as LyricsTranslationResult.Failure).reason
        )
        assertTrue(second is LyricsTranslationResult.Translated)
        assertEquals(2, http.requests.size)
    }

    @Test
    fun `empty lyrics never reach a source`() {
        val http = FakeTranslationHttp(getHandler = { error("no request for empty lyrics") })
        val provider = LyricsTranslationProvider(sourcesProvider = myMemorySources(http))

        val result = provider.translate(
            "song-empty",
            ParsedLyrics(lines = emptyList(), isSynced = false, isWordByWord = false),
            "es"
        )

        assertEquals(
            LyricsTranslationResult.Failure(TranslationFailureReason.EMPTY_LYRICS),
            result
        )
    }
}
