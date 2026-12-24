package com.cleansweep.whatsapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RepoNudgeTest {

    private val hour = 60L * 60 * 1000
    private val day = 24 * hour

    @Test
    fun `fresh install is not eligible before 24 hours`() {
        val start = 1_700_000_000_000L
        val state = RepoNudgeState(firstSeen = start, nextAt = 0L, done = false)

        assertFalse(RepoNudge.eligible(state, start))
        assertFalse(RepoNudge.eligible(state, start + 24 * hour - 1))
        assertTrue(RepoNudge.eligible(state, start + 24 * hour))
    }

    @Test
    fun `later snoozes 30 days and repeats until done`() {
        val start = 1_700_000_000_000L
        val state = RepoNudgeState(firstSeen = start, nextAt = 0L, done = false)
        val firstShown = start + 24 * hour
        val snoozed = RepoNudge.later(state, firstShown)

        assertFalse(RepoNudge.eligible(snoozed, firstShown + 29 * day))
        assertTrue(RepoNudge.eligible(snoozed, firstShown + 30 * day))

        val secondSnooze = RepoNudge.later(snoozed, firstShown + 30 * day)
        assertFalse(RepoNudge.eligible(secondSnooze, firstShown + 59 * day))
        assertTrue(RepoNudge.eligible(secondSnooze, firstShown + 60 * day))

        val done = RepoNudge.finished(secondSnooze, firstShown + 60 * day)
        assertFalse(RepoNudge.eligible(done, firstShown + 1000 * day))
    }

    @Test
    fun `show marks the snooze so process death cannot re-show it`() {
        val start = 1_700_000_000_000L
        val state = RepoNudgeState(firstSeen = start, nextAt = 0L, done = false)
        val shown = RepoNudge.shown(state, start + 25 * hour)

        assertFalse(RepoNudge.eligible(shown, start + 25 * hour + 1))
        assertTrue(RepoNudge.eligible(shown, start + 25 * hour + 30 * day))
    }

    @Test
    fun `clock going backwards rebases first seen and a huge future date is capped`() {
        val start = 1_700_000_000_000L
        val backwards = RepoNudgeState(firstSeen = start, nextAt = 0L, done = false)
        assertEquals(start - day, RepoNudge.normalize(backwards, start - day).firstSeen)
        assertFalse(RepoNudge.eligible(backwards, start - day))

        val farFuture = RepoNudgeState(
            firstSeen = start,
            nextAt = start + 5000 * day,
            done = false
        )
        val capped = RepoNudge.normalize(farFuture, start + 2 * day)
        assertEquals(start + 2 * day + RepoNudge.SNOOZE_MS, capped.nextAt)
    }
}
