package com.cleansweep.whatsapp.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class PluralsTest {

    @Test
    fun `files agree with their count`() {
        assertEquals("0 files", Plurals.files(0))
        assertEquals("1 file", Plurals.files(1))
        assertEquals("2 files", Plurals.files(2))
        assertEquals("0 files", Plurals.files(-3))
    }

    @Test
    fun `days and decisions do not leak a plural`() {
        assertEquals("1 day", Plurals.days(1))
        assertEquals("2 days", Plurals.days(2))
        assertEquals("1 decision", Plurals.decisions(1))
        assertEquals("2 decisions", Plurals.decisions(2))
    }
}
