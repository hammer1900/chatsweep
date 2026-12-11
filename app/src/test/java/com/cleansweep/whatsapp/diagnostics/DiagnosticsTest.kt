package com.cleansweep.whatsapp.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsTest {

    private fun facts(
        allFilesAccess: Boolean = true,
        mediaFolderFound: Boolean = true,
        folders: List<FolderFact> = listOf(
            FolderFact("Video", 412, 1_100_000_000L),
            FolderFact("Images", 990, 640_000_000L)
        )
    ) = DiagnosticsFacts(
        versionName = "0.9.5",
        versionCode = 8,
        androidRelease = "14",
        sdkInt = 34,
        manufacturer = "Pixel",
        model = "7",
        allFilesAccess = allFilesAccess,
        mediaFolderFound = mediaFolderFound,
        folders = folders,
        quarantineFiles = 3,
        quarantineBytes = 2_000_000L
    )

    @Test
    fun `normal report lists folders and carries no paths`() {
        val text = Diagnostics.format(facts())

        assertTrue(text.contains("ChatSweep 0.9.5 (8) · Android 14 (34)"))
        assertTrue(text.contains("Video"))
        assertTrue(text.contains("~1.1 GB"))
        assertTrue(text.contains("No filenames, paths or media are included."))
        assertFalse(text.contains("/storage"))
        assertFalse(text.contains("WhatsApp/Media"))
    }

    @Test
    fun `all files access off omits the folder lines`() {
        val text = Diagnostics.format(facts(allFilesAccess = false))

        assertTrue(text.contains("All Files Access: not granted"))
        assertTrue(text.contains("Folder counts omitted"))
        assertFalse(text.contains("Video"))
    }

    @Test
    fun `missing media folder omits the folder lines`() {
        val text = Diagnostics.format(facts(mediaFolderFound = false))

        assertTrue(text.contains("WhatsApp media folder not found"))
        assertFalse(text.contains("Video"))
    }

    @Test
    fun `counts and sizes are rounded, not exact`() {
        assertEquals("412 files", Diagnostics.count(412))
        assertEquals("1 file", Diagnostics.count(1))
        assertEquals("~3.4k files", Diagnostics.count(3_412))
        assertEquals("~1.1 GB", Diagnostics.size(1_073_741_824L))
        assertEquals("~2 MB", Diagnostics.size(2_000_000L))
    }
}
