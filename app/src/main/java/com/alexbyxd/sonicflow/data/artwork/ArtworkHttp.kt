package com.alexbyxd.sonicflow.data.artwork

import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Blocking HTTP GET used by the artwork sources.
 *
 * Implementations answer with the raw response body for a successful (2xx)
 * call, or `null` for anything unusable: a non-2xx status, a timeout, or a
 * broken connection. They never throw, because artwork is decoration and must
 * never break the player.
 */
interface ArtworkHttp {
    fun get(url: String): String?
}

/**
 * [ArtworkHttp] backed by the OkHttp client the app already ships for lyrics.
 */
class OkHttpArtworkHttp(
    private val client: OkHttpClient = defaultClient()
) : ArtworkHttp {

    override fun get(url: String): String? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body.string()
            }
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
