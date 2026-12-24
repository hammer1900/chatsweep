package com.cleansweep.whatsapp

import android.content.Context

/** Persisted state of the one-time star-repo nudge. */
data class RepoNudgeState(
    val firstSeen: Long,
    val nextAt: Long,
    val done: Boolean
)

/**
 * Pure rules for the star-repo nudge: first eligible 24 h after first seen,
 * "Later" snoozes 30 days, and it keeps looping until the user stars the repo
 * or says "Don't ask again". Epoch millis only, no calendar math.
 */
object RepoNudge {
    const val FIRST_DELAY_MS = 24L * 60 * 60 * 1000
    const val SNOOZE_MS = 30L * 24 * 60 * 60 * 1000
    const val MAX_FUTURE_MS = 31L * 24 * 60 * 60 * 1000
    const val REPO_URL = "https://github.com/hammer1900/chatsweep"

    /** A clock that went backwards rebases first-seen; a wild future date is capped. */
    fun normalize(state: RepoNudgeState, now: Long): RepoNudgeState {
        var s = state
        if (s.firstSeen > now) s = s.copy(firstSeen = now)
        if (s.nextAt > now + MAX_FUTURE_MS) s = s.copy(nextAt = now + SNOOZE_MS)
        return s
    }

    fun eligible(state: RepoNudgeState, now: Long): Boolean {
        if (state.done) return false
        val s = normalize(state, now)
        return now >= s.firstSeen + FIRST_DELAY_MS && now >= s.nextAt
    }

    /** Save the snooze at show time, so killing the app cannot re-show it. */
    fun shown(state: RepoNudgeState, now: Long): RepoNudgeState =
        normalize(state, now).copy(nextAt = now + SNOOZE_MS)

    fun later(state: RepoNudgeState, now: Long): RepoNudgeState =
        normalize(state, now).copy(nextAt = now + SNOOZE_MS)

    fun finished(state: RepoNudgeState, now: Long): RepoNudgeState =
        normalize(state, now).copy(done = true)
}

/** SharedPreferences wrapper for [RepoNudgeState]. */
object RepoNudgeStore {
    private const val PREFS = "nudge"
    private const val FIRST_SEEN = "first_seen"
    private const val NEXT_AT = "next_at"
    private const val DONE = "done"

    fun load(context: Context, now: Long): RepoNudgeState {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val first = prefs.getLong(FIRST_SEEN, 0L)
        if (first == 0L) {
            val fresh = RepoNudgeState(now, 0L, false)
            save(context, fresh)
            return fresh
        }
        val raw = RepoNudgeState(first, prefs.getLong(NEXT_AT, 0L), prefs.getBoolean(DONE, false))
        val normalized = RepoNudge.normalize(raw, now)
        if (normalized != raw) save(context, normalized)
        return normalized
    }

    fun save(context: Context, state: RepoNudgeState) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(FIRST_SEEN, state.firstSeen)
            .putLong(NEXT_AT, state.nextAt)
            .putBoolean(DONE, state.done)
            .commit()
    }

    /** Persist the 30-day snooze before the dialog is shown. */
    fun markShown(context: Context, state: RepoNudgeState, now: Long): RepoNudgeState {
        val next = RepoNudge.shown(state, now)
        save(context, next)
        return next
    }
}
