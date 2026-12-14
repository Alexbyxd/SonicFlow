package com.alexbyxd.sonicflow.ui.artwork

/**
 * Everything a resolved artwork model depends on (S19): the song, the file and
 * album the art is read from, and the online fallback the setting allows, so a
 * rescanned song or a cover that arrives later resolves again instead of
 * serving a stale model.
 */
data class SongArtworkKey(
    val songId: Long,
    val path: String?,
    val albumId: Long,
    val onlineUrl: String?,
    val onlineArtworkEnabled: Boolean
)

/** Outcome of a cache lookup: a model, a remembered "no artwork", or nothing yet. */
sealed interface ArtworkCacheResult {
    /** Nothing cached for this key: the caller has to resolve it. */
    object Miss : ArtworkCacheResult

    /** Resolved before and the song has no artwork in any source. */
    object NoArtwork : ArtworkCacheResult

    /** A model resolved before, ready to hand to Coil without touching disk. */
    data class Hit(val model: Any) : ArtworkCacheResult
}

/**
 * Bounded in-memory LRU of resolved artwork models, keyed by [SongArtworkKey],
 * for the song lists (S19).
 *
 * Pure Kotlin and free of Android types so the hit/miss/eviction rules run in
 * plain JVM unit tests. "No artwork" is remembered as well: a song without a
 * cover is the most expensive one to look up again (it walks the whole chain
 * and reads the file), and it must not pay that cost every time its row scrolls
 * back into the viewport.
 */
class SongArtworkCache(private val maxEntries: Int = 256) {

    init {
        require(maxEntries > 0) { "maxEntries must be positive" }
    }

    // accessOrder = true turns the LinkedHashMap into the LRU: every read moves
    // the song to the most-recent end and removeEldestEntry drops the oldest.
    private val entries = object : LinkedHashMap<SongArtworkKey, Any>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<SongArtworkKey, Any>?): Boolean =
            size > maxEntries
    }

    @Synchronized
    fun get(key: SongArtworkKey): ArtworkCacheResult {
        if (!entries.containsKey(key)) return ArtworkCacheResult.Miss
        val value = entries[key]
        return if (value === NoArtwork) {
            ArtworkCacheResult.NoArtwork
        } else {
            ArtworkCacheResult.Hit(value!!)
        }
    }

    /** Stores [model], or a remembered miss when it is `null`. */
    @Synchronized
    fun put(key: SongArtworkKey, model: Any?) {
        entries[key] = model ?: NoArtwork
    }

    /**
     * Returns the cached model for [key], running [resolve] only on a real
     * miss. A hit — including a remembered miss — never calls [resolve] again.
     */
    fun getOrResolve(key: SongArtworkKey, resolve: () -> Any?): Any? = when (val cached = get(key)) {
        is ArtworkCacheResult.Hit -> cached.model
        ArtworkCacheResult.NoArtwork -> null
        ArtworkCacheResult.Miss -> resolve().also { put(key, it) }
    }

    @Synchronized
    fun size(): Int = entries.size

    @Synchronized
    fun clear() = entries.clear()

    private object NoArtwork
}
