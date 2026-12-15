package com.alexbyxd.sonicflow.data.artwork

/**
 * Test double for [ArtworkHttp]: returns a canned body, records every URL it
 * was asked for, and can simulate the network failing instead of answering.
 */
class FakeArtworkHttp(
    private val body: String? = null,
    private val failWith: Exception? = null
) : ArtworkHttp {

    val requestedUrls: MutableList<String> = mutableListOf()

    override fun get(url: String): String? {
        requestedUrls += url
        failWith?.let { throw it }
        return body
    }
}
