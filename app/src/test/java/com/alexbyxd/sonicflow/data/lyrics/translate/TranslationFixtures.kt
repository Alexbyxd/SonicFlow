package com.alexbyxd.sonicflow.data.lyrics.translate

/**
 * Representative LibreTranslate response bodies kept as plain strings so the
 * mapping tests never touch the network.
 */
object TranslationFixtures {

    const val TRANSLATE_HIT = """{"translatedText":"Estática de medianoche en la radio"}"""

    const val TRANSLATE_ERROR_BODY =
        """{"error":"Invalid request: unsupported language pair"}"""

    const val TRANSLATE_MALFORMED_BODY = "<html><body>502 Bad Gateway</body></html>"

    const val TRANSLATE_EMPTY_BODY = ""

    const val DETECT_HIT = """[{"confidence":98.0,"language":"en"}]"""

    const val DETECT_ERROR_BODY = """{"error":"Could not detect language"}"""

    const val DETECT_MALFORMED_BODY = """{"language":"en"}"""
}
