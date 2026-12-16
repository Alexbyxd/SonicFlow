package com.alexbyxd.sonicflow.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ArtworkInitialsTest {

    @Test
    fun `an emoji initial keeps the whole code point instead of half a surrogate pair`() {
        assertEquals("\uD83C\uDFB5", artworkInitial("\uD83C\uDFB5 Band"))
        assertEquals("\uD83C\uDFA4", artworkInitial("  \uD83C\uDFA4 Solista "))
    }

    @Test
    fun `a plain name is trimmed and uppercased`() {
        assertEquals("Z", artworkInitial("  zed "))
        assertEquals("A", artworkInitial("alpha"))
    }

    @Test
    fun `a blank name falls back to the question mark`() {
        assertEquals("?", artworkInitial(""))
        assertEquals("?", artworkInitial("   "))
    }
}
