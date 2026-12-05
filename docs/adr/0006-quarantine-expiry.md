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
sweep at app process start, and again when the Quarantine screen opens; entries
older than the window are deleted then. There is no scheduler: WorkManager's
manifest brings four normal permissions into the merged manifest (including
`RECEIVE_BOOT_COMPLETED`), and the app asks for one permission of its own.

The UI says "purged three days after trashing — the next time ChatSweep opens
after that", because the next launch is the real trigger. It never claims
exact-hour deletion.

## Consequences

- The undo promise is longer and safer than before.
- "The purge is the only irreversible action" becomes "the only irreversible
  action the user starts". Quarantine expiry is the delayed consequence of a
  trash the user already made.
- Journal mutations are serialised process-wide: the launch sweep, the
  Quarantine screen and the deck write the same read-modify-write journal.
- A failed delete keeps its journal entry, so a later sweep retries instead of
  leaking bytes nothing will ever claim.
- Quarantine restore forgets the file's trash decision by path, because the
  journal does not store the modified time the decision key needs.
