package com.alexbyxd.sonicflow.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LyricsFetchMessageTest {

    @Test
    fun `every typed reason carries a distinct canonical legacy text`() {
        val messages = LyricsFetchMessage.values().toList()
        val texts = messages.map { it.legacyText }

        assertEquals(4, messages.size)
        assertEquals(messages.joinToString(), texts.size, texts.distinct().size)
    }

    @Test
    fun `legacy text round trips back to its typed reason`() {
        LyricsFetchMessage.values().forEach { message ->
            assertEquals(message, LyricsFetchMessage.fromLegacyText(message.legacyText))
        }
    }

    @Test
    fun `unknown legacy text has no typed reason`() {
        assertNull(LyricsFetchMessage.fromLegacyText("Some brand new message"))
        assertNull(LyricsFetchMessage.fromLegacyText(null))
    }
}
