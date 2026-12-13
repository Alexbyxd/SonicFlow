package com.alexbyxd.sonicflow.data.artwork

/**
 * Primary artwork source: the keyless Deezer public search API.
 *
 * `GET https://api.deezer.com/search?q=<title artist>` answers with a `data`
 * array of tracks; the first one carries the album object with the cover
 * images.
 */
class DeezerArtworkSource(
    private val http: ArtworkHttp
) : ArtworkSource {

    override val name: String = "deezer"

    override fun lookup(title: String, artist: String): String? {
        val body = try {
            http.get(searchUrl(title, artist))
        } catch (_: Exception) {
            null
        }
        return parseArtworkUrl(body)
    }

    companion object {
        const val ENDPOINT = "https://api.deezer.com/search?q="

        /** Preferred first: big (500x500) is plenty for a phone screen. */
        private val COVER_FIELDS = listOf("cover_big", "cover_xl", "cover_medium", "cover", "cover_small")

        fun searchUrl(title: String, artist: String): String =
            ENDPOINT + ArtworkQuery.encode(title, artist)

        /** Maps a Deezer search body to a cover URL, or `null` for no usable match. */
        fun parseArtworkUrl(body: String?): String? {
            val root = parseJsonObject(body) ?: return null
            val tracks = root.arrayOrNull("data") ?: return null
            val track = tracks.firstObjectOrNull() ?: return null
            val album = track.get("album")?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
            return COVER_FIELDS.firstNotNullOfOrNull { field -> album.stringOrNull(field) }
        }
    }
}
