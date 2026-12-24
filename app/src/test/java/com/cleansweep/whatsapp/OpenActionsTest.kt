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
    fun `quarantine groups split images video documents audio and other`() {
        assertEquals(FileGroup.IMAGES, OpenActions.group("IMG-1.jpg"))
        assertEquals(FileGroup.IMAGES, OpenActions.group("animation.gif"))
        assertEquals(FileGroup.VIDEOS, OpenActions.group("VID-1.mp4"))
        assertEquals(FileGroup.VIDEOS, OpenActions.group("clip.MKV"))
        assertEquals(FileGroup.DOCUMENTS, OpenActions.group("letter.pdf"))
        assertEquals(FileGroup.DOCUMENTS, OpenActions.group("sheet.xlsx"))
        assertEquals(FileGroup.AUDIO, OpenActions.group("voice.opus"))
        assertEquals(FileGroup.AUDIO, OpenActions.group("song.mp3"))
        assertEquals(FileGroup.OTHER, OpenActions.group("archive.zip"))
        assertEquals(FileGroup.OTHER, OpenActions.group("noextension"))
    }

    @Test
    fun `discord link uses the verified invite`() {
        assertEquals("https://discord.gg/5XrtjVW6fq", OpenActions.DISCORD_URL)
    }
}
