package com.cleansweep.whatsapp.decisions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
    fun `a fresh file is pending`() {
        assertTrue(store().isPending(DecisionStore.key("/a.mp4", 1, 1), now = 100L))
    }

    @Test
    fun `a keep hides the file until it expires, then brings it back`() {
        val s = store()
        val key = DecisionStore.key("/a.mp4", 100, 1_000)

        s.recordKeep(key, now = 1_000L, snoozeMillis = 500L)

        assertFalse(s.isPending(key, now = 1_200L))
        assertTrue(s.isPending(key, now = 1_500L))
        assertTrue(s.isPending(key, now = 9_999L))
    }

    @Test
    fun `a trash is final`() {
        val s = store()
        val key = DecisionStore.key("/b.mp4", 100, 1_000)

        s.recordTrash(key, now = 1L)

        assertFalse(s.isPending(key, now = 1L))
        assertFalse(s.isPending(key, now = Long.MAX_VALUE / 2))
    }

    @Test
    fun `forgetting a decision makes the file pending again`() {
        val s = store()
        val key = DecisionStore.key("/c.mp4", 100, 1_000)
        s.recordTrash(key, now = 1L)

        s.forget(key)

        assertNull(s.get(key))
        assertTrue(s.isPending(key, now = 2L))
    }

    @Test
    fun `decisions and their expiry survive a new instance`() {
        val key = DecisionStore.key("/d.mp4", 200, 2_000)
        store().recordKeep(key, now = 1_000L, snoozeMillis = 5_000L)

        val reloaded = store()
        val decision = reloaded.get(key)!!

        assertEquals(Verdict.KEEP, decision.verdict)
        assertEquals(1_000L, decision.decidedAt)
        assertEquals(6_000L, decision.revisitAfter)
        assertFalse(reloaded.isPending(key, now = 5_000L))
        assertTrue(reloaded.isPending(key, now = 6_000L))
    }

    @Test
    fun `a redownloaded file is a different decision`() {
        val original = DecisionStore.key("/e.mp4", 300, 1_000)
        val redownloaded = DecisionStore.key("/e.mp4", 300, 9_000)

        val s = store()
        s.recordTrash(original, now = 1L)

        assertFalse(s.isPending(original, now = 2L))
        assertTrue(s.isPending(redownloaded, now = 2L))
    }

    @Test
    fun `old three-column keeps get a lease instead of flooding revisit`() {
        val file = File(tmp.root, "decisions.tsv")
        val key = DecisionStore.key("/old.mp4", 10, 20)
        file.writeText("$key\tKEEP\t1000\n")

        val s = DecisionStore(file)

        assertEquals(
            1_000L + DecisionStore.DEFAULT_SNOOZE_MS,
            s.get(key)!!.revisitAfter
        )
        assertFalse(s.isPending(key, now = 50_000L))
    }

    @Test
    fun `counts decisions by verdict`() {
        val s = store()
        s.recordKeep(DecisionStore.key("/a", 1, 1), now = 1L)
        s.recordKeep(DecisionStore.key("/b", 2, 2), now = 1L)
        s.recordTrash(DecisionStore.key("/c", 3, 3), now = 1L)

        assertEquals(2, s.count(Verdict.KEEP))
        assertEquals(1, s.count(Verdict.TRASH))
    }

    @Test
    fun `clear removes every decision`() {
        val s = store()
        s.recordTrash(DecisionStore.key("/a", 1, 1), now = 1L)
        s.recordKeep(DecisionStore.key("/b", 2, 2), now = 1L)

        s.clear()

        assertEquals(0, s.size())
    }

    @Test
    fun `forgetting by path clears every version of one file`() {
        val s = store()
        val path = "/media/a.mp4"
        s.recordTrash(DecisionStore.key(path, 100, 1_000), now = 1L)
        s.recordKeep(DecisionStore.key(path, 100, 9_000), now = 1L)
        s.recordTrash(DecisionStore.key("/media/b.mp4", 100, 1_000), now = 1L)

        val forgotten = s.forgetByPath(path)

        assertEquals(2, forgotten)
        assertTrue(s.isPending(DecisionStore.key(path, 100, 1_000), now = 2L))
        assertFalse(s.isPending(DecisionStore.key("/media/b.mp4", 100, 1_000), now = 2L))
    }

    @Test
    fun `a path that prefixes another is not forgotten by accident`() {
        val s = store()
        s.recordTrash(DecisionStore.key("/a.mp4", 1, 1), now = 1L)
        s.recordTrash(DecisionStore.key("/a.mp4.bak", 1, 1), now = 1L)

        s.forgetByPath("/a.mp4")

        assertFalse(s.isPending(DecisionStore.key("/a.mp4.bak", 1, 1), now = 2L))
    }

    @Test
    fun `put restores a previous decision and null removes it`() {
        val s = store()
        val key = DecisionStore.key("/media/keep.mp4", 10, 20)
        val keep = Decision(Verdict.KEEP, 1_000L, 2_000L)

        s.put(key, keep)
        assertEquals(keep, s.get(key))

        s.put(key, null)
        assertNull(s.get(key))
    }

    @Test
    fun `keys with separators survive a reload`() {
        val key = DecisionStore.key("/media/a\tb\nc|d.mp4", 1, 2)
        store().recordKeep(key, now = 1L)

        val reloaded = store().get(key)

        assertNotNull(reloaded)
        assertEquals(Verdict.KEEP, reloaded!!.verdict)
    }
}
