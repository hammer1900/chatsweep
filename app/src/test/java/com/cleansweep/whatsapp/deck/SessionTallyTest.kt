package com.cleansweep.whatsapp.deck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTallyTest {

    @Test
    fun `a fresh tally is empty`() {
        val tally = SessionTally()

        assertTrue(tally.isEmpty)
        assertEquals(0, tally.decidedCount)
    }

    @Test
    fun `keeps and trashes add up separately`() {
        val tally = SessionTally()
        tally.keep(2_000L)
        tally.keep(3_000L)
        tally.trash(1_500L)

        assertEquals(2, tally.keptCount)
        assertEquals(5_000L, tally.keptBytes)
        assertEquals(1, tally.trashedCount)
        assertEquals(1_500L, tally.trashedBytes)
        assertEquals(3, tally.decidedCount)
        assertFalse(tally.isEmpty)
    }

    @Test
    fun `undo removes exactly one trash`() {
        val tally = SessionTally()
        tally.trash(1_000L)
        tally.trash(4_000L)

        tally.undoTrash(4_000L)

        assertEquals(1, tally.trashedCount)
        assertEquals(1_000L, tally.trashedBytes)
    }

    @Test
    fun `undo never goes below zero`() {
        val tally = SessionTally()
        tally.trash(1_000L)

        tally.undoTrash(9_999L)
        tally.undoTrash(9_999L)

        assertEquals(0, tally.trashedCount)
        assertEquals(0L, tally.trashedBytes)
        assertTrue(tally.isEmpty)
    }

    @Test
    fun `negative sizes cannot skew the totals`() {
        val tally = SessionTally()
        tally.keep(-50L)
        tally.trash(-70L)

        assertEquals(0L, tally.keptBytes)
        assertEquals(0L, tally.trashedBytes)
        assertEquals(2, tally.decidedCount)
    }

    @Test
    fun `duplicate trashes are counted and can be undone`() {
        val tally = SessionTally()
        tally.trash(1_000L)
        tally.duplicateTrash()

        assertEquals(1, tally.duplicateCount)

        tally.undoTrash(1_000L)
        tally.undoDuplicateTrash()

        assertEquals(0, tally.duplicateCount)
        assertEquals(0, tally.trashedCount)
    }

    @Test
    fun `duplicate count never goes below zero`() {
        val tally = SessionTally()
        tally.undoDuplicateTrash()
        assertEquals(0, tally.duplicateCount)
    }

    @Test
    fun `undoKeep takes one keep back`() {
        val tally = SessionTally()
        tally.keep(2_000L)
        tally.keep(3_000L)

        tally.undoKeep(3_000L)

        assertEquals(1, tally.keptCount)
        assertEquals(2_000L, tally.keptBytes)
        assertEquals(1, tally.decidedCount)
    }

    @Test
    fun `undoKeep never goes below zero and can empty the session`() {
        val tally = SessionTally()
        tally.keep(500L)

        tally.undoKeep(500L)
        tally.undoKeep(500L)

        assertEquals(0, tally.keptCount)
        assertEquals(0L, tally.keptBytes)
        assertTrue(tally.isEmpty)
    }
}
