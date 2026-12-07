package com.cleansweep.whatsapp.diagnostics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RedactorTest {

    @Test
    fun `paths and content uris are removed`() {
        val input = "FileNotFoundException: /storage/emulated/0/Android/media/com.whatsapp/" +
            "WhatsApp/Media/WhatsApp Video/VID-1.mp4: open failed\n" +
            "content://com.whatsapp.provider.media/item/42"

        val out = Redactor.redact(input)

        assertFalse(out.contains("/storage"))
        assertFalse(out.contains("com.whatsapp"))
        assertFalse(out.contains("VID-1.mp4"))
        assertTrue(out.contains("<path>"))
        assertTrue(out.contains("<uri>"))
    }

    @Test
    fun `a bare filename is removed even without a slash`() {
        val out = Redactor.redact("cannot place VID-2.mp4 into quarantine")

        assertFalse(out.contains("VID-2.mp4"))
        assertTrue(out.contains("<file>"))
    }

    @Test
    fun `source file names and ordinary words survive`() {
        val input = "at com.cleansweep.whatsapp.Quarantine.moveIn(Quarantine.kt:72)"

        assertTrue(Redactor.redact(input).contains("Quarantine.kt:72"))
    }

    @Test
    fun `carriage returns are stripped but newlines remain`() {
        val out = Redactor.redact("a\r\nb\nc")

        assertTrue(out.contains("a\nb\nc"))
    }
}
