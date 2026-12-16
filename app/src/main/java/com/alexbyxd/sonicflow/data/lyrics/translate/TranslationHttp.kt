package com.alexbyxd.sonicflow.data.lyrics.translate

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Blocking HTTP used by the lyrics translation sources: [post] for the
 * LibreTranslate-compatible client and [get] for the keyless MyMemory API.
 *
 * Implementations answer with the raw JSON body for a successful (2xx) call,
 * or `null` for anything unusable: a non-2xx status, a timeout, or a broken
 * connection. They never throw, because translation is optional and must never
 * break the player.
 */
interface TranslationHttp {
    fun post(url: String, body: String): String?
    fun get(url: String): String?
}

/**
 * [TranslationHttp] backed by the OkHttp client the app already ships.
 */
class OkHttpTranslationHttp(
    private val client: OkHttpClient = defaultClient()
) : TranslationHttp {

    override fun post(url: String, body: String): String? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .post(body.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body.string()
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun get(url: String): String? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .get()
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
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
