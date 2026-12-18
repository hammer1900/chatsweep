# Brief — video scrubber clearance, and X-ray totals after a purge

Written 2026-12-14 from a user report. Two small items: one deck layout change,
one X-ray refresh change. **Status: draft, not grilled, not approved.** Nothing
is built. Grillers read this file's context inlined in their prompt; both have
no repo access.

This is not the 0.9.7 session flow. These two can ride in 0.9.7 or ship earlier
if the user wants them sooner; no version number is claimed here.

## What the user reported

1. **The video scrubber is too close to the dock.** In the deck, on a video
   card, the `SeekBar` sits directly above Trash / Undo / Keep. "I have to be
   very careful tapping that video bar." The ask: put the scrubber where the
   thin progress bar is instead.
2. **Deleting in quarantine does not change the home numbers.** "I hit delete,
   go back to the home screen, nothing changed; then I hit rescan and the
   numbers changed." The ask: show some progress on the delete and hide the
   scan inside it, so the numbers are already fresh when the user returns.

## Fact check before the grill

Item 2's symptom is real, its diagnosis is not, and this changes the shape of
the fix:

- The X-ray counts **only** the WhatsApp media tree
  (`WhatsAppScanner` walks `mediaRoot`). Nothing else.
- The quarantine lives in `getExternalFilesDir(null)/quarantine`
  (`DeckActivity.kt:189-194`, `QuarantineActivity.kt:52-57`), i.e.
  `Android/data/<pkg>/files/quarantine`. The scanner never walks it.
- Therefore **purging the quarantine cannot change any X-ray number**, and a
  rescan straight after a purge shows the same totals.
- What the user actually sees on that rescan is the drop caused by the **trash
  moves from the earlier deck session** (`animateOut` → quarantine), which the
  X-ray never re-read. A second, smaller contributor: WhatsApp itself creates
  and deletes files in that tree while the app is backgrounded, so two rescans
  can disagree with no action of the user's.

So there are two independent defects to consider:

- **A (deck):** a control sits where a drag lands on a destructive control.
- **B (X-ray):** the screen shows a cached total and calls it current. It only
  re-scans when `refresh` changes — the `rescan` link, the error retry, or a
  cache clear (`XrayActivity.kt:171,205-225,353-361`). Returning to the screen
  from the deck or from quarantine re-reads the *permission* only
  (`permissionEpoch`, `XrayActivity.kt:200-203`), not the disk.

## Goal

- A scrub gesture that starts on the timeline never ends on a dock button, and
  the timeline is no harder to grab than it is today.
- When the X-ray is on screen, the numbers on it are the numbers on disk — or
  the screen says it is re-counting them.
- No new permission, no new dependency, no network, no change to what is
  counted or how it is formatted.

## Non-goals

- Not the queue bar move itself (state.md open work #2). A depends on it but
  does not absorb it.
- Not the drag-feedback glow (open work #5), not the deck queue modes.
- Not "freed space" accounting in the X-ray. The quarantine's own receipt
  (`Freed X.`, 0.9.6) stays the only freed-bytes claim.

## Decisions proposed (need the user's yes)

1. **A1 — Move the scrubber out of the dock's shadow.** Put the `SeekBar` in
   the vertical slot the queue bar occupies today (`DeckActivity.kt:348-371`),
   i.e. between the caption and the `playerMessage` line, and leave the dock as
   it is. The queue bar vacates that slot when open work #2 moves it under the
   header, so both should land in the same release or A needs a temporary
   second slot.
2. **A2 — Height buys clearance, not just position.** Keep the drawn track
   slim (the Material style can stay), but give the `SeekBar` a ~40 dp tappable
   box via `minimumHeight` (or a padded wrapper), so the grab area is a band
   rather than a hairline. The deck root is a plain vertical `LinearLayout`
   whose card holds `weight = 1f` (`DeckActivity.kt:273-276`), so added height
   comes out of the media, not out of the dock.
3. **A3 — The time readout travels with the scrubber.** `--:-- / --:--` moves
   onto the scrubber's row (right side, as today) instead of staying in a
   `transport` row under it. One row freed, one row added; net height unchanged
   before A2.
4. **B1 — Refresh on resume, honestly.** The X-ray re-counts when it becomes
   the visible screen, showing a quiet "refreshing…" state that **keeps the old
   numbers on screen** until the new ones land (no flash to a loading block).
   The totals update in place.
5. **B2 — Do not fake progress over the scan.** The purge keeps a real,
   short progress state and its real `Freed X.` receipt. Hiding a WhatsApp-tree
   scan inside a "Deleting…" bar is rejected: the scan is of a different tree,
   costs real I/O, and on a large tree turns a 40 ms delete into an
   unexplained multi-second wait under a false label.

## Work items

### A. Deck — scrubber clearance

Where: `app/src/main/java/com/cleansweep/whatsapp/deck/DeckActivity.kt`

- The `transport` row is built at `:381-407`: `seekBar` (weight 1) plus
  `timeText`, `padding(0, 4, 0, 4)`.
- The dock follows immediately at `:409`; no separator, no margin.
- `positionBar` (`:348-371`) is 4 dp tall with 10 dp top and 12 dp bottom
  margins, so the slot is 26 dp. It is visible only while a card is showing
  (`:664`) and hidden in the empty and no-access states (`:692`, `:723`).
- `seekBar.progress` is driven by `updateTransport()` (`:1325-1333`), which
  already skips updates while `seekBar.isPressed` — the finger wins over the
  ticker. Keep that.
- Playable cards are `VIDEO` and `AUDIO`; `transport` visibility is toggled at
  `:677`, `:694` and `:725`.

Steps:

1. Detach `seekBar` and `timeText` from `transport`; add the scrubber where
   `positionBar` was, in a row that owns both, with `timeText` as today.
2. Delete the now-empty `transport` row and its visibility toggles; the new row
   inherits them (it is the thing that is `VISIBLE`/`GONE` per card kind).
3. `seekBar.minimumHeight = dp(40)`; confirm the thumb is still centred and the
   row does not clip at 200 % font scale (`timeText` is 11 sp monospace).
4. If open work #2 has **not** landed, the queue bar keeps its slot and the
   scrubber goes above it instead — decide at build time, do not ship two
   stacked progress-looking bars with no explanation.

**Accept:**

- On a video card, a vertical swipe that begins anywhere on the scrubber's row
  40 dp and above does not reach the dock; a deliberate tap on Trash still
  works.
- Seek, pause, resume, and card advance still work; scrubbing while the ticker
  runs does not fight the finger.
- The empty state, the no-access state and an image card show no scrubber, no
  time text and no dock gap.
- At 200 % font scale on the reference phone, nothing clips and the card keeps
  a usable height (short screen check at 320 dp width).

Files: `deck/DeckActivity.kt` only. No strings (the readout is generated by
`clock()`), so the i18n debt is not increased — unless a `contentDescription`
is added, see below.

### B. X-ray — totals that match the disk

Where: `app/src/main/java/com/cleansweep/whatsapp/XrayActivity.kt`

- `onResume` bumps `permissionEpoch` (`:89-92`); a `LaunchedEffect` on it
  re-reads the grant (`:200-203`). That is the only thing resume does.
- The scan is a single `LaunchedEffect(granted, refresh, onboardingDone)`
  (`:205-225`) on `Dispatchers.IO`, with no cancellation checks inside
  `WhatsAppScanner.scanAll()`.
- `totals` stays in `remember`, so it survives a stop/resume but not process
  death (a cold start always rescans).

Steps:

1. Add a `resumeEpoch` state bumped in `onResume`, and key the scan effect on
   it as well (fold it in rather than adding a second effect, so a resume during
   a running scan cancels and restarts cleanly).
2. While a resume scan is in flight **with totals already present**, render the
   old numbers plus a small "refreshing…" marker; reserve the full
   `Scanning…`/loading block for the case where there is nothing to show.
3. Keep the manual `rescan` link and its disabled-while-scanning state
   (`:353-361`) as the escape hatch.
4. Decide the dirty gate (see open questions): if it is used, it must be set by
   the deck's trash/undo and by the quarantine's purge/restore, and it must be a
   process-scoped object or a tiny persisted counter, not an intent extra.

**Accept:**

- Trash two files in the deck, go back: the totals change without tapping
  `rescan`.
- Purge the quarantine, go back: the totals do **not** move (they cannot), and
  the screen does not flicker or claim a change.
- Open Settings, toggle All Files Access off, return: the permission gate
  appears, and no scan runs on a revoked grant (the existing guard at `:209`
  still holds).
- Rotate while a resume scan runs: one scan, not two.
- A scan that never returns leaves the old numbers readable, not a permanent
  spinner.

Files: `XrayActivity.kt`; possibly one small shared "totals are stale" holder
next to `ChatSweepApp` if the dirty gate is chosen.

## Open questions for the grind

1. **Every resume, or only after something changed?** Every resume is simple and
   always honest, at the cost of a full tree walk each time the screen returns
   (hundreds of ms on a small tree, seconds on a large one). The dirty-flag
   variant is cheaper but adds a cross-activity signal and can be wrong if
   WhatsApp changed the tree on its own. Recommendation: every resume, measure
   first on the reference phone.
2. **Does resume fire too often?** Opening Settings, the quarantine, or the
   permission dialog all come back through it, so a burst of returns means a
   burst of scans. Is a 2–3 s throttle acceptable, or does that reintroduce
   staleness?
3. **The 0.9.0 stall.** One first-launch scan hung at "Scanning…" with 0 % CPU
   and never reproduced (state.md, open work #10). Automatic resume scans widen
   that exposure: a hung scan would now be reachable from every return. Ship the
   timeout with B, or accept the risk for one release?
4. **A1 vs open work #2 ordering.** Two releases with a temporary stacked bar,
   or wait and land both together?
5. **Should the scrubber get a `contentDescription`?** Today it has none;
   TalkBack reads a bare progress value. Adding a hardcoded English string works
   against the i18n gate (state.md, open work #9).
6. **Is 40 dp the right touch height?** Material asks for 48 dp. In this row
   48 dp starts to crowd the dock again on a short screen. 40 dp is the
   proposal; the alternative is 48 dp with the dock's 12 dp gap removed from
   somewhere else.

## Documents to amend if this is approved

- `docs/state.md` — open work #2's "the video scrubber does not move" sentence,
  #3 and #4 close out, #10's relation to B.
- `GLOSSARY.md` — only if "refreshing" or a new on-screen state word is
  introduced; "rescan" currently is the user word.
- No ADR: no new promise, permission or storage boundary.

## Appendix — rejected, with the evidence

- **Fake delete progress covering a scan.** The scan walks a different tree than
  the one the purge empties; a purge frees zero WhatsApp bytes. A bar labelled
  "Deleting" that is really counting files is a lie the first large tree exposes.
- **Subtract the purged bytes from the X-ray total locally.** Wrong twice: the
  purge removes nothing the X-ray counted, and the tree changes on its own.
- **Make `rescan` louder instead** (banner: "totals may be stale"). Hides the
  problem rather than fixing it, and still asks the user to do the work.
