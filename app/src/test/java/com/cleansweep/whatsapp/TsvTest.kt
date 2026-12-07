package com.cleansweep.whatsapp

import org.junit.Assert.assertEquals
import org.junit.Test

class TsvTest {

    @Test
    fun `escape and unescape round-trip every separator`() {
        val value = "a\tb\nc\rd\\e|f"

        assertEquals(value, Tsv.unescape(Tsv.escape(value)))
    }

    @Test
    fun `plain text is unchanged`() {
        val value = "/media/WhatsApp Video/VID-20261207-WA0001.mp4"

        assertEquals(value, Tsv.escape(value))
        assertEquals(value, Tsv.unescape(value))
    }

    @Test
    fun `a trailing backslash is preserved`() {
        assertEquals("a\\", Tsv.unescape(Tsv.escape("a\\")))
    }
}
