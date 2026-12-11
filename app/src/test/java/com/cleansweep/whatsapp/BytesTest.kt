package com.cleansweep.whatsapp

import org.junit.Assert.assertEquals
import org.junit.Test

class BytesTest {

    @Test
    fun `bytes below one thousand stay bytes`() {
        assertEquals("0 B", Bytes.format(0))
        assertEquals("1 B", Bytes.format(1))
        assertEquals("999 B", Bytes.format(999))
    }

    @Test
    fun `decimal thresholds, not binary`() {
        assertEquals("1 KB", Bytes.format(1_000))
        assertEquals("1.5 KB", Bytes.format(1_500))
        assertEquals("1 MB", Bytes.format(1_000_000))
        assertEquals("1 GB", Bytes.format(1_000_000_000))
    }

    @Test
    fun `the reference device numbers convert exactly`() {
        // 2.96 GB and 1.99 GB are what Android Settings showed for these.
        assertEquals("2.96 GB", Bytes.format(2_960_000_000))
        assertEquals("1.99 GB", Bytes.format(1_990_000_000))
        assertEquals("318 MB", Bytes.format(318_000_000))
    }

    @Test
    fun `rounding up promotes the unit instead of printing 1000`() {
        assertEquals("1 MB", Bytes.format(999_950))
        assertEquals("1 MB", Bytes.format(999_999))
    }

    @Test
    fun `adaptive decimals keep three digits`() {
        assertEquals("9.99 MB", Bytes.format(9_990_000))
        assertEquals("99.9 MB", Bytes.format(99_900_000))
        assertEquals("318 MB", Bytes.format(318_400_000))
        assertEquals("5.39 GB", Bytes.format(5_390_000_000))
    }

    @Test
    fun `negative inputs never print a negative size`() {
        assertEquals("0 B", Bytes.format(-5))
    }

    @Test
    fun `coarse formatting rounds for diagnostics and marks itself`() {
        assertEquals("~1.1 GB", Bytes.formatCoarse(1_073_741_824))
        assertEquals("~2 MB", Bytes.formatCoarse(2_000_000))
        assertEquals("~318 MB", Bytes.formatCoarse(318_400_000))
        assertEquals("~999 B", Bytes.formatCoarse(999))
    }
}
