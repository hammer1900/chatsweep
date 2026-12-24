package com.cleansweep.whatsapp

import android.content.Context

/**
 * X-ray totals refresh policy (0.9.8): rescan on cold start, explicit rescan,
 * a dirty flag set by deck/quarantine work, or when the last scan is older than
 * [MAX_AGE_MS]. The age cap sees media WhatsApp received while the app was away.
 */
object ScanState {
    private const val PREFS = "scan"
    private const val DIRTY = "dirty"
    private const val LAST_SCAN = "last_scan"

    const val MAX_AGE_MS = 10L * 60 * 1000

    fun markDirty(context: Context) {
        prefs(context).edit().putBoolean(DIRTY, true).apply()
    }

    fun isDirty(context: Context): Boolean = prefs(context).getBoolean(DIRTY, false)

    fun lastScan(context: Context): Long = prefs(context).getLong(LAST_SCAN, 0L)

    fun recordScan(context: Context, now: Long) {
        prefs(context).edit()
            .putBoolean(DIRTY, false)
            .putLong(LAST_SCAN, now)
            .commit()
    }

    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
