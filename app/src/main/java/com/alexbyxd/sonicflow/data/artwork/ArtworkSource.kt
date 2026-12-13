package com.alexbyxd.sonicflow.data.artwork

/**
 * A keyless online catalogue that can map a title + artist to album artwork.
 *
 * [lookup] is blocking, so call it off the main thread. It returns `null` —
 * never throws — when the catalogue knows nothing, answers with garbage, or
 * cannot be reached.
 */
interface ArtworkSource {
    val name: String

    fun lookup(title: String, artist: String): String?
}
