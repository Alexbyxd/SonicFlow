package com.alexbyxd.sonicflow.data.artwork

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Response-to-URL mapping for the Deezer primary source. Every case goes
 * through [ArtworkSource.lookup], so the tests exercise the same code path the
 * app uses, only with a canned HTTP layer.
 */
class DeezerArtworkSourceTest {

    private fun source(body: String?) = DeezerArtworkSource(FakeArtworkHttp(body = body))

    @Test
    fun `resolves the album cover of the first matching track`() {
        val url = source(ArtworkFixtures.DEEZER_MATCH).lookup("Harder, Better, Faster, Stronger", "Daft Punk")

        assertEquals(
            "https://e-cdns-images.dzcdn.net/images/cover/2eda1198e9b8bdfd1bbd29e3c77a1b0c/500x500-000000-80-0-0.jpg",
            url
        )
    }

    @Test
    fun `returns null when the search has no results`() {
        assertNull(source(ArtworkFixtures.DEEZER_NO_MATCH).lookup("Unknown Song", "Unknown Artist"))
    }

    @Test
    fun `returns null when the album carries no cover fields`() {
        assertNull(source(ArtworkFixtures.DEEZER_MATCH_WITHOUT_COVERS).lookup("Nowhere", "Nobody"))
    }

    @Test
    fun `returns null when the body is a deezer error object`() {
        assertNull(source(ArtworkFixtures.DEEZER_ERROR_BODY).lookup("Title", "Artist"))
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
        val http = FakeArtworkHttp(failWith = IOException("no route to host"))
        assertNull(DeezerArtworkSource(http).lookup("Title", "Artist"))
    }

    @Test
    fun `queries the deezer search endpoint with the title and artist`() {
        val http = FakeArtworkHttp(body = ArtworkFixtures.DEEZER_NO_MATCH)
        DeezerArtworkSource(http).lookup("Harder, Better", "Daft Punk")

        assertEquals(listOf("https://api.deezer.com/search?q=Harder%2C%20Better%20Daft%20Punk"), http.requestedUrls)
    }

    @Test
    fun `search url skips a blank artist`() {
        assertTrue(DeezerArtworkSource.searchUrl("Discovery", "").endsWith("q=Discovery"))
    }
}
