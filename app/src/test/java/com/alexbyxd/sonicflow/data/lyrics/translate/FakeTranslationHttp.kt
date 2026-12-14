package com.alexbyxd.sonicflow.data.lyrics.translate

/**
 * Test double for [TranslationHttp]: records every request and answers from a
 * canned handler, so request/response mapping is exercised without a network.
 */
class FakeTranslationHttp(
    private val handler: (String, String) -> String? = { _, _ -> null }
) : TranslationHttp {

    data class Request(val url: String, val body: String)

    val requests: MutableList<Request> = mutableListOf()

    override fun post(url: String, body: String): String? {
        requests += Request(url, body)
        return handler(url, body)
    }
}
