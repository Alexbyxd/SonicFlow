package com.alexbyxd.sonicflow.data.artwork

/**
 * A remembered lookup outcome. [url] is `null` for a song the catalogues could
 * not resolve, which is how a miss is kept from being retried.
 */
data class CachedArtwork(val url: String?)

/**
 * Bounded, thread-safe LRU of lookup outcomes for the current session.
 *
 * Negative results are stored too, so the provider never re-queries a song it
 * already failed to resolve. Entries live in memory only: a new session starts
 * with a clean cache.
 */
class ArtworkCache(private val maxEntries: Int = DEFAULT_MAX_ENTRIES) {

    private val entries = object : LinkedHashMap<String, CachedArtwork>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedArtwork>?): Boolean =
            size > maxEntries
    }

    @Synchronized
    fun get(key: String): CachedArtwork? = entries[key]

    @Synchronized
    fun put(key: String, url: String?) {
        entries[key] = CachedArtwork(url)
    }

    @Synchronized
    fun size(): Int = entries.size

    @Synchronized
    fun clear() {
        entries.clear()
    }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 512
    }
}
