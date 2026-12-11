package com.cleansweep.whatsapp.ui

/**
 * Counted nouns in one place. Android's plurals resources would be the long-term
 * answer, but the strings are still in Kotlin; this at least stops one screen
 * saying "1 files" while another says "1 file".
 */
object Plurals {

    fun files(n: Int): String = "${n.coerceAtLeast(0)} " + if (n == 1) "file" else "files"

    fun days(n: Long): String = "${n.coerceAtLeast(0)} " + if (n == 1L) "day" else "days"

    fun decisions(n: Int): String =
        "${n.coerceAtLeast(0)} " + if (n == 1) "decision" else "decisions"

    fun copies(n: Int): String = "${n.coerceAtLeast(0)} " + if (n == 1) "copy" else "copies"
}
