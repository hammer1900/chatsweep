package com.cleansweep.whatsapp.diagnostics

import java.util.Locale

/** One folder's rounded totals, for the feedback report. */
data class FolderFact(val label: String, val files: Int, val bytes: Long)

/**
 * Everything the user is shown before sending feedback. Deliberately contains
 * no filenames, paths, media or per-chat data.
 */
data class DiagnosticsFacts(
    val versionName: String,
    val versionCode: Long,
    val androidRelease: String,
    val sdkInt: Int,
    val manufacturer: String,
    val model: String,
    val allFilesAccess: Boolean,
    val mediaFolderFound: Boolean,
    val folders: List<FolderFact>,
    val quarantineFiles: Int,
    val quarantineBytes: Long
)

/**
 * Plain-text diagnostics. Pure Kotlin so the exact output can be unit-tested:
 * the string is pasted into public review boxes, so it must never grow a path.
 */
object Diagnostics {

    fun format(facts: DiagnosticsFacts): String = buildString {
        append("ChatSweep ").append(facts.versionName).append(" (").append(facts.versionCode).append(")")
        append(" · Android ").append(facts.androidRelease)
        append(" (").append(facts.sdkInt).append(")\n")
        append(facts.manufacturer).append(' ').append(facts.model)
        append(" · All Files Access: ")
        append(if (facts.allFilesAccess) "granted" else "not granted")
        append('\n')

        when {
            !facts.allFilesAccess ->
                append("Folder counts omitted: All Files Access is off.\n")

            !facts.mediaFolderFound ->
                append("WhatsApp media folder not found; folder counts omitted.\n")

            else -> {
                append("WhatsApp media: found\n\n")
                for (folder in facts.folders.sortedByDescending { it.bytes }) {
                    append(folder.label.padEnd(14))
                    append(count(folder.files).padStart(12))
                    append("  ")
                    append(size(folder.bytes))
                    append('\n')
                }
                append('\n')
            }
        }

        append("Quarantine: ").append(count(facts.quarantineFiles))
        append(" · ").append(size(facts.quarantineBytes)).append('\n')
        append("Apparent size, includes .nomedia placeholders.\n")
        append("No filenames, paths or media are included.\n")
        append("ChatSweep has no internet permission. Your mail app sends this ")
        append("only when you press send.")
    }

    /** Counts are exact below 1,000 and rounded above, to avoid a fingerprint. */
    fun count(n: Int): String = when {
        n == 1 -> "1 file"
        n < 1000 -> "$n files"
        else -> String.format(Locale.US, "~%.1fk files", n / 1000.0)
    }

    fun size(bytes: Long): String = when {
        bytes >= 1L shl 30 -> String.format(Locale.US, "~%.1f GB", bytes / 1073741824.0)
        bytes >= 1L shl 20 -> String.format(Locale.US, "~%.0f MB", bytes / 1048576.0)
        bytes >= 1L shl 10 -> String.format(Locale.US, "~%.0f KB", bytes / 1024.0)
        else -> "$bytes B"
    }
}
