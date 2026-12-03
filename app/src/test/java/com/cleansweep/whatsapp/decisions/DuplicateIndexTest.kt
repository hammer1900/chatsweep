package com.cleansweep.whatsapp.decisions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DuplicateIndexTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `starts empty and finds what was added`() {
        val index = DuplicateIndex(File(tmp.root, "hashes.tsv"))
        assertTrue(index.isEmpty())

        index.add("abc", "/media/a.mp4")

        assertEquals("/media/a.mp4", index.pathFor("abc"))
        assertNull(index.pathFor("nope"))
        assertFalse(index.isEmpty())
    }

    @Test
    fun `survives a new instance`() {
        val file = File(tmp.root, "hashes.tsv")
        DuplicateIndex(file).add("deadbeef", "/media/b.jpg")

        assertEquals("/media/b.jpg", DuplicateIndex(file).pathFor("deadbeef"))
    }

    @Test
    fun `the first path for a hash wins`() {
        val index = DuplicateIndex(File(tmp.root, "hashes.tsv"))
        index.add("abc", "/first.mp4")
        index.add("abc", "/second.mp4")

        assertEquals("/first.mp4", index.pathFor("abc"))
    }

    @Test
    fun `identical content hashes the same and different content does not`() {
        val a = File(tmp.root, "a.bin").apply { writeBytes(ByteArray(4096) { 7 }) }
        val b = File(tmp.root, "b.bin").apply { writeBytes(ByteArray(4096) { 7 }) }
        val c = File(tmp.root, "c.bin").apply { writeBytes(ByteArray(4096) { 8 }) }

        assertEquals(FileHash.sha256(a), FileHash.sha256(b))
        assertTrue(FileHash.sha256(a) != FileHash.sha256(c))
    }
}
