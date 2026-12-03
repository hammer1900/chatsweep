package com.cleansweep.whatsapp.decisions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DecisionStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun store(): DecisionStore = DecisionStore(File(tmp.root, "decisions.tsv"))

    @Test
    fun `records and reads back a verdict`() {
        val s = store()
        val key = DecisionStore.key("/media/a.mp4", 100, 1_000)

        assertFalse(s.isDecided(key))
        s.record(key, Verdict.TRASH, now = 5L)

        assertTrue(s.isDecided(key))
        assertEquals(Verdict.TRASH, s.verdict(key))
    }

    @Test
    fun `forgetting a decision makes the file eligible again`() {
        val s = store()
        val key = DecisionStore.key("/media/a.mp4", 100, 1_000)
        s.record(key, Verdict.KEEP, now = 1L)

        s.forget(key)

        assertNull(s.verdict(key))
        assertFalse(s.isDecided(key))
    }

    @Test
    fun `decisions survive a new instance`() {
        val key = DecisionStore.key("/media/b.mp4", 200, 2_000)
        store().record(key, Verdict.KEEP, now = 1L)

        val reloaded = store()

        assertEquals(Verdict.KEEP, reloaded.verdict(key))
        assertEquals(1, reloaded.size())
    }

    @Test
    fun `a redownloaded file is a different decision`() {
        val original = DecisionStore.key("/media/c.mp4", 300, 1_000)
        val redownloaded = DecisionStore.key("/media/c.mp4", 300, 9_000)

        val s = store()
        s.record(original, Verdict.TRASH, now = 1L)

        assertTrue(s.isDecided(original))
        assertFalse(s.isDecided(redownloaded))
    }

    @Test
    fun `clear removes every decision`() {
        val s = store()
        s.record(DecisionStore.key("/a", 1, 1), Verdict.KEEP, now = 1L)
        s.record(DecisionStore.key("/b", 2, 2), Verdict.TRASH, now = 1L)

        s.clear()

        assertEquals(0, s.size())
        assertFalse(s.isDecided(DecisionStore.key("/a", 1, 1)))
    }
}
