package com.alexbyxd.sonicflow.data.artwork

/**
 * Fallback artwork source: the keyless iTunes Search API.
 *
 * `GET https://itunes.apple.com/search?term=<title artist>&entity=album`
 * answers with a `results` array of album collections carrying
 * `artworkUrl100`.
 */
class ItunesArtworkSource(
    private val http: ArtworkHttp
) : ArtworkSource {

    override val name: String = "itunes"

    override fun lookup(title: String, artist: String): String? {
        val body = try {
            http.get(searchUrl(title, artist))
        } catch (_: Exception) {
            null
        }
        return parseArtworkUrl(body)
    }

    companion object {
        const val ENDPOINT = "https://itunes.apple.com/search?term="

        /** iTunes serves 100x100 thumbnails; the same path serves 600x600. */
        private const val THUMBNAIL_SIZE = "100x100bb"
        private const val REQUESTED_SIZE = "600x600bb"

        fun searchUrl(title: String, artist: String): String =
            ENDPOINT + ArtworkQuery.encode(title, artist) + "&entity=album"

        /** Maps an iTunes search body to an artwork URL, or `null` for no usable match. */
        fun parseArtworkUrl(body: String?): String? {
            val root = parseJsonObject(body) ?: return null
            val results = root.arrayOrNull("results") ?: return null
            val album = results.firstObjectOrNull() ?: return null
            val artwork = album.stringOrNull("artworkUrl100")
                ?: album.stringOrNull("artworkUrl600")
                ?: album.stringOrNull("artworkUrl60")
                ?: return null
            return artwork.replace(THUMBNAIL_SIZE, REQUESTED_SIZE)
        }
    }
}
