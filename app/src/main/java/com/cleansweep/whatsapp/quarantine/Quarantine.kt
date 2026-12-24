package com.cleansweep.whatsapp.quarantine

import com.cleansweep.whatsapp.Tsv
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** One file parked in quarantine, with everything needed to put it back. */
data class QuarantinedFile(
    val id: String,
    val originalPath: String,
    val sizeBytes: Long,
    val movedAt: Long
)

/** What a purge actually removed: entries gone and bytes this action deleted. */
data class PurgeResult(val count: Int, val bytes: Long)

/**
 * The safety net. A "delete" in ChatSweep is a move into here, so the file is
 * gone from WhatsApp's point of view but can be put back for three days.
 *
 * Design rules that matter:
 *  - The journal is written *after* the bytes are safely in quarantine, then
 *    rewritten atomically. A crash can therefore leave an orphaned file in the
 *    folder, but never a journal entry pointing at nothing. Orphans are
 *    surfaced by [orphans] instead of being silently dropped.
 *  - A partial copy is never given a valid name: bytes land in `<id>.part`
 *    first and are renamed into place only when complete.
 *  - Restoring re-creates the original parent directory, because WhatsApp may
 *    have removed an empty `Sent/` or per-chat folder in the meantime.
 *
 * No Android APIs here on purpose: the whole class runs in a JVM test.
 */
class Quarantine(private val root: File) {

    private val journal = File(root, JOURNAL_NAME)

    fun ensure(): Quarantine {
        if (!root.exists() && !root.mkdirs()) {
            throw IOException("cannot create quarantine at ${root.absolutePath}")
        }
        return this
    }

    fun storedFile(id: String): File = File(root, id)

    /** Move [source] into quarantine and record it. Returns null if it was not a file. */
    fun moveIn(source: File, now: Long): QuarantinedFile? = synchronized(LOCK) {
        if (!source.isFile) return null
        ensure()

        val id = uniqueId(source.name, now)
        val dest = storedFile(id)
        val part = File(root, "$id$PART_SUFFIX")

        val renamed = source.renameTo(part)
        if (!renamed) copy(source, part)

        if (!part.renameTo(dest)) {
            if (renamed) {
                // The original name is gone. Try to put it back rather than
                // leaving an unreachable part behind.
                if (part.renameTo(source)) {
                    throw IOException("could not finalise ${source.name}; original restored")
                }
                throw IOException(
                    "could not finalise ${source.name}; bytes are in ${part.absolutePath}"
                )
            }
            part.delete()
            throw IOException("cannot place ${source.name} into quarantine")
        }

        if (!renamed && !source.delete()) {
            // Do not keep a copy while the original stays: that makes two claims
            // on the same bytes and confuses restore.
            dest.delete()
            throw IOException("copied ${source.name} but could not delete the original")
        }

        val entry = QuarantinedFile(id, source.absolutePath, dest.length(), now)
        try {
            appendJournal(entry)
        } catch (e: IOException) {
            // Bytes moved but no record: put them back so they cannot become an
            // unclaimed file that a later purge deletes.
            if (dest.renameTo(source)) {
                throw IOException("could not record ${source.name}; original restored", e)
            }
            throw IOException(
                "could not record ${source.name}; bytes are in ${dest.absolutePath}", e
            )
        }
        entry
    }

    fun entries(): List<QuarantinedFile> = synchronized(LOCK) {
        if (!journal.isFile) emptyList() else readJournal(journal)
    }

    /** Put [entry] back where it came from. Removes the journal entry either way. */
    fun restore(entry: QuarantinedFile): Boolean = restoreTo(entry) != null

    /**
     * Restore [entry]. If a file already occupies the original path, restore
     * beside it under a unique name instead of overwriting it. Returns where the
     * file landed, or null.
     */
    fun restoreTo(entry: QuarantinedFile): File? = synchronized(LOCK) {
        val stored = storedFile(entry.id)
        if (!stored.isFile) {
            removeJournalEntry(entry.id)
            return null
        }

        val original = File(entry.originalPath)
        original.parentFile?.mkdirs()

        val target = uniqueTarget(original)
        if (stored.renameTo(target)) {
            removeJournalEntry(entry.id)
            return target
        }

        // Rename can fail across filesystems. Reserve a fresh name so a copy can
        // never truncate a file that appeared in the meantime.
        val fresh = uniqueTarget(original)
        val reserved = try {
            fresh.createNewFile()
        } catch (e: IOException) {
            false
        }
        if (!reserved && fresh.exists()) return null

        return try {
            copy(stored, fresh)
            if (stored.delete()) {
                removeJournalEntry(entry.id)
                fresh
            } else {
                // The copy landed but the quarantined copy remains: drop the
                // duplicate we just made and keep the entry for a retry.
                fresh.delete()
                null
            }
        } catch (e: IOException) {
            fresh.delete()
            null
        }
    }

    /** Never hand back a path that already exists. */
    private fun uniqueTarget(original: File): File {
        if (!original.exists()) return original
        val parent = original.parentFile ?: return original
        val dot = original.name.lastIndexOf('.')
        val stem = if (dot > 0) original.name.substring(0, dot) else original.name
        val ext = if (dot > 0) original.name.substring(dot) else ""
        var n = 1
        while (true) {
            val suffix = if (n == 1) " (restored)" else " (restored $n)"
            val candidate = File(parent, stem + suffix + ext)
            if (!candidate.exists()) return candidate
            n++
        }
    }

    /** Put every quarantined file back. Returns how many made it. */
    fun restoreAll(): Int {
        var restored = 0
        for (entry in entries()) {
            if (restore(entry)) restored++
        }
        return restored
    }

    /**
     * Delete everything trashed longer ago than [RETENTION_MS]. This is the
     * sweep that runs without the user opening the Quarantine screen; it is
     * called when the app process starts.
     */
    fun purgeExpired(now: Long): Int = purgeOlderThan(now - RETENTION_MS)

    /** Delete quarantined files moved at or before [cutoff]. Returns how many went. */
    fun purgeOlderThan(cutoff: Long): Int = purgeOlderThanResult(cutoff).count

    private fun purgeOlderThanResult(cutoff: Long): PurgeResult = synchronized(LOCK) {
        var count = 0
        var bytes = 0L
        for (entry in entries()) {
            if (entry.movedAt > cutoff) continue
            val stored = storedFile(entry.id)
            // Missing is fine: the bytes are already gone, so drop the entry but
            // do not claim them as freed. A failed delete is not fine: keep the
            // entry so a later sweep can retry.
            if (!stored.exists()) {
                removeJournalEntry(entry.id)
                count++
                continue
            }
            if (stored.delete()) {
                bytes += entry.sizeBytes
                count++
                removeJournalEntry(entry.id)
            }
        }
        PurgeResult(count, bytes)
    }

    /** Purge everything: journal entries and files no entry claims. */
    fun purgeAll(): Int = purgeAllResult().count

    /** Purge everything, reporting only the bytes this call actually deleted. */
    fun purgeAllResult(): PurgeResult = synchronized(LOCK) {
        val entries = purgeOlderThanResult(Long.MAX_VALUE)
        var orphans = 0
        var orphanBytes = 0L
        for (file in orphans()) {
            val size = file.length()
            if (file.delete()) {
                orphans++
                orphanBytes += size
            }
        }
        PurgeResult(entries.count + orphans, entries.bytes + orphanBytes)
    }

    /**
     * Delete unclaimed files. These can only come from an interrupted move, and
     * they live in our own folder, so they are safe to drop.
     */
    fun purgeOrphans(): Int = synchronized(LOCK) {
        var purged = 0
        for (file in orphans()) {
            if (file.delete()) purged++
        }
        purged
    }

    /**
     * Files in the folder that no journal entry claims, including `.part`
     * leftovers from an interrupted move: nothing may be hidden from the
     * Quarantine screen or the purge.
     */
    fun orphans(): List<File> = synchronized(LOCK) {
        val claimed = entries().map { it.id }.toSet()
        root.listFiles()
            ?.filter { it.isFile }
            ?.filter { it.name != JOURNAL_NAME }
            ?.filter { it.name !in claimed }
            ?: emptyList()
    }

    fun totalBytes(): Long = synchronized(LOCK) { entries().sumOf { it.sizeBytes } }

    // ------------------------------------------------------------------ internals

    private fun uniqueId(name: String, now: Long): String {
        val base = "$now-$name"
        if (!storedFile(base).exists()) return base
        var n = 2
        while (storedFile("$base-$n").exists()) n++
        return "$base-$n"
    }

    private fun appendJournal(entry: QuarantinedFile) {
        val all = entries() + entry
        writeJournal(all)
    }

    private fun removeJournalEntry(id: String) {
        writeJournal(entries().filterNot { it.id == id })
    }

    private fun writeJournal(entries: List<QuarantinedFile>) {
        ensure()
        val tmp = File(root, "$JOURNAL_NAME.tmp")
        tmp.printWriter(Charsets.UTF_8).use { out ->
            out.println(Tsv.JOURNAL_HEADER)
            for (e in entries) {
                out.print(Tsv.escape(e.id))
                out.print('\t')
                out.print(Tsv.escape(e.originalPath))
                out.print('\t')
                out.print(e.sizeBytes)
                out.print('\t')
                out.println(e.movedAt)
            }
        }
        if (!tmp.renameTo(journal)) {
            tmp.copyTo(journal, overwrite = true)
            tmp.delete()
        }
    }

    private fun readJournal(file: File): List<QuarantinedFile> {
        val result = mutableListOf<QuarantinedFile>()
        var encoded = false
        file.forEachLine(Charsets.UTF_8) { line ->
            if (line == Tsv.JOURNAL_HEADER) {
                encoded = true
                return@forEachLine
            }
            if (line.isBlank()) return@forEachLine
            val parts = line.split('\t')
            if (parts.size != 4) return@forEachLine
            val size = parts[2].toLongOrNull() ?: return@forEachLine
            val movedAt = parts[3].toLongOrNull() ?: return@forEachLine
            val id = if (encoded) Tsv.unescape(parts[0]) else parts[0]
            val path = if (encoded) Tsv.unescape(parts[1]) else parts[1]
            result += QuarantinedFile(id, path, size, movedAt)
        }
        return result
    }

    private fun copy(from: File, to: File) {
        try {
            FileInputStream(from).use { input: InputStream ->
                FileOutputStream(to).use { output: OutputStream ->
                    input.copyTo(output, DEFAULT_BUFFER_SIZE)
                }
            }
        } catch (e: IOException) {
            to.delete()
            throw e
        }
    }

    companion object {
        /** How long a trashed file can be taken back before the sweep deletes it. */
        const val RETENTION_MS = 3L * 24 * 60 * 60 * 1000

        private const val DAY_MS = 24L * 60 * 60 * 1000

        /**
         * Whole days of quarantine left, ceiling, clamped at 0. Epoch arithmetic
         * on purpose: no timezone or DST step can lengthen or shorten the window.
         */
        fun daysLeft(entry: QuarantinedFile, now: Long): Long {
            val remaining = entry.movedAt + RETENTION_MS - now
            if (remaining <= 0) return 0
            // A future movedAt (clock skew) must not buy a longer window.
            val capped = remaining.coerceAtMost(RETENTION_MS)
            return (capped + DAY_MS - 1) / DAY_MS
        }

        /**
         * One process-wide lock for every journal mutation. The launch sweep, the
         * Quarantine screen and the deck all touch the same journal, and it is a
         * read-modify-write file: two writers can drop each other's entries.
         */
        private val LOCK = Any()

        private const val JOURNAL_NAME = "journal.tsv"
        private const val PART_SUFFIX = ".part"
    }
}
