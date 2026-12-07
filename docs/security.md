# Security notes

Last audit: 2026-12-06, two independent read-only reviews of 0.9.3 (one
attacker-minded, one data/privacy-minded). Findings below were cross-checked
against the code and the shipped APK by the maintainer. Overlapping findings
appear once.

This is not a claim that the app is secure. It is the list of what we know is
wrong and have not fixed yet.

## What holds

- The shipped APK has **no `INTERNET` permission** and no network code, no
  analytics, no accounts, and no logging of paths or filenames. The only local
  failure record is the crash note described below: class names and frames
  only, in `no_backup`, deleted after one prompt.
- Release builds are not debuggable; the debug-only exported deck and
  `--es root` override are absent from release.
- Quarantine lives in app-specific external storage; other apps cannot read it
  on API 30+, and MediaStore does not index it.
- Bitmaps are memory-only; there is no thumbnail disk cache.
- Only one user-facing special permission (All Files Access). Media3 merges
  `ACCESS_NETWORK_STATE` and `WAKE_LOCK`; neither is network access.
- No critical or high-severity remote code execution and no cross-app data read
  were found.

## Support channel (0.9.5)

- Feedback is an `ACTION_SENDTO` draft shown in a preview first. The app never
  sends; the user's mail app does.
- Diagnostics contain version, Android release/SDK, manufacturer/model, All
  Files Access state, media-folder presence, rounded folder counts and the
  quarantine total. No filenames, paths, media, per-chat data or free space.
- The crash note is one file in `filesDir/no_backup`, excluded from both backup
  rule sets. It contains device facts and a class-only stack trace; every
  exception message is dropped before writing. It is prompted once, then deleted
  on send, copy or dismiss, and overwritten by the next crash.
- Clipboard writes are user-initiated; the crash copy is marked sensitive on
  Android 13+.
- No new permission and no `<queries>` element: `startActivity` is wrapped in a
  try/catch instead of resolving the mail intent first.

## Findings

Status, 2026-12-07: 0.9.4 fixes findings 1, 2, 3, 5, 6, 7, 8, 9, 10, 11, 12,
13 and 14. Finding 4 is only partly fixed — moves now roll back, but a `.part`
left by a process kill is still hidden from the UI. Finding 15 remains. A
separate review of the undo change found an animation race that could apply a
pending keep/trash to the wrong card; it is fixed in 0.9.4. The restore-copy
mtime edge from that review remains open.

Severity is the reconciled judgement of both audits.

### High

1. **Restore overwrites whatever now occupies the original path.**
   `Quarantine.restore` renames onto the destination with no existence check,
   and its error path deletes the destination. If WhatsApp received a newer file
   under the same name during the retention window, Restore destroys it.
   *Fix:* never replace; restore beside it under a unique name or refuse. Only
   delete a destination this call created.

2. **TSV fields are unescaped.** A sender-controlled document name containing a
   tab or newline can drop a quarantine record (the bytes become un-restorable
   and are later purged) and can forge a decision or duplicate-index line.
   *Fix:* escape or length-prefix every field, round-trip on read, and surface
   unreadable entries instead of dropping them.

### Medium

3. **A failed journal write strands the only copy and crashes the deck.**
   `moveIn` moves the bytes before writing the journal, and the deck does not
   catch the I/O error.
   *Fix:* journal-first or roll the move back; catch and show an error.

4. **`.part` leftovers are invisible.** Orphan reporting filters them out and
   `purgeAll` never sees them, so they are neither reclaimable nor restorable.
   *Fix:* list incomplete moves, allow recovery, and purge them.

5. **A stale `DecisionStore` cache can resurrect a forgotten trash.** Restore
   from Quarantine while the deck is still alive, then keep/trash in the deck:
   its older snapshot is written back and the file is hidden again.
   *Fix:* one store per process, or reload-if-changed before saving.

6. **Untrusted media is parsed before the user asks.** `show()` prepares every
   audio/video card. A crafted ID3 header can make Media3 1.9.2 allocate a very
   large peek buffer and OOM the app.
   *Fix:* prepare only on tap, plus a small ID3 size guard; move to Media3 1.12
   when stable.

7. **Device-to-device transfer includes the quarantine.** The extraction rules
   exclude `root` and `file/no_backup` but not `external`, where quarantined
   media and the decision files live. `allowBackup=false` covers cloud backup,
   not every OEM transfer path.
   *Fix:* exclude the `external` domain (and be explicit about the others) in
   both transfer rule sets.

8. **`QuarantineActivity` is exported.** Any app can put the irreversible-purge
   screen in front of the user and trigger its main-thread sweep.
   *Fix:* `android:exported="false"`.

### Low

9. The FileProvider maps all of shared storage. It is unused today; remove it or
   scope it to the quarantine before adding Open.
10. The debug self-test calls `purgeAll()`, which deletes real quarantined
    files; run it against a temporary quarantine instead.
11. `getExternalFilesDir(null)` is unchecked in the deck and quarantine screens;
    it throws when external storage is unavailable.
12. Confinement is a lexical path check, and the scanner follows symlinks.
    A symlink loop is a candidate explanation for the 0.9.0 scan stall. Use
    canonical paths, skip symlinks, cap depth, and apply the same rule in
    `CacheCleaner`.
13. Video frames are decoded at full size, the bitmap cache is count-based, and
    decode threads are unbounded. Scale frames, cache by bytes, and bound the
    executor.
14. **Recents snapshot shows the last private media. Decision 2026-12-06:** do
    not use `FLAG_SECURE`; it would block user screenshots and the promo
    recording. On Android 13+ call `setRecentsScreenshotEnabled(false)` so the
    app switcher shows a blank card while screenshots and recording keep
    working. Android 11–12 keep the recents preview, because no equivalent API
    exists; screen recording of an open deck remains an accepted risk.
15. Decisions and hashes are never pruned; uninstall or clear-data destroys the
    quarantine without a warning; "delete for good" is an unlink, not a secure
    erase. Fix the copy and prune on purge/restore/clear.

## Verified only in code; needs a device check

- That a crafted ID3 document OOMs the target device's heap through `file://`.
- Whether WhatsApp preserves tabs/newlines in document filenames.
- Whether a given OEM transfers `getExternalFilesDir` during D2D.
- Whether symlinks or FIFOs can be created inside the WhatsApp media tree.
- 4K-frame memory pressure on the phone's actual heap.
- Restore-overwrite behaviour of the device's FUSE layer.

## Rules

- Run this audit again before a release that adds a new entry point, changes
  file persistence, or touches the quarantine.
- Findings are fixed in a release; a published tag is never edited.
- Do not publish exploit recipes for open findings; describe impact and fix.
