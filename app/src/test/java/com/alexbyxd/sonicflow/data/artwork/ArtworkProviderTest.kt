package com.alexbyxd.sonicflow.data.artwork

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Resolution policy: primary source first, fallback second, and a song is only
 * ever looked up once per session — including the misses.
 */
class ArtworkProviderTest {

    private class FakeSource(
        override val name: String,
        private val url: String? = null,
        private val failWith: Exception? = null,
        private val urlFor: ((String, String) -> String?)? = null
    ) : ArtworkSource {

        var calls: Int = 0
            private set
        var lastTitle: String? = null
            private set
        var lastArtist: String? = null
            private set

        override fun lookup(title: String, artist: String): String? {
            calls++
            lastTitle = title
            lastArtist = artist
            failWith?.let { throw it }
            return urlFor?.invoke(title, artist) ?: url
        }
    }

    @Test
    fun `primary source wins and the fallback is never asked`() {
        val primary = FakeSource("deezer", url = "https://cdn/primary.jpg")
        val fallback = FakeSource("itunes", url = "https://cdn/fallback.jpg")
        val provider = ArtworkProvider(listOf(primary, fallback))

        assertEquals("https://cdn/primary.jpg", provider.resolve("Discovery", "Daft Punk"))
        assertEquals(1, primary.calls)
        assertEquals(0, fallback.calls)
    }

    @Test
    fun `fallback source is used when the primary has no match`() {
        val primary = FakeSource("deezer", url = null)
        val fallback = FakeSource("itunes", url = "https://cdn/fallback.jpg")
        val provider = ArtworkProvider(listOf(primary, fallback))

        assertEquals("https://cdn/fallback.jpg", provider.resolve("Discovery", "Daft Punk"))
        assertEquals(1, primary.calls)
        assertEquals(1, fallback.calls)
    }

    @Test
    fun `a source that throws never escapes and the next source still runs`() {
        val broken = FakeSource("deezer", failWith = IllegalStateException("boom"))
        val fallback = FakeSource("itunes", url = "https://cdn/fallback.jpg")
        val provider = ArtworkProvider(listOf(broken, fallback))

        assertEquals("https://cdn/fallback.jpg", provider.resolve("Discovery", "Daft Punk"))
    }

    @Test
    fun `returns null when no source matches`() {
        val provider = ArtworkProvider(listOf(FakeSource("deezer"), FakeSource("itunes")))

        assertNull(provider.resolve("Unknown Song", "Unknown Artist"))
    }

    @Test
    fun `a resolved song is looked up only once`() {
        val source = FakeSource("deezer", url = "https://cdn/cover.jpg")
        val provider = ArtworkProvider(listOf(source))

        assertEquals("https://cdn/cover.jpg", provider.resolve("Discovery", "Daft Punk"))
        assertEquals("https://cdn/cover.jpg", provider.resolve("Discovery", "Daft Punk"))
        assertEquals(1, source.calls)
    }

    @Test
    fun `a miss is cached and never retried`() {
        val primary = FakeSource("deezer")
        val fallback = FakeSource("itunes")
        val provider = ArtworkProvider(listOf(primary, fallback))

        repeat(3) { assertNull(provider.resolve("Unknown Song", "Unknown Artist")) }
        assertEquals(1, primary.calls)
        assertEquals(1, fallback.calls)
    }

    @Test
    fun `a source that throws is not retried either`() {
        val broken = FakeSource("deezer", failWith = IllegalStateException("boom"))
        val provider = ArtworkProvider(listOf(broken))

        assertNull(provider.resolve("Discovery", "Daft Punk"))
        assertNull(provider.resolve("Discovery", "Daft Punk"))
        assertEquals(1, broken.calls)
    }

    @Test
    fun `the cache key ignores case and surrounding blanks`() {
        val source = FakeSource("deezer", url = "https://cdn/cover.jpg")
        val provider = ArtworkProvider(listOf(source))

        provider.resolve("Discovery", "Daft Punk")
        provider.resolve("  discovery ", "DAFT PUNK  ")
        assertEquals(1, source.calls)
    }

    @Test
    fun `a blank title is never looked up`() {
        val source = FakeSource("deezer", url = "https://cdn/cover.jpg")
        val provider = ArtworkProvider(listOf(source))

        assertNull(provider.resolve(null, "Daft Punk"))
        assertNull(provider.resolve("   ", "Daft Punk"))
        assertEquals(0, source.calls)
    }

    @Test
    fun `a blank artist still searches by title alone`() {
        val source = FakeSource("deezer", url = "https://cdn/cover.jpg")
        val provider = ArtworkProvider(listOf(source))

        assertEquals("https://cdn/cover.jpg", provider.resolve("Discovery", null))
        assertEquals("Discovery", source.lastTitle)
        assertEquals("", source.lastArtist)
    }

    @Test
    fun `peek reports the cached outcome without touching the network`() {
        val source = FakeSource(
            "deezer",
            urlFor = { title, _ -> if (title == "Discovery") "https://cdn/cover.jpg" else null }
        )
        val provider = ArtworkProvider(listOf(source))

        assertEquals(ArtworkLookup.Unknown, provider.peek("Discovery", "Daft Punk"))

        provider.resolve("Discovery", "Daft Punk")
        assertEquals(ArtworkLookup.Found("https://cdn/cover.jpg"), provider.peek("Discovery", "Daft Punk"))

        provider.resolve("Unknown Song", "Unknown Artist")
        assertEquals(2, source.calls)
        assertEquals(ArtworkLookup.NotFound, provider.peek("Unknown Song", "Unknown Artist"))
        assertEquals("peek must not hit the network again", 2, source.calls)
    }
}
