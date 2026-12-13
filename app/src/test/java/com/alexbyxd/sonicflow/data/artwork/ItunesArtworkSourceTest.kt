package com.alexbyxd.sonicflow.data.artwork

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Response-to-URL mapping for the iTunes fallback source.
 */
class ItunesArtworkSourceTest {

    private fun source(body: String?) = ItunesArtworkSource(FakeArtworkHttp(body = body))

    @Test
    fun `resolves the album artwork of the first matching result and upscales it`() {
        val url = source(ArtworkFixtures.ITUNES_MATCH).lookup("Discovery", "Daft Punk")

        assertEquals(
            "https://is1-ssl.mzstatic.com/image/thumb/Music124/v4/0f/1b/7c/0f1b7c8d-4c8e-9c0f-5b8e-2f9e8e5d1a1e/600x600bb.jpg",
            url
        )
    }

    @Test
    fun `returns null when the search has no results`() {
        assertNull(source(ArtworkFixtures.ITUNES_NO_MATCH).lookup("Unknown Song", "Unknown Artist"))
    }

    @Test
    fun `returns null when the body is an itunes error object`() {
        assertNull(source(ArtworkFixtures.ITUNES_ERROR_BODY).lookup("Title", "Artist"))
    }

    @Test
    fun `returns null when the body is not json`() {
        assertNull(source(ArtworkFixtures.HTML_ERROR_PAGE).lookup("Title", "Artist"))
    }

    @Test
    fun `returns null when the body is empty`() {
        assertNull(source(ArtworkFixtures.EMPTY_BODY).lookup("Title", "Artist"))
    }

    @Test
    fun `returns null when the request fails`() {
        val http = FakeArtworkHttp(failWith = IOException("timeout"))
        assertNull(ItunesArtworkSource(http).lookup("Title", "Artist"))
    }

    @Test
    fun `queries the itunes album search endpoint with the title and artist`() {
        val http = FakeArtworkHttp(body = ArtworkFixtures.ITUNES_NO_MATCH)
        ItunesArtworkSource(http).lookup("Harder, Better", "Daft Punk")

        assertEquals(
            listOf("https://itunes.apple.com/search?term=Harder%2C%20Better%20Daft%20Punk&entity=album"),
            http.requestedUrls
        )
    }

    @Test
    fun `search url keeps the album entity`() {
        assertTrue(ItunesArtworkSource.searchUrl("Discovery", "Daft Punk").endsWith("&entity=album"))
    }
}
