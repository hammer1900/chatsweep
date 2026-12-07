package com.cleansweep.whatsapp.decisions

import com.cleansweep.whatsapp.Tsv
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

    @Synchronized
    fun get(key: String): Decision? = load()[key]

    /** True when the file should appear in the deck: never decided, or a keep that expired. */
    @Synchronized
    fun isPending(key: String, now: Long): Boolean {
        val decision = get(key) ?: return true
        return decision.verdict == Verdict.KEEP && decision.revisitAfter <= now
    }

    @Synchronized
    fun recordKeep(key: String, now: Long, snoozeMillis: Long = DEFAULT_SNOOZE_MS) {
        val map = load()
        map[key] = Decision(Verdict.KEEP, now, now + snoozeMillis)
        save(map)
    }

    @Synchronized
    fun recordTrash(key: String, now: Long) {
        val map = load()
        map[key] = Decision(Verdict.TRASH, now, Long.MAX_VALUE)
        save(map)
    }

    @Synchronized
    fun forget(key: String) {
        val map = load()
        if (map.remove(key) != null) save(map)
    }

    /** Put back a decision captured before an undo, or remove it when null. */
    @Synchronized
    fun put(key: String, decision: Decision?) {
        val map = load()
        if (decision == null) map.remove(key) else map[key] = decision
        save(map)
    }

    /**
     * Forget every decision for [path], whatever size and modified time it had.
     *
     * Quarantine's journal does not store the modified time, so a file restored
     * from the Quarantine screen cannot rebuild its [key]. Forgetting by path is
     * the safe direction: a file that comes back must be reviewable again, and
     * the only cost is re-deciding a re-downloaded copy.
     */
    @Synchronized
    fun forgetByPath(path: String): Int {
        val map = load()
        val prefix = "$path|"
        val keys = map.keys.filter { it.startsWith(prefix) }
        if (keys.isEmpty()) return 0
        keys.forEach { map.remove(it) }
        save(map)
        return keys.size
    }

    @Synchronized
    fun clear() {
        cache = mutableMapOf()
        file.delete()
    }

    @Synchronized
    fun size(): Int = load().size

    @Synchronized
    fun count(verdict: Verdict): Int = load().values.count { it.verdict == verdict }

    // ------------------------------------------------------------------ internals

    @Synchronized
    private fun load(): MutableMap<String, Decision> {
        cache?.let { return it }

        val map = mutableMapOf<String, Decision>()
        if (file.isFile) {
            var encoded = false
            file.forEachLine(Charsets.UTF_8) { line ->
                if (line == Tsv.DECISIONS_HEADER) {
                    encoded = true
                    return@forEachLine
                }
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

                val key = if (encoded) Tsv.unescape(parts[0]) else parts[0]
                map[key] = Decision(verdict, decidedAt, revisitAfter)
            }
        }
        cache = map
        return map
    }

    @Synchronized
    private fun save(map: Map<String, Decision>) {
        cache = map.toMutableMap()
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        try {
            tmp.printWriter(Charsets.UTF_8).use { out ->
                out.println(Tsv.DECISIONS_HEADER)
                for ((key, decision) in map) {
                    out.print(Tsv.escape(key))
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

        private val shared = mutableMapOf<String, DecisionStore>()

        /**
         * One store per file per process. Separate instances cache separately,
         * so a restore in one screen can be overwritten by a stale save in
         * another. Tests construct directly; the app uses this.
         */
        @Synchronized
        fun shared(file: File): DecisionStore =
            shared.getOrPut(file.absolutePath) { DecisionStore(file) }
    }
}
