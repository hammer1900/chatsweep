package com.cleansweep.whatsapp.decisions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

        assertEquals(listOf("/media/a.mp4"), index.pathsFor("abc"))
        assertEquals(emptyList<String>(), index.pathsFor("nope"))
        assertFalse(index.isEmpty())
    }

    @Test
    fun `survives a new instance`() {
        val file = File(tmp.root, "hashes.tsv")
        DuplicateIndex(file).add("deadbeef", "/media/b.jpg")

        assertEquals(listOf("/media/b.jpg"), DuplicateIndex(file).pathsFor("deadbeef"))
    }

    @Test
    fun `remembers every kept path and removes one without losing the other`() {
        val index = DuplicateIndex(File(tmp.root, "hashes.tsv"))
        index.add("abc", "/first.mp4")
        index.add("abc", "/second.mp4")

        assertEquals(listOf("/first.mp4", "/second.mp4"), index.pathsFor("abc"))

        index.removePath("/first.mp4")
        assertEquals(listOf("/second.mp4"), index.pathsFor("abc"))

        index.removePath("/second.mp4")
        assertTrue(index.isEmpty())
        assertEquals(emptyList<String>(), index.pathsFor("abc"))
    }

    @Test
    fun `removePath is persisted and leaves other hashes alone`() {
        val file = File(tmp.root, "hashes.tsv")
        val index = DuplicateIndex(file)
        index.add("one", "/a")
        index.add("one", "/b")
        index.add("two", "/a")

        index.removePath("/a")

        assertEquals(listOf("/b"), DuplicateIndex(file).pathsFor("one"))
        assertEquals(emptyList<String>(), DuplicateIndex(file).pathsFor("two"))
    }

    @Test
    fun `paths with separators survive a reload`() {
        val file = File(tmp.root, "hashes.tsv")
        val weird = "/media/a\tb\nc.mp4"

        DuplicateIndex(file).add("h", weird)

        assertEquals(listOf(weird), DuplicateIndex(file).pathsFor("h"))
    }

    @Test
    fun `a legacy index without a header still parses`() {
        val file = File(tmp.root, "hashes.tsv")
        file.writeText("h\t/media/a.mp4\n")

        assertEquals(listOf("/media/a.mp4"), DuplicateIndex(file).pathsFor("h"))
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
