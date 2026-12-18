# Brief — forget decisions by type, and empty folders that still say "2 files"

Written 2026-12-14 from a user report. **Status: draft, not grilled, not
approved. To be discussed with the user before the grill runs.** Nothing is
built. Grillers read this context inlined in their prompt; neither has repo
access.

Companion to
[`2026-12-brief-scrubber-and-refresh.md`](2026-12-brief-scrubber-and-refresh.md)
(deck scrubber, X-ray refresh). Same rules: no new permission, no new
dependency, no network.

## What the user reported

1. **"Forget decisions" is all-or-nothing.** One button clears every folder's
   decisions — videos, images, documents alike. Should there be a per-type
   forget (forget all Documents decisions, forget all Images decisions…)?
2. **An emptied Audio folder still shows two files.** The user wiped the Audio
   folder clean; the deck correctly says there is nothing to review, and the
   X-ray still shows Audio with two files.

## Fact check before the grill

### 1. Forget decisions

- Settings has exactly one control: `Forget all decisions`
  (`settings/SettingsActivity.kt:79`), confirming at `:126-151` and clearing
  both stores at `:142-143` — `decisions.clear()` and `duplicates.clear()`.
- `DecisionStore` keys are `"$path|$sizeBytes|$modifiedAt"`
  (`decisions/DecisionStore.kt:173-174`). Every key starts with an absolute
  path under the media root, so a folder's decisions can be filtered by path
  prefix without touching any other store.
- `DuplicateIndex` maps `hash -> set of kept paths`
  (`decisions/DuplicateIndex.kt`). Removing a subset means dropping only paths
  under the prefix and deleting hashes left empty.
- The existing promise is explicit: forgetting touches no files and nothing
  leaves quarantine (`SettingsActivity.kt:136-139`). A per-type forget must keep
  that promise word for word, scoped to the type.
- Stale keys exist and today have no way out except the global nuke. Restore
  calls `forgetByPath` / `removePath` (`quarantine/QuarantineActivity.kt:102`,
  `:208`), but purge does not, and a folder wiped outside the app leaves its old
  keys behind. `Settings` counts those keys (`decisions.size()`), so
  "remembered" can include files that are gone. This is part of why per-type
  forget is useful, not only a convenience.

### 2. Audio shows two files while empty

- `WhatsAppScanner.total()` counts **every** regular file, including
  `.nomedia` placeholders (`WhatsAppScanner.kt:29-31`); `WhatsAppScannerTest`
  asserts a 7-byte `.nomedia` is counted in bytes and files
  (`WhatsAppScannerTest.kt:51`). That rule exists so the totals reconcile with
  `find -type f` exactly.
- `WhatsAppScanner.files()`, the deck's list, skips files named `.nomedia`
  (`WhatsAppScanner.kt:125`). So on a wiped folder the deck shows its empty
  state while the X-ray row still reports "2 files".
- Likely contents of the user's Audio folder: `.nomedia` placeholders in the
  folder and/or its `Private`/`Sent` subfolders. Confirm on the reference phone
  before building with
  `adb shell ls -la '/sdcard/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Audio'`
  (and its subfolders). If anything other than `.nomedia` is there, this brief's
  second item needs re-scoping.
- The X-ray row prints `Plurals.files(total.files)` (`XrayActivity.kt:473-478`)
  and, expanded, still offers `Review <folder>` (`:500-502`), which opens a deck
  that has nothing to show. The cache-clear dialog also quotes `target.files`
  (`:406`), but caches are cleared by `CacheCleaner` and are not the reported
  case.

## Goal

- The user can forget decisions for one content type without forgetting the
  rest, with the same no-files-touched promise.
- An X-ray folder whose only entries are placeholders reads as empty, while the
  byte totals keep reconciling with `find`.

## Non-goals

- Not per-file or per-path forget UI; the deck already undoes individual
  decisions, and forget stays a Settings lever.
- Not changing what counts as a byte or a file in `WhatsAppScanner.total()`.
- Not adding new content types or touching quarantine semantics.
- Not the Settings feedback-address line removal (state.md open work #1).

## Decisions proposed (need the user's yes)

1. **F1 — Per-type forget lives in Settings.** The existing button becomes a
   list or a dialog of reviewable types with stored counts; each type can be
   forgotten on its own, and Forget all stays. Types are the reviewable
   `MediaFolder`s: Video, Images, Documents, Audio, Voice notes, Video notes,
   GIFs, Stickers, Wallpaper, Profile photos. Caches and Other have no
   decisions.
2. **F2 — Filter both stores by media-folder path prefix.** Key prefix is
   `<mediaRoot>/<folder.dirName>/`; `DecisionStore` drops matching keys and
   `DuplicateIndex` drops matching paths, removing emptied hashes. No file is
   opened, moved or deleted.
3. **F3 — Show what is actually in the store.** Counts come from stored keys,
   not from a fresh disk scan, so they can include stale entries; if copy allows,
   mark how many no longer exist on disk. The confirm dialog names the type and
   its count.
4. **P1 — X-ray speaks about placeholders separately.** Keep the byte total
   (placeholders usually weigh 0 B) and the scanning rule unchanged. Change the
   row copy so a folder with only `.nomedia` entries does not claim "2 files":
   show it as empty with a muted placeholder note, and do not offer Review for
   a folder with zero reviewable files (or make the button state that there is
   nothing to review).
5. **P2 — No silent hiding.** If a folder contains real media plus `.nomedia`,
   the real count is shown and the placeholder note is secondary; the `find`
   reconciliation stays true.

## Work items

### F. Forget decisions by content type

Where: `settings/SettingsActivity.kt`, `decisions/DecisionStore.kt`,
`decisions/DuplicateIndex.kt`

Steps:

1. `DecisionStore.forgetUnder(prefix: String): Int` — remove keys starting with
   the prefix, rewrite once, return the count. Mirror `forgetByPath` (`:82-91`)
   for style.
2. `DuplicateIndex.removeUnder(prefix: String)` — drop paths under the prefix
   from every hash set, remove empty hashes, rewrite once.
3. Settings: replace the single button's dialog with a per-type breakdown (exact
   shape is open question 1) plus the existing Forget all. Keep the notice line
   and disabled/empty behavior.
4. Keep the confirm wording: "Every <type> file becomes reviewable again,
   including ones you kept. No file is deleted or moved. Nothing leaves
   quarantine." Plus the duplicate-badge sentence for affected types.
5. A per-type forget that matches zero keys does nothing and says so.

**Accept:**

- Forget Images: Images decisions (keep and trash) are gone; an image kept
  yesterday returns to the deck; Video/Documents decisions are untouched.
- The Images entries in `DuplicateIndex` are gone; a Video-kept copy still
  badges, and an Images-only hash is removed.
- Quarantine contents, byte totals and every media file's existence/mtime are
  unchanged; a trashed file still sits in quarantine.
- After forget, the Settings count drops by exactly the removed keys.
- Forget all still clears both stores.
- JVM tests cover both store filters, including a prefix that is a path
  substring of another folder (e.g. `Audio` vs a folder name that starts with
  it) — the match must be on a path-separator boundary.

### P. Empty folders and placeholders in the X-ray

Where: `XrayActivity.kt`, `WhatsAppScanner.kt` (only if a derived count is
added), `ui/Plurals.kt`

Steps:

1. Decide the row copy for a placeholder-only folder (open question 4). A
   placeholder count can come from a small derived field on `FolderTotal`
   (`placeholders`) or from the scanner carrying it; keep `files` and `bytes`
   as they are so existing tests and the `find` promise stand.
2. Expand state: for a folder with zero real files, replace or disable the
   `Review <folder>` button with a line saying there is nothing to review.
3. Keep the `Diagnostics` note that says the apparent size includes `.nomedia`
   placeholders (`diagnostics/Diagnostics.kt:64`).

**Accept:**

- The user's wiped Audio folder reads as empty in the X-ray, not "2 files";
  if the placeholder note is shown it names `.nomedia` plainly.
- Byte totals for every folder are identical to before the change.
- A folder with one real image and a `.nomedia` still shows the real file and
  its bytes; `Review` still works; the deck's list is unchanged.
- All existing `WhatsAppScannerTest` assertions pass unchanged.

## Open questions for the grind

1. **Settings UI shape.** A vertical list of types with counts and a Forget
   control each (needs scroll at 200 % font), or one "Forget decisions…" button
   opening a dialog with a radio list and a confirm? The Settings screen is a
   plain `LinearLayout` with no scroll today.
2. **What to do about stale keys.** Just let per-type forget clear them, or
   also mark them ("3 no longer on disk") and/or prune on purge? Pruning on purge
   changes what "remembered" counts across the app; marking is display only.
3. **Does a cross-type duplicate make per-type forget confusing?** Forgetting
   Images drops Images paths from `DuplicateIndex`; a kept Video copy still
   badges against Video. Is that obvious to a user, or does the dialog need to
   say the badge forgets only this type?
4. **Exact placeholder wording.** Candidates: `0 B · empty (2 .nomedia
   placeholders)`; `0 B · no media · 2 placeholders`; or just hide the count
   until expanded, where the placeholder explanation appears. Must read
   correctly for 0, 1 and 2, and in `Plurals`.
5. **Should a placeholder-only row still expand?** Expanding to
   Received/Sent/Private is all zeroes and a dead Review button; maybe the row
   just doesn't expand.
6. **Should placeholders count in the X-ray "files" for caches too?** Cache
   clear copies bytes; a `.nomedia` in a cache would be counted in the clear
   dialog. Same rule, check whether clearance changes.

## Documents to amend if approved

- `docs/state.md` — open work entries; Settings/Scanner structure notes if the
  scanner grows a `placeholders` field.
- `GLOSSARY.md` — only if "placeholder" becomes a domain word; today `.nomedia`
  is a scanner detail.
- No ADR: no new permission, storage boundary, or promise change; the `find`
  reconciliation promise is kept.

## Appendix — rejected, with the evidence

- **Exclude `.nomedia` from X-ray totals.** Breaks the documented "reconcile
  with `find -type f`" contract (`WhatsAppScanner.kt:29-31`) and the existing
  test (`WhatsAppScannerTest.kt:51`), and makes ChatSweep's storage numbers
  disagree with shell tools by small amounts. Presentation is the bug, not the
  count.
- **Silently hide placeholder-only folders from the X-ray.** The folder exists
  on disk and later invalidation/Other math relies on folder totals staying
  complete; hiding it hides where the bytes went when a placeholder is not zero
  bytes.
- **Forget decisions per file in the deck.** Undo already exists per card; a
  per-file forget surface would test the same store twice and add a destructive
  control next to the card.
- **Move per-type forget to the X-ray folder rows.** Tempting (the type is
  already there), but forgetting is a Settings lever and putting it beside
  Review puts a reset next to the main action. Keep the lever in Settings.
