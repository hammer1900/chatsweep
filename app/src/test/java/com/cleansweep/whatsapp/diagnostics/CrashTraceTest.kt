package com.cleansweep.whatsapp.diagnostics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashTraceTest {

    @Test
    fun `messages and filenames are dropped, classes and frames kept`() {
        val trace = """
            java.lang.RuntimeException: cannot place VID-1.mp4 into quarantine
            	at com.cleansweep.whatsapp.Quarantine.moveIn(Quarantine.kt:72)
            Caused by: java.io.IOException: /storage/emulated/0/Android/media/VID-2.mp4
            	at com.cleansweep.whatsapp.Quarantine.copy(Quarantine.kt:240)
        """.trimIndent()

        val out = CrashTrace.classOnly(trace)

        assertTrue(out.contains("java.lang.RuntimeException"))
        assertTrue(out.contains("at com.cleansweep.whatsapp.Quarantine.moveIn(Quarantine.kt:72)"))
        assertTrue(out.contains("Caused by: java.io.IOException"))
        assertFalse(out.contains("VID-1.mp4"))
        assertFalse(out.contains("VID-2.mp4"))
        assertFalse(out.contains("/storage"))
        assertFalse(out.contains("cannot place"))
    }

    @Test
    fun `unrelated prose is not copied`() {
        val out = CrashTrace.classOnly("a message line\n\tat java.lang.Thread.run(Thread.java:1012)")

        assertFalse(out.contains("a message line"))
        assertTrue(out.contains("at java.lang.Thread.run(Thread.java:1012)"))
    }
}
