package com.alexbyxd.sonicflow.data.artwork

import java.util.concurrent.ConcurrentHashMap

/** Outcome of a previous lookup, for callers that must not block. */
sealed interface ArtworkLookup {
    /** The song was resolved to a usable image URL. */
    data class Found(val url: String) : ArtworkLookup

    /** The song was resolved and no catalogue knows it; do not ask again this session. */
    data object NotFound : ArtworkLookup

    /** The song has not been resolved yet. */
    data object Unknown : ArtworkLookup
}

/**
 * Resolves online album artwork for a local song from its tags.
 *
 * Sources are tried in order — Deezer, then iTunes — and every outcome is
 * cached for the session, misses included, so each song is looked up at most
 * once. Lookups are blocking: call [resolve] off the main thread. Nothing in
 * this class throws.
 */
class ArtworkProvider(
    private val sources: List<ArtworkSource>,
    private val cache: ArtworkCache = ArtworkCache()
) {

    private val keyLocks = ConcurrentHashMap<String, Any>()

    /**
     * Blocking lookup. Returns the first artwork URL a source can provide, or
     * `null` when nothing matched, the response was unusable, or the network
     * failed. The outcome — including the `null` — is cached for the session.
     */
    fun resolve(title: String?, artist: String?): String? {
        val cleanTitle = title?.trim().orEmpty()
        if (cleanTitle.isEmpty()) return null
        val cleanArtist = artist?.trim().orEmpty()
        val key = cacheKey(cleanTitle, cleanArtist)

        cache.get(key)?.let { return it.url }

        // One lookup per song: the second thread to arrive waits and reads the result.
        synchronized(keyLocks.getOrPut(key) { Any() }) {
            cache.get(key)?.let { return it.url }
            val url = lookupSources(cleanTitle, cleanArtist)
            cache.put(key, url)
            return url
        }
    }

    /**
     * Cache-only read for UI that cannot block. Never touches the network.
     */
    fun peek(title: String?, artist: String?): ArtworkLookup {
        val cleanTitle = title?.trim().orEmpty()
        if (cleanTitle.isEmpty()) return ArtworkLookup.Unknown
        val cached = cache.get(cacheKey(cleanTitle, artist?.trim().orEmpty())) ?: return ArtworkLookup.Unknown
        val url = cached.url
        return if (url.isNullOrBlank()) ArtworkLookup.NotFound else ArtworkLookup.Found(url)
    }

    private fun lookupSources(title: String, artist: String): String? {
        for (source in sources) {
            val url = try {
                source.lookup(title, artist)
            } catch (_: Exception) {
                null
            }
            if (!url.isNullOrBlank()) return url
        }
        return null
    }

    private fun cacheKey(title: String, artist: String): String =
        title.lowercase() + '\u0000' + artist.lowercase()
}
