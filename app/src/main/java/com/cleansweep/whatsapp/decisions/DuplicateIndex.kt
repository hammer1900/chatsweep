package com.cleansweep.whatsapp.decisions

import com.cleansweep.whatsapp.Tsv
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * Remembers the content hashes of files the user kept, so the deck can say
 * "this is an identical copy of something you already kept".
 *
 * A hash can belong to several kept paths: two identical files can both be
 * kept, and undoing one must not erase the other's entry. Only keeps are
 * recorded. Comparing against everything on the device would suggest trashing
 * files the user never approved.
 */
class DuplicateIndex(private val file: File) {

    private var map: MutableMap<String, MutableSet<String>>? = null
    private var encoded = false

    @Synchronized
    fun isEmpty(): Boolean = load().isEmpty()

    /** Every kept path recorded for [hash], in the order they were added. */
    @Synchronized
    fun pathsFor(hash: String): List<String> = load()[hash]?.toList() ?: emptyList()

    @Synchronized
    fun add(hash: String, path: String) {
        val paths = load().getOrPut(hash) { mutableSetOf() }
        if (!paths.add(path)) return

        file.parentFile?.mkdirs()
        try {
            if (encoded) {
                file.appendText("$hash\t${Tsv.escape(path)}\n", Charsets.UTF_8)
            } else {
                // First write to a legacy file: migrate the whole thing so the
                // header and escaping apply to every line.
                rewrite(load())
            }
        } catch (e: IOException) {
            // Losing an index entry only costs a missed badge, never data.
        }
    }

    /** Remove every reference to [path], whatever hash recorded it. */
    @Synchronized
    fun removePath(path: String) {
        val map = load()
        var changed = false
        val entries = map.entries.iterator()
        while (entries.hasNext()) {
            val entry = entries.next()
            if (entry.value.remove(path)) changed = true
            if (entry.value.isEmpty()) entries.remove()
        }
        if (changed) rewrite(map)
    }

    @Synchronized
    fun clear() {
        map = mutableMapOf()
        encoded = false
        file.delete()
    }

    @Synchronized
    private fun load(): MutableMap<String, MutableSet<String>> {
        map?.let { return it }

        val loaded = mutableMapOf<String, MutableSet<String>>()
        var encodedFile = false
        if (file.isFile) {
            file.forEachLine(Charsets.UTF_8) { line ->
                if (line == Tsv.HASHES_HEADER) {
                    encodedFile = true
                    return@forEachLine
                }
                if (line.isBlank()) return@forEachLine
                val tab = line.indexOf('\t')
                if (tab <= 0) return@forEachLine
                val path = line.substring(tab + 1)
                loaded.getOrPut(line.substring(0, tab)) { mutableSetOf() }
                    .add(if (encodedFile) Tsv.unescape(path) else path)
            }
        }
        encoded = encodedFile
        map = loaded
        return loaded
    }

    private fun rewrite(map: Map<String, Set<String>>) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        try {
            tmp.printWriter(Charsets.UTF_8).use { out ->
                out.println(Tsv.HASHES_HEADER)
                for ((hash, paths) in map) {
                    for (path in paths) {
                        out.print(hash)
                        out.print('\t')
                        out.println(Tsv.escape(path))
                    }
                }
            }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
            encoded = true
        } catch (e: IOException) {
            tmp.delete()
            throw e
        }
    }

    companion object {
        private val shared = mutableMapOf<String, DuplicateIndex>()

        /** One index per file per process; separate caches can drop entries. */
        @Synchronized
        fun shared(file: File): DuplicateIndex =
            shared.getOrPut(file.absolutePath) { DuplicateIndex(file) }
    }
}

/** SHA-256 of a whole file. Reads it once; null when unreadable. */
object FileHash {

    fun sha256(file: File): String? = try {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    } catch (e: Exception) {
        null
    }
}
