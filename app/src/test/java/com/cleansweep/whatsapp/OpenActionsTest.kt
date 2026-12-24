package com.cleansweep.whatsapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenActionsTest {

    @Test
    fun `documents are recognised and get a short badge`() {
        assertTrue(OpenActions.isDocument("photo.pdf"))
        assertTrue(OpenActions.isDocument("report.DOCX"))
        assertTrue(OpenActions.isDocument("sheet.xlsx"))
        assertTrue(OpenActions.isDocument("deck.pptx"))
        assertFalse(OpenActions.isDocument("VID-1.mp4"))
        assertFalse(OpenActions.isDocument("notes"))

        assertEquals("PDF", OpenActions.glyph("photo.pdf"))
        assertEquals("DOCX", OpenActions.glyph("report.docx"))
        assertEquals("FILE", OpenActions.glyph("nomedia"))
    }

    @Test
    fun `mime map covers office and media, with a safe fallback`() {
        assertEquals("application/pdf", OpenActions.mimeType("a.pdf"))
        assertEquals("text/plain", OpenActions.mimeType("a.txt"))
        assertEquals("video/mp4", OpenActions.mimeType("a.mp4"))
        assertEquals("application/octet-stream", OpenActions.mimeType("a.unknownext"))
    }

    @Test
    fun `apks get no open action, everything else does`() {
        assertFalse(OpenActions.canOpenExternally("installer.apk"))
        assertFalse(OpenActions.canOpenExternally("bundle.APKS"))
        assertTrue(OpenActions.canOpenExternally("letter.pdf"))
        assertTrue(OpenActions.canOpenExternally("clip.mp4"))
    }

    @Test
    fun `discord link uses the verified invite`() {
        assertEquals("https://discord.gg/5XrtjVW6fq", OpenActions.DISCORD_URL)
    }
}
