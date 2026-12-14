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

    const val MYMEMORY_HIT =
        """{"responseData":{"translatedText":"Interferencias en la radio a medianoche","match":0.85,"detectedLanguage":"en"},"quotaFinished":false,"mtLangSupported":null,"responseDetails":"","responseStatus":200,"matches":[]}"""

    const val MYMEMORY_MULTILINE_HIT =
        """{"responseData":{"translatedText":"Estática de medianoche\nEn la radio","match":0.85,"detectedLanguage":"en"},"quotaFinished":false,"responseDetails":"","responseStatus":200}"""

    const val MYMEMORY_QUOTA_FINISHED =
        """{"responseData":{"translatedText":"MYMEMORY WARNING: YOU USED ALL AVAILABLE FREE TRANSLATIONS FOR TODAY","match":0.85},"quotaFinished":true,"responseDetails":"","responseStatus":429}"""

    const val MYMEMORY_SERVER_ERROR =
        """{"responseData":{"translatedText":"INVALID LANGUAGE PAIR SPECIFIED. EXAMPLE: 'langpair=en|it'"},"quotaFinished":false,"responseDetails":"INVALID LANGUAGE PAIR SPECIFIED.","responseStatus":"400"}"""

    const val MYMEMORY_ALREADY_IN_LANGUAGE =
        """{"responseData":{"translatedText":"PLEASE SELECT TWO DISTINCT LANGUAGES"},"quotaFinished":null,"responseDetails":"PLEASE SELECT TWO DISTINCT LANGUAGES","responseStatus":"403","matches":""}"""

    const val MYMEMORY_MALFORMED_BODY = "<html><body>502 Bad Gateway</body></html>"

    const val MYMEMORY_MISSING_TEXT =
        """{"responseData":{},"quotaFinished":false,"responseStatus":200}"""

    const val MYMEMORY_MISSING_DATA =
        """{"quotaFinished":false,"responseStatus":200}"""
}
