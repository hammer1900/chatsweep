package com.cleansweep.whatsapp.decisions

import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * Remembers the content hash of every file the user kept, so the deck can say
 * "this is an identical copy of something you already kept".
 *
 * Only keeps are recorded. Comparing against everything on the device would
 * suggest trashing files the user never approved.
 */
class DuplicateIndex(private val file: File) {

    private var map: MutableMap<String, String>? = null

    @Synchronized
    fun isEmpty(): Boolean = load().isEmpty()

    @Synchronized
    fun pathFor(hash: String): String? = load()[hash]

    @Synchronized
    fun add(hash: String, path: String) {
        val loaded = load()
        if (loaded.containsKey(hash)) return
        loaded[hash] = path

        file.parentFile?.mkdirs()
        try {
            file.appendText("$hash\t$path\n", Charsets.UTF_8)
        } catch (e: IOException) {
            // Losing an index entry only costs a missed badge, never data.
        }
    }

    @Synchronized
    fun clear() {
        map = mutableMapOf()
        file.delete()
    }

    @Synchronized
    private fun load(): MutableMap<String, String> {
        cache()?.let { return it }

        val loaded = mutableMapOf<String, String>()
        if (file.isFile) {
            file.forEachLine(Charsets.UTF_8) { line ->
                if (line.isBlank()) return@forEachLine
                val tab = line.indexOf('\t')
                if (tab <= 0) return@forEachLine
                loaded[line.substring(0, tab)] = line.substring(tab + 1)
            }
        }
        map = loaded
        return loaded
    }

    private fun cache(): MutableMap<String, String>? = map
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
