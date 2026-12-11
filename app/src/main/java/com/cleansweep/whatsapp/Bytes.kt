package com.cleansweep.whatsapp

import java.util.Locale

/**
 * One size label for the whole app.
 *
 * Decimal units (1000), the same base Android Settings and the Play Store use,
 * so the same media does not read 5.02 GB here and 5.39 GB there. Display only:
 * never feed the result back into scan, storage or decision logic.
 *
 * Decimals are adaptive: three significant-ish digits, trailing zeros trimmed,
 * so 5.39 GB, 1.6 MB and 318 MB all read naturally. A value that rounds up to
 * 1000 of a unit is promoted instead of printed ("1 MB", never "1000 KB").
 *
 * [formatCoarse] is for diagnostics: same units, but rounded to ~2 significant
 * figures on purpose, so a feedback draft is not a storage fingerprint.
 */
object Bytes {

    private val UNITS = listOf("B", "KB", "MB", "GB", "TB")

    fun format(bytes: Long): String = render(bytes, approx = false, coarse = false)

    fun formatCoarse(bytes: Long): String = render(bytes, approx = true, coarse = true)

    private fun render(bytes: Long, approx: Boolean, coarse: Boolean): String {
        val safe = bytes.coerceAtLeast(0)
        val prefix = if (approx) "~" else ""

        if (safe < 1000) return "$prefix$safe B"

        var index = 0
        var value = safe.toDouble()
        while (value >= 1000.0 && index < UNITS.lastIndex) {
            value /= 1000.0
            index++
        }

        var text = trimmed(value, decimals(value, index, coarse))

        // Rounding can reach 1000 of a unit; step up rather than print "1000 KB".
        if (text.toDouble() >= 1000.0 && index < UNITS.lastIndex) {
            value /= 1000.0
            index++
            text = trimmed(value, decimals(value, index, coarse))
        }

        return "$prefix$text ${UNITS[index]}"
    }

    private fun decimals(value: Double, unit: Int, coarse: Boolean): Int {
        if (coarse) return if (unit >= 3) 1 else 0
        return when {
            value >= 100.0 -> 0
            value >= 10.0 -> 1
            else -> 2
        }
    }

    /** Fixed decimals, then drop trailing zeros: 1.60 -> 1.6, 318.0 -> 318. */
    private fun trimmed(value: Double, decimals: Int): String {
        val fixed = String.format(Locale.US, "%.${decimals}f", value)
        if (decimals == 0) return fixed
        return fixed.trimEnd('0').trimEnd('.')
    }
}
