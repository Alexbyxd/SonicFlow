package com.alexbyxd.sonicflow.data.lyrics.translate

/**
 * Test double for [TranslationHttp]: records every request and answers from
 * canned handlers, so request/response mapping is exercised without a network.
 */
class FakeTranslationHttp(
    private val getHandler: (String) -> String? = { _ -> null },
    private val postHandler: (String, String) -> String? = { _, _ -> null }
) : TranslationHttp {

    data class Request(val method: String, val url: String, val body: String = "")

    val requests: MutableList<Request> = mutableListOf()

    override fun post(url: String, body: String): String? {
        requests += Request("POST", url, body)
        return postHandler(url, body)
    }

    override fun get(url: String): String? {
        requests += Request("GET", url)
        return getHandler(url)
    }
}
