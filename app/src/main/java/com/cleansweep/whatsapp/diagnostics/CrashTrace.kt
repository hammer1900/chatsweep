package com.cleansweep.whatsapp.diagnostics

/**
 * Turns a Java stack trace into class names and frames only.
 *
 * Exception messages are dropped by construction: ChatSweep's own messages
 * embed media filenames, and a regex must never be the thing standing between
 * a private filename and a support email.
 */
object CrashTrace {

    fun classOnly(trace: String): String {
        val out = StringBuilder()
        for (raw in trace.lineSequence()) {
            val line = raw.trimEnd()
            val trimmed = line.trimStart()
            when {
                trimmed.startsWith("at ") -> out.appendLine(trimmed)

                trimmed.startsWith("Caused by:") || trimmed.startsWith("Suppressed:") -> {
                    val head = trimmed.substringBefore(':')
                    val rest = trimmed.substringAfter(':').trim()
                    out.appendLine("$head: ${rest.substringBefore(':').trim()}")
                }

                trimmed.startsWith("java.") || trimmed.startsWith("android.") ||
                    trimmed.startsWith("com.") || trimmed.startsWith("kotlin.") ||
                    trimmed.startsWith("dalvik.") ->
                    out.appendLine(trimmed.substringBefore(':'))

                else -> Unit
            }
            if (out.length > MAX_CHARS) break
        }
        return out.toString()
    }

    private const val MAX_CHARS = 8_000
}
