package com.cleansweep.whatsapp.decisions

import java.io.File
import java.io.IOException

enum class Verdict { KEEP, TRASH }

/**
 * Remembers what the user decided about each file, so the deck does not ask
 * twice.
 *
 * Identity is path + size + modified time, not the path alone: WhatsApp
 * re-downloads media under the same name, and the re-downloaded copy is a
 * different file that deserves its own decision.
 *
 * Plain TSV on disk rather than a database. A full scan is ~3 s, so there is
 * nothing here worth the machinery of Room, and this stays testable in a JVM.
 */
class DecisionStore(private val file: File) {

    private var cache: MutableMap<String, Verdict>? = null

    fun verdict(key: String): Verdict? = load()[key]

    fun isDecided(key: String): Boolean = load().containsKey(key)

    fun record(key: String, verdict: Verdict, now: Long) {
        val map = load()
        map[key] = verdict
        save(map, now)
    }

    fun forget(key: String) {
        val map = load()
        if (map.remove(key) != null) save(map, System.currentTimeMillis())
    }

    fun clear() {
        cache = mutableMapOf()
        file.delete()
    }

    fun size(): Int = load().size

    // ------------------------------------------------------------------ internals

    private fun load(): MutableMap<String, Verdict> {
        cache?.let { return it }

        val map = mutableMapOf<String, Verdict>()
        if (file.isFile) {
            file.forEachLine(Charsets.UTF_8) { line ->
                if (line.isBlank()) return@forEachLine
                val parts = line.split('\t')
                if (parts.size < 2) return@forEachLine
                val verdict = runCatching { Verdict.valueOf(parts[1]) }.getOrNull()
                    ?: return@forEachLine
                map[parts[0]] = verdict
            }
        }
        cache = map
        return map
    }

    private fun save(map: Map<String, Verdict>, now: Long) {
        cache = map.toMutableMap()
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        try {
            tmp.printWriter(Charsets.UTF_8).use { out ->
                for ((key, verdict) in map) {
                    out.print(key)
                    out.print('\t')
                    out.print(verdict.name)
                    out.print('\t')
                    out.println(now)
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
        /** Identity of a file for decision purposes. */
        fun key(path: String, sizeBytes: Long, modifiedAt: Long): String =
            "$path|$sizeBytes|$modifiedAt"
    }
}
