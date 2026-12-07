package com.cleansweep.whatsapp.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CrashNoteTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun dir(): File = File(tmp.root, "no_backup")

    @Test
    fun `write, read and clear round-trip`() {
        assertTrue(CrashNote.write(dir(), 123L, "ChatSweep 0.9.5", "at x.y(Z.kt:1)"))

        val report = CrashNote.read(dir())!!
        assertEquals(123L, report.timestamp)
        assertTrue(report.text.contains("ChatSweep 0.9.5"))
        assertTrue(report.text.contains("at x.y(Z.kt:1)"))

        CrashNote.clear(dir())
        assertNull(CrashNote.read(dir()))
    }

    @Test
    fun `a corrupt header is ignored, not shown`() {
        dir().mkdirs()
        File(dir(), "last-crash.txt").writeText("not a crash note\n123\nstuff")

        assertNull(CrashNote.read(dir()))
    }

    @Test
    fun `a missing note reads as null`() {
        assertNull(CrashNote.read(dir()))
    }
}
