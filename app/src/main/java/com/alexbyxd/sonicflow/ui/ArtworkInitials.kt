package com.alexbyxd.sonicflow.ui

/**
 * First character of [name] taken as a whole Unicode code point, so an artist whose name
 * starts with an emoji or another supplementary character does not lose half of the
 * surrogate pair and render a replacement glyph. Blank names answer "?".
 */
internal fun artworkInitial(name: String): String {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "?"
    return String(Character.toChars(trimmed.codePointAt(0))).uppercase()
}
