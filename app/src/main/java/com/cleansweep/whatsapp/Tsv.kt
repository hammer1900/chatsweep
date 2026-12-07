package com.cleansweep.whatsapp

/**
 * Field encoding for the plain-TSV stores.
 *
 * Android filenames may contain tabs, newlines and backslashes, and WhatsApp
 * preserves sender-chosen document names. Writing those raw lets one filename
 * split or forge a record. Escape them instead; readers without the version
 * header still parse the old raw format.
 */
object Tsv {

    const val JOURNAL_HEADER = "#chatsweep-journal-v2"
    const val DECISIONS_HEADER = "#chatsweep-decisions-v2"
    const val HASHES_HEADER = "#chatsweep-hashes-v2"

    fun escape(value: String): String = buildString(value.length) {
        for (c in value) {
            when (c) {
                '\\' -> append("\\\\")
                '\t' -> append("\\t")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(c)
            }
        }
    }

    fun unescape(value: String): String = buildString(value.length) {
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '\\' && i + 1 < value.length) {
                when (value[i + 1]) {
                    't' -> append('\t')
                    'n' -> append('\n')
                    'r' -> append('\r')
                    '\\' -> append('\\')
                    else -> append(c)
                }
                i += 2
            } else {
                append(c)
                i++
            }
        }
    }
}
