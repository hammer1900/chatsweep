package com.cleansweep.whatsapp

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CacheCleanerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `clears every file including nested ones`() {
        val dir = File(tmp.root, ".Links").apply { mkdirs() }
        (1..3).forEach { File(dir, "blob-$it").writeBytes(ByteArray(16)) }
        val nested = File(dir, "sub").apply { mkdirs() }
        File(nested, "deep.bin").writeBytes(ByteArray(8))

        val deleted = CacheCleaner.clear(dir)

        assertEquals(4, deleted)
        assertEquals(0, dir.walkTopDown().count { it.isFile })
    }

    @Test
    fun `a missing folder is a no-op`() {
        assertEquals(0, CacheCleaner.clear(File(tmp.root, "nope")))
    }

    @Test
    fun `a file passed instead of a folder is a no-op`() {
        val file = File(tmp.root, "not-a-dir").apply { writeText("x") }
        assertEquals(0, CacheCleaner.clear(file))
    }
}
