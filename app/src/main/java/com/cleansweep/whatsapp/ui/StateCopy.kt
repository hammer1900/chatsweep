package com.cleansweep.whatsapp.ui

/**
 * The five states the two scanning screens can be in, with one set of strings.
 *
 * The deck and the X-ray render them differently, but they must not disagree:
 * a false "caught up" and a permission refusal that reads like an empty folder
 * are the same bug seen from two screens.
 */
object StateCopy {

    const val LOADING = "Scanning…"

    const val PERMISSION =
        "All Files Access is off. ChatSweep can't read WhatsApp media without it."

    const val ERROR = "Could not read the media folder. Nothing was changed."

    const val NOT_FOUND = "No WhatsApp media found on this device."

    const val EMPTY = "Caught up. Nothing to review."

    fun emptyWithOther(bytes: String): String =
        "Nothing to review. $bytes are in folders ChatSweep doesn't review."
}
