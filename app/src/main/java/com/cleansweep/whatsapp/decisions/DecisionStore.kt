package com.cleansweep.whatsapp.decisions

import java.io.File
import java.io.IOException

enum class Verdict { KEEP, TRASH }

/**
 * What the user said about a file, and when it should come back.
 *
 * A trash is final. A keep is a lease: it expires after [DEFAULT_SNOOZE_MS] and
 * the file returns to the deck for re-approval.
 */
data class Decision(
    val verdict: Verdict,
    val decidedAt: Long,
    val revisitAfter: Long
)

/**
 * Remembers what the user decided about each file.
 *
 * Identity is path + size + modified time, not the path alone: WhatsApp
 * re-downloads media under the same name, and the re-downloaded copy is a
 * different file that deserves its own decision.
 *
 * Plain TSV on disk rather than a database. A full scan is ~3 s, so there is
 * nothing here worth the machinery of Room, and this stays testable in a JVM.
 */
class DecisionStore(private val file: File) {

    private var cache: MutableMap<String, Decision>? = null

    fun get(key: String): Decision? = load()[key]

    /** True when the file should appear in the deck: never decided, or a keep that expired. */
    fun isPending(key: String, now: Long): Boolean {
        val decision = get(key) ?: return true
        return decision.verdict == Verdict.KEEP && decision.revisitAfter <= now
    }

    fun recordKeep(key: String, now: Long, snoozeMillis: Long = DEFAULT_SNOOZE_MS) {
        val map = load()
        map[key] = Decision(Verdict.KEEP, now, now + snoozeMillis)
        save(map)
    }

    fun recordTrash(key: String, now: Long) {
        val map = load()
        map[key] = Decision(Verdict.TRASH, now, Long.MAX_VALUE)
        save(map)
    }

    fun forget(key: String) {
        val map = load()
        if (map.remove(key) != null) save(map)
    }

    /**
     * Forget every decision for [path], whatever size and modified time it had.
     *
     * Quarantine's journal does not store the modified time, so a file restored
     * from the Quarantine screen cannot rebuild its [key]. Forgetting by path is
     * the safe direction: a file that comes back must be reviewable again, and
     * the only cost is re-deciding a re-downloaded copy.
     */
    fun forgetByPath(path: String): Int {
        val map = load()
        val prefix = "$path|"
        val keys = map.keys.filter { it.startsWith(prefix) }
        if (keys.isEmpty()) return 0
        keys.forEach { map.remove(it) }
        save(map)
        return keys.size
    }

    fun clear() {
        cache = mutableMapOf()
        file.delete()
    }

    fun size(): Int = load().size

    fun count(verdict: Verdict): Int = load().values.count { it.verdict == verdict }

    // ------------------------------------------------------------------ internals

    private fun load(): MutableMap<String, Decision> {
        cache?.let { return it }

        val map = mutableMapOf<String, Decision>()
        if (file.isFile) {
            file.forEachLine(Charsets.UTF_8) { line ->
                if (line.isBlank()) return@forEachLine
                val parts = line.split('\t')
                if (parts.size < 3) return@forEachLine

                val verdict = runCatching { Verdict.valueOf(parts[1]) }.getOrNull()
                    ?: return@forEachLine
                val decidedAt = parts[2].toLongOrNull() ?: return@forEachLine

                // Old three-column format: treats a keep as permanent. Those
                // become a lease starting from when they were decided, so the
                // migration does not dump the whole kept archive into Revisit.
                val revisitAfter = parts.getOrNull(3)?.toLongOrNull()
                    ?: if (verdict == Verdict.KEEP) decidedAt + DEFAULT_SNOOZE_MS else Long.MAX_VALUE

                map[parts[0]] = Decision(verdict, decidedAt, revisitAfter)
            }
        }
        cache = map
        return map
    }

    private fun save(map: Map<String, Decision>) {
        cache = map.toMutableMap()
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        try {
            tmp.printWriter(Charsets.UTF_8).use { out ->
                for ((key, decision) in map) {
                    out.print(key)
                    out.print('\t')
                    out.print(decision.verdict.name)
                    out.print('\t')
                    out.print(decision.decidedAt)
                    out.print('\t')
                    out.println(decision.revisitAfter)
                }
            }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        } catch (e: IOException) {
            tmp.delete()
            throw e
        }
    }

    companion object {
        /** A keep is a lease. Three months is long enough not to nag. */
        const val DEFAULT_SNOOZE_MS = 90L * 24 * 60 * 60 * 1000

        /** Identity of a file for decision purposes. */
        fun key(path: String, sizeBytes: Long, modifiedAt: Long): String =
            "$path|$sizeBytes|$modifiedAt"
    }
}
