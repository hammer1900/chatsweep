package com.cleansweep.whatsapp

import java.io.File

/**
 * Deleting a cache folder outright.
 *
 * Only used for folders WhatsApp regenerates on demand: link previews and
 * statuses. Media goes through [com.cleansweep.whatsapp.quarantine.Quarantine]
 * instead, so it can be restored. Caches do not: parking 3,200 thumbnail blobs
 * in quarantine would make the restore list useless and free nothing until a
 * second purge.
 */
object CacheCleaner {

    /** Deletes every file under [dir]. Returns how many files went. */
    fun clear(dir: File): Int {
        if (!dir.isDirectory) return 0
        var deleted = 0
        dir.walkTopDown().forEach { entry ->
            if (entry.isFile && entry.delete()) deleted++
        }
        return deleted
    }
}
