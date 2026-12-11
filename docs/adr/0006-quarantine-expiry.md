# 0006 — Quarantine expires automatically after three days

## Context

0.9.x promised a 24-hour undo window, but the purge only ran when the user
opened the Quarantine screen. Trashing files therefore freed nothing until a
second visit, and the on-screen promise described a window that only closed if
you went and looked at it.

The 0.9.2 deck has no explicit ending either: you either decide every card or
press Back, which closes the screen without saying what the visit did.

## Decision

A trashed file stays restorable for three days (72 h). Expiry is enforced by a
sweep at app process start and on every foreground entry (any Activity resume,
throttled to once per 30 s), plus when the Quarantine screen opens; entries
older than the window are deleted then. There is no scheduler: WorkManager's
manifest brings four normal permissions into the merged manifest (including
`RECEIVE_BOOT_COMPLETED`), and the app asks for one permission of its own.

The foreground sweep is what keeps "deleted the next time you open or return to
ChatSweep" true on a warm process. Before 0.9.6 only a cold start swept, so an
app kept in memory could be opened daily and never purge; a X-ray-only hook
left the same gap when recents resumed the deck.

The UI says "purged three days after trashing — the next time ChatSweep opens
after that", because the next launch is the real trigger. It never claims
exact-hour deletion.

## Consequences

- The undo promise is longer and safer than before.
- "The purge is the only irreversible action" becomes "the only irreversible
  action on media". Quarantine expiry is the delayed consequence of a trash the
  user already made; the X-ray cache clear is irreversible too, but it only
  touches regenerable cache.
- Journal mutations are serialised process-wide: the launch sweep, the
  Quarantine screen and the deck write the same read-modify-write journal.
- A failed delete keeps its journal entry, so a later sweep retries instead of
  leaking bytes nothing will ever claim.
- Quarantine restore forgets the file's trash decision by path, because the
  journal does not store the modified time the decision key needs.
