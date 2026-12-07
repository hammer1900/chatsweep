package com.cleansweep.whatsapp.diagnostics

import java.io.File

data class CrashReport(val timestamp: Long, val text: String)

/**
 * The one local crash note. It lives in filesDir/no_backup, which both backup
 * rule sets exclude, is overwritten by the next crash, and is deleted as soon
 * as the user sends, copies or dismisses it.
 *
 * File logic only: the caller supplies facts and a class-only trace, so this is
 * JVM-testable.
 */
object CrashNote {

    private const val HEADER = "#chatsweep-crash-v1"
    private const val NAME = "last-crash.txt"
    private const val MAX_CHARS = 8_000

    fun write(dir: File, timestamp: Long, facts: String, trace: String): Boolean =
        runCatching {
            dir.mkdirs()
            val body = buildString {
                appendLine(HEADER)
                appendLine(timestamp)
                appendLine(facts)
                appendLine()
                append(trace.take(MAX_CHARS))
            }
            val file = File(dir, NAME)
            val tmp = File(dir, "$NAME.tmp")
            tmp.writeText(body, Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
            true
        }.getOrDefault(false)

    fun read(dir: File): CrashReport? {
        val file = File(dir, NAME)
        if (!file.isFile) return null
        return runCatching {
            val lines = file.readLines(Charsets.UTF_8)
            if (lines.size < 3 || lines[0] != HEADER) return null
            val timestamp = lines[1].toLongOrNull() ?: return null
            CrashReport(timestamp, lines.drop(2).joinToString("\n").take(MAX_CHARS))
        }.getOrNull()
    }

    fun clear(dir: File) {
        File(dir, NAME).delete()
    }
}
