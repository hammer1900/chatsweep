package com.cleansweep.whatsapp

import java.io.File
import java.nio.file.Files

/**
 * Deleting a cache folder outright.
 *
 * Only used for folders WhatsApp regenerates on demand: link previews and
 * statuses. Media goes through [com.cleansweep.whatsapp.quarantine.Quarantine]
 * instead, so it can be restored. Caches do not: parking 3,200 thumbnail blobs
 * in quarantine would make the restore list useless and free nothing until a
 * second purge.
 *
 * Symlinks are skipped: following one would let a planted link delete files
 * outside the cache folder.
 */
object CacheCleaner {

    /** Deletes every regular file under [dir]. Returns how many files went. */
    fun clear(dir: File): Int {
        if (!dir.isDirectory) return 0
        var deleted = 0
        val stack = ArrayDeque<File>()
        stack.addLast(dir)
        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            if (Files.isSymbolicLink(current.toPath())) continue
            val children = current.listFiles() ?: continue
            for (child in children) {
                if (Files.isSymbolicLink(child.toPath())) continue
                if (child.isDirectory) {
                    stack.addLast(child)
                } else if (child.delete()) {
                    deleted++
                }
            }
        }
        return deleted
    }
}
