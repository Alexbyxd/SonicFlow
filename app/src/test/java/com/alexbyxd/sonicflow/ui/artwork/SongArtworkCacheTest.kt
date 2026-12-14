package com.alexbyxd.sonicflow.ui.artwork

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * S19 — every catalogue row asks for its cover. The cache is what stops that
 * from re-reading the embedded picture with MediaMetadataRetriever and probing
 * MediaStore's album art again every time a row re-enters the viewport.
 */
class SongArtworkCacheTest {

    private fun key(
        id: Long,
        onlineUrl: String? = null,
        onlineEnabled: Boolean = onlineUrl != null
    ) = SongArtworkKey(
        songId = id,
        path = "/music/song-$id.mp3",
        albumId = id,
        onlineUrl = onlineUrl,
        onlineArtworkEnabled = onlineEnabled
    )

    @Test
    fun `an unknown song is a miss so the row resolves it`() {
        val cache = SongArtworkCache<SongArtworkKey>(maxEntries = 4)

        assertEquals(ArtworkCacheResult.Miss, cache.get(key(1)))
    }

    @Test
    fun `a resolved cover is served from memory and never resolved twice`() {
        val cache = SongArtworkCache<SongArtworkKey>(maxEntries = 4)
        val model = ByteArray(4) { it.toByte() }
        var resolutions = 0

        repeat(3) {
            val value = cache.getOrResolve(key(1)) { resolutions++; model }
            assertSame(model, value)
        }

        assertEquals(1, resolutions)
    }

    @Test
    fun `a song with no cover is remembered so its file is not read again`() {
        val cache = SongArtworkCache<SongArtworkKey>(maxEntries = 4)
        var resolutions = 0

        repeat(3) {
            val value = cache.getOrResolve(key(7)) { resolutions++; null }
            assertEquals(null, value)
        }

        assertEquals(1, resolutions)
        assertEquals(ArtworkCacheResult.NoArtwork, cache.get(key(7)))
    }

    @Test
    fun `the cache is bounded and drops the least recently used song`() {
        val cache = SongArtworkCache<SongArtworkKey>(maxEntries = 2)
        cache.put(key(1), "one")
        cache.put(key(2), "two")
        // Reading song 1 makes song 2 the oldest entry.
        assertTrue(cache.get(key(1)) is ArtworkCacheResult.Hit)

        cache.put(key(3), "three")

        assertEquals(2, cache.size())
        assertEquals(ArtworkCacheResult.Miss, cache.get(key(2)))
        assertTrue(cache.get(key(1)) is ArtworkCacheResult.Hit)
        assertTrue(cache.get(key(3)) is ArtworkCacheResult.Hit)
    }

    @Test
    fun `reading a hit keeps its model`() {
        val cache = SongArtworkCache<SongArtworkKey>(maxEntries = 4)
        cache.put(key(1), "embedded")

        assertEquals("embedded", (cache.get(key(1)) as ArtworkCacheResult.Hit).model)
    }

    @Test
    fun `an online cover that lands later resolves the song again`() {
        val cache = SongArtworkCache<SongArtworkKey>(maxEntries = 4)
        cache.put(key(1), null)
        assertEquals(ArtworkCacheResult.NoArtwork, cache.get(key(1)))

        val withUrl = key(1, onlineUrl = "https://art.example/1.jpg")
        assertEquals(ArtworkCacheResult.Miss, cache.get(withUrl))

        cache.put(withUrl, "online")
        assertTrue(cache.get(withUrl) is ArtworkCacheResult.Hit)
    }

    @Test
    fun `turning online artwork off stops reusing a cover resolved online`() {
        val cache = SongArtworkCache<SongArtworkKey>(maxEntries = 4)
        val enabled = key(1, onlineUrl = "https://art.example/1.jpg", onlineEnabled = true)
        val disabled = key(1, onlineUrl = "https://art.example/1.jpg", onlineEnabled = false)
        cache.put(enabled, "online")

        assertEquals(ArtworkCacheResult.Miss, cache.get(disabled))
    }

    @Test
    fun `a song rescanned from another file is resolved again`() {
        val cache = SongArtworkCache<SongArtworkKey>(maxEntries = 4)
        cache.put(key(1), "old file")

        val rescanned = key(1).copy(path = "/music/other/song-1.mp3")

        assertEquals(ArtworkCacheResult.Miss, cache.get(rescanned))
    }

    @Test
    fun `clearing drops every cached song`() {
        val cache = SongArtworkCache<SongArtworkKey>(maxEntries = 4)
        cache.put(key(1), "one")
        cache.put(key(2), null)

        cache.clear()

        assertEquals(0, cache.size())
        assertEquals(ArtworkCacheResult.Miss, cache.get(key(1)))
        assertEquals(ArtworkCacheResult.Miss, cache.get(key(2)))
    }

    @Test
    fun `the same cover at two thumbnail sizes is two cache entries`() {
        val cache = SongArtworkCache<SongArtworkBitmapKey>(maxEntries = 4)
        val row = SongArtworkBitmapKey(key(1), sizePx = 192)
        val header = SongArtworkBitmapKey(key(1), sizePx = 288)

        cache.put(row, "192px thumbnail")

        assertEquals(ArtworkCacheResult.Miss, cache.get(header))
        cache.put(header, "288px thumbnail")
        assertTrue(cache.get(row) is ArtworkCacheResult.Hit)
        assertTrue(cache.get(header) is ArtworkCacheResult.Hit)
        assertEquals(2, cache.size())
    }
}
