package com.cleansweep.whatsapp.quarantine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class QuarantineTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun quarantine(): Quarantine = Quarantine(File(tmp.root, "quarantine"))

    private fun source(relative: String, bytes: ByteArray): File {
        val f = File(tmp.root, relative)
        f.parentFile?.mkdirs()
        f.writeBytes(bytes)
        return f
    }

    @Test
    fun `move and restore preserves the bytes and the path`() {
        val q = quarantine()
        val original = source("media/Private/VID-1.mp4", ByteArray(2048) { 7 })

        val entry = q.moveIn(original, now = 1_000L)
        assertNotNull(entry)

        assertFalse("original must be gone", original.exists())
        val stored = q.storedFile(entry!!.id)
        assertTrue(stored.isFile)
        assertEquals(2048L, stored.length())
        assertEquals(2048L, entry.sizeBytes)
        assertEquals(listOf(entry.id), q.entries().map { it.id })

        assertTrue(q.restore(entry))
        assertTrue(original.isFile)
        assertEquals(2048L, original.length())
        assertTrue(q.entries().isEmpty())
    }

    @Test
    fun `restore recreates a parent directory WhatsApp removed in the meantime`() {
        val q = quarantine()
        val original = source("media/Sent/IMG-1.jpg", ByteArray(32))
        val entry = q.moveIn(original, now = 1L)!!

        original.parentFile!!.deleteRecursively()
        assertFalse(original.parentFile!!.exists())

        assertTrue(q.restore(entry))
        assertTrue(original.isFile)
    }

    @Test
    fun `restoreAll puts every quarantined file back`() {
        val q = quarantine()
        val files = (1..3).map { i ->
            source("media/bulk-$i.mp4", ByteArray(i * 16)).also { q.moveIn(it, now = 1L) }
        }
        assertEquals(3, q.entries().size)

        val restored = q.restoreAll()

        assertEquals(3, restored)
        assertTrue(q.entries().isEmpty())
        files.forEach { assertTrue(it.isFile) }
    }

    @Test
    fun `purge only removes entries at or before the cutoff`() {
        val q = quarantine()
        val old = q.moveIn(source("media/a.mp4", ByteArray(10)), now = 1_000L)!!
        val recent = q.moveIn(source("media/b.mp4", ByteArray(20)), now = 5_000L)!!

        val purged = q.purgeOlderThan(cutoff = 3_000L)

        assertEquals(1, purged)
        assertFalse(q.storedFile(old.id).exists())
        assertTrue(q.storedFile(recent.id).isFile)
        assertEquals(listOf(recent.id), q.entries().map { it.id })
    }

    @Test
    fun `files nobody claims are reported as orphans, not hidden`() {
        val q = quarantine()
        q.ensure()
        val stray = File(tmp.root, "quarantine/999-orphan.mp4").apply { writeBytes(ByteArray(5)) }
        q.moveIn(source("media/c.mp4", ByteArray(3)), now = 1L)

        val orphans = q.orphans()

        assertEquals(listOf(stray.name), orphans.map { it.name })
        assertEquals(1, q.entries().size)
    }

    @Test
    fun `part leftovers are reported and purgeable, not hidden`() {
        val q = quarantine().ensure()
        val part = File(tmp.root, "quarantine/123-interrupted.mp4.part").apply {
            writeBytes(ByteArray(7))
        }

        assertEquals(listOf(part.name), q.orphans().map { it.name })
        assertEquals(1, q.purgeAll())
        assertFalse(part.exists())
    }

    @Test
    fun `purgeAll also clears orphans from an interrupted move`() {
        val q = quarantine()
        q.ensure()
        val orphan = File(tmp.root, "quarantine/123-interrupted.mp4").apply { writeBytes(ByteArray(9)) }
        q.moveIn(source("media/e.mp4", ByteArray(4)), now = 1L)

        val purged = q.purgeAll()

        assertEquals(2, purged)
        assertFalse(orphan.exists())
        assertTrue(q.entries().isEmpty())
    }

    @Test
    fun `the journal is readable by a fresh instance`() {
        val first = quarantine()
        val entry = first.moveIn(source("media/d.mp4", ByteArray(64)), now = 42L)!!

        val second = Quarantine(File(tmp.root, "quarantine"))
        val reloaded = second.entries()

        assertEquals(1, reloaded.size)
        assertEquals(entry.id, reloaded[0].id)
        assertEquals(entry.originalPath, reloaded[0].originalPath)
        assertEquals(64L, reloaded[0].sizeBytes)
        assertEquals(42L, reloaded[0].movedAt)
    }

    @Test
    fun `moving a missing file is a no-op rather than an error`() {
        val q = quarantine()
        val entry = q.moveIn(File(tmp.root, "nope.mp4"), now = 1L)
        assertEquals(null, entry)
        assertTrue(q.entries().isEmpty())
    }

    @Test
    fun `the sweep drops files at the retention edge and keeps younger ones`() {
        val day = 24L * 60 * 60 * 1000
        val now = 30L * day
        val q = quarantine()
        val expired = q.moveIn(source("media/old.mp4", ByteArray(4)), now - Quarantine.RETENTION_MS)!!
        val fresh = q.moveIn(source("media/new.mp4", ByteArray(4)), now - Quarantine.RETENTION_MS + 1)!!

        assertEquals(1, q.purgeExpired(now))

        assertFalse(q.storedFile(expired.id).exists())
        assertTrue(q.storedFile(fresh.id).isFile)
        assertEquals(listOf(fresh.id), q.entries().map { it.id })
    }

    @Test
    fun `the sweep is idempotent`() {
        val now = 10L * 24 * 60 * 60 * 1000
        val q = quarantine()
        q.moveIn(source("media/a.mp4", ByteArray(4)), now - Quarantine.RETENTION_MS - 1)

        assertEquals(1, q.purgeExpired(now))
        assertEquals(0, q.purgeExpired(now))
    }

    @Test
    fun `a failed delete keeps the journal entry for a later sweep`() {
        val now = 10L * 24 * 60 * 60 * 1000
        val q = quarantine()
        val entry = q.moveIn(source("media/stuck.mp4", ByteArray(8)), now = 1L)!!

        // Replace the quarantined file with a non-empty directory: delete() fails,
        // which is what a locked or read-only file looks like to the sweep.
        val stored = q.storedFile(entry.id)
        stored.delete()
        stored.mkdirs()
        File(stored, "child").writeBytes(ByteArray(1))

        assertEquals(0, q.purgeExpired(now))
        assertEquals(listOf(entry.id), q.entries().map { it.id })
    }

    @Test
    fun `restore does not overwrite a file that now occupies the path`() {
        val q = quarantine()
        val original = source("media/doc.mp4", ByteArray(4) { 1 })
        val entry = q.moveIn(original, now = 1L)!!

        original.writeBytes(ByteArray(4) { 9 })

        val restored = q.restoreTo(entry)!!

        assertTrue(restored.isFile)
        assertNotEquals(original.absolutePath, restored.absolutePath)
        assertEquals(9.toByte(), original.readBytes()[0])
        assertEquals(1.toByte(), restored.readBytes()[0])
        assertTrue(q.entries().isEmpty())
    }

    @Test
    fun `a filename with a tab or newline survives the journal`() {
        val q = quarantine()
        val weird = source("media/weird\ttab\nname.mp4", ByteArray(6))
        val entry = q.moveIn(weird, now = 1L)!!

        val reloaded = Quarantine(File(tmp.root, "quarantine")).entries().single()

        assertEquals(entry.id, reloaded.id)
        assertEquals(weird.absolutePath, reloaded.originalPath)
    }

    @Test
    fun `a legacy journal without a header still parses`() {
        val q = quarantine()
        q.ensure()
        File(tmp.root, "quarantine/journal.tsv").writeText("/id\t/media/old.mp4\t12\t5\n")

        val entry = q.entries().single()

        assertEquals("/media/old.mp4", entry.originalPath)
        assertEquals(12L, entry.sizeBytes)
    }

    @Test
    fun `days left is a ceiling, clamped at zero`() {
        val now = 1_700_000_000_000L
        val day = 24L * 60 * 60 * 1000
        fun entry(movedAt: Long) = QuarantinedFile("id", "/media/a.mp4", 1, movedAt)

        assertEquals(3L, Quarantine.daysLeft(entry(now), now))
        assertEquals(3L, Quarantine.daysLeft(entry(now + 1), now))
        assertEquals(2L, Quarantine.daysLeft(entry(now - day), now))
        assertEquals(2L, Quarantine.daysLeft(entry(now - day - 1), now))
        assertEquals(1L, Quarantine.daysLeft(entry(now - 2 * day), now))
        assertEquals(0L, Quarantine.daysLeft(entry(now - 3 * day), now))
        assertEquals(0L, Quarantine.daysLeft(entry(now - 30 * day), now))
    }

    @Test
    fun `purge reports only bytes it actually deleted`() {
        val q = quarantine().ensure()
        val first = File(tmp.root, "one.bin").apply { writeBytes(ByteArray(120)) }
        val second = File(tmp.root, "two.bin").apply { writeBytes(ByteArray(80)) }
        val kept = q.moveIn(first, 1L)!!
        val vanished = q.moveIn(second, 2L)!!

        // Bytes already gone must not be claimed as freed.
        q.storedFile(vanished.id).delete()

        val result = q.purgeAllResult()

        assertEquals(2, result.count)
        assertEquals(120L, result.bytes)
        assertFalse(q.storedFile(kept.id).exists())
    }
}
