package com.alexbyxd.sonicflow.data.lyrics.translate

import org.junit.Assert.assertEquals
import org.junit.Test

class TranslationLanguagesTest {

    @Test
    fun `base normalizes regional tags to a bare language code`() {
        assertEquals("es", TranslationLanguages.base("es-419"))
        assertEquals("es", TranslationLanguages.base("ES"))
        assertEquals("en", TranslationLanguages.base("en_US"))
        assertEquals("", TranslationLanguages.base(null))
    }

    @Test
    fun `target language follows the app language mode and falls back to the system locale`() {
        assertEquals("es", TranslationLanguages.targetFor("es-419", "en-US"))
        assertEquals("en", TranslationLanguages.targetFor("en", "es-MX"))
        assertEquals("pt", TranslationLanguages.targetFor("system", "pt-BR"))
        assertEquals("en", TranslationLanguages.targetFor("system", null))
    }
}
