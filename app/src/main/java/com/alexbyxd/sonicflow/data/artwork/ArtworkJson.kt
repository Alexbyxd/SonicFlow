package com.alexbyxd.sonicflow.data.artwork

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.URLEncoder

/**
 * Builds the `q=` / `term=` value shared by both catalogues: "title artist",
 * skipping a blank artist and percent-encoding everything else.
 */
internal object ArtworkQuery {

    fun encode(title: String, artist: String): String {
        val query = listOf(title.trim(), artist.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        return URLEncoder.encode(query, "UTF-8").replace("+", "%20")
    }
}

/** Parses [body] into a JSON object, or `null` when it is not one. */
internal fun parseJsonObject(body: String?): JsonObject? {
    if (body.isNullOrBlank()) return null
    return try {
        JsonParser.parseString(body).takeIf { it.isJsonObject }?.asJsonObject
    } catch (_: Exception) {
        null
    }
}

/** Reads a non-blank string member, tolerating a missing or JSON-null value. */
internal fun JsonObject.stringOrNull(name: String): String? {
    val element: JsonElement = get(name) ?: return null
    if (element.isJsonNull || !element.isJsonPrimitive) return null
    return element.asString.takeIf { it.isNotBlank() }
}

/** Reads an array member, or `null` when the member is missing or not an array. */
internal fun JsonObject.arrayOrNull(name: String): JsonArray? {
    val element: JsonElement = get(name) ?: return null
    return element.takeIf { it.isJsonArray }?.asJsonArray
}

/** Returns the first array element that is a JSON object. */
internal fun JsonArray.firstObjectOrNull(): JsonObject? =
    firstOrNull { it.isJsonObject }?.asJsonObject
