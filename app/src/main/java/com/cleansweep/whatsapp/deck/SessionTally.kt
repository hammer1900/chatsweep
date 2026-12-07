package com.cleansweep.whatsapp.deck

/**
 * What one visit to the deck accomplished.
 *
 * Kept separately from [com.cleansweep.whatsapp.decisions.DecisionStore] because
 * the store holds every decision ever made, while this counts only what happened
 * since the deck opened. Bytes are the sizes actually moved, so undoing a trash
 * takes them back out instead of leaving the scoreboard flattering.
 */
class SessionTally {

    var keptCount: Int = 0
        private set
    var keptBytes: Long = 0
        private set
    var trashedCount: Int = 0
        private set
    var trashedBytes: Long = 0
        private set
    var duplicateCount: Int = 0
        private set

    val decidedCount: Int get() = keptCount + trashedCount
    val isEmpty: Boolean get() = decidedCount == 0

    fun keep(bytes: Long) {
        keptCount++
        keptBytes += bytes.coerceAtLeast(0)
    }

    fun trash(bytes: Long) {
        trashedCount++
        trashedBytes += bytes.coerceAtLeast(0)
    }

    /** A restored file is not trashed as far as this session is concerned. */
    fun undoTrash(bytes: Long) {
        if (trashedCount == 0) return
        trashedCount--
        trashedBytes = (trashedBytes - bytes).coerceAtLeast(0)
    }

    /** A keep taken back is not kept as far as this session is concerned. */
    fun undoKeep(bytes: Long) {
        if (keptCount == 0) return
        keptCount--
        keptBytes = (keptBytes - bytes).coerceAtLeast(0)
    }

    /** A trashed file that the duplicate badge identified. */
    fun duplicateTrash() {
        duplicateCount++
    }

    fun undoDuplicateTrash() {
        if (duplicateCount > 0) duplicateCount--
    }
}
