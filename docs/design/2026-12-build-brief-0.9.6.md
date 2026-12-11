# Build brief — 0.9.6 "the look"

Written 2026-12-11. Turns [`2026-12-review.md`](2026-12-review.md) and items
1–12 of [`../state.md`](../state.md) into a spec. Both grills ran against the
first draft on 2026-12-11; their accepted findings are integrated here and the
rejected ones are in the appendix with the evidence that overruled them.

## Goal

One release that makes the existing loop legible: tokens, first run, deck
hierarchy, summary receipt, quarantine list, plurals/TalkBack/insets, honest
totals and honest units. No new feature, no new permission, no new dependency,
no network, dark only. The Views + Media3 deck stays; the X-ray stays Compose.

**Version:** `versionCode` 8 → 9, `versionName` "0.9.5" → "0.9.6"
(`app/build.gradle.kts:46-47`).

## Decisions

1. **Restore — Option A.** A restored file forgets its trash decision and
   returns to **New**. Copy: "Restored. It is back in New." A restored file is
   never called *kept*, no lease is resurrected, and restore is allowed until
   the bytes are actually purged. The deck's Undo of a trash lands the file
   back in New too. Persisting the prior decision is deferred (journal format).
2. **Cache clear — Option A.** Clearing Link previews / Statuses stays a
   confirmed, irreversible action and does not go through quarantine. The
   promise changes to: *purge is the only irreversible action on media; cache
   clear is irreversible but only touches regenerable cache.* Both
   confirmations carry the amended words (items 2, 5, 7).
3. **Units — decimal (1000).** KB/MB/GB like Android Settings. Display only: no
   scan, storage, hash or decision logic changes; counts unaffected. Sum raw
   bytes, then format once per number.
4. **"Other" is a synthetic row that always sits last.** Known folders rank by
   size; Other is not reviewable, has no clear action, and shows no
   received/sent/private split — total only. Leading the ranking with it read
   like a bug (user decision, 2026-12-11; overrides the domain grill's "rank it too").
5. **First run** shows "How it works" once per install, including upgrades from
   0.9.5, and always from Settings. The All Files Access gate waits behind it.
6. **`Delete for good` is the user-facing phrase** for a purge; "purge" stays
   the code and domain word. `GLOSSARY.md` is amended in this change, not after.
7. **Expiry runs on every foreground entry**, not only at process start: the
   `ChatSweepApp` sweep runs at start and on any Activity resume (throttled to
   30 s). "Deleted the next time you open or return to ChatSweep" then stays
   true even when recents resumes the deck. ADR 0006 is amended to match.

## Work items

Numbering follows `docs/state.md` § "0.9.6 — the look".

### 1. Tokens

- Add `DANGER_TEXT = "#FF8A80"` to `ui/ViewStyle.kt` and
  `DangerText = Color(0xFFFF8A80)` to `Palette`; `Kind.DANGER_OUTLINE` uses the
  constant instead of its inline literal. `DANGER` fill stays `#B3261E`.
- Muted `#A7B0AC`; neutral outline `#3A4245`. Do not adopt `#6F7975` (4.2:1).
- The `TRASH` / `KEEP` stamps keep `#FF5252` / `#69F0AE`; they are stamps, not
  controls.
- Check the new pair on `#0F1113` and `#171A1C` at 15 sp: `#FF8A80` must stay
  above 4.5:1 on both.

**Accept:** no colour literal in a screen that is not a `ViewStyle` / `Palette`
constant or the two stamps.

### 2. First run / "How it works"

- New `settings/HowItWorksActivity.kt`: plain Views, `ChatSweep.Window`,
  `exported="false"`, **fully qualified** in the manifest.
- Four gates, in order: scan → deck → keep/trash → the amended
  irreversibility line. Then: "A keep is a lease: not asked again for 90
  days."; "A trashed file goes to quarantine for 3 days. After that it is
  deleted for good the next time you open or return to ChatSweep."; "No
  internet permission. No
  accounts." **Do not** add "No data leaves the phone": Open-with hands files
  to other apps and feedback leaves by mail (ADR 0007); the claim is false.
- One primary "Start". Back and Start both count as seen.
- Pref: dedicated file `onboarding`, key `seen_how_v1`, written with
  `commit()` in `onPause` and `finish` so process death cannot replay it.
- `XrayActivity` launches it with an `ActivityResult` when `savedInstanceState
  == null` and the flag is unset, and **holds the scan and the permission gate
  until it returns**. Settings launches it unconditionally.

**Accept:** cold install → How it works → Start → X-ray; second cold start
shows no onboarding; Settings reopens it; revoking and re-granting access
never stacks a second onboarding.

### 3. Deck layout

`deck/DeckActivity.kt` (`onCreate`, `show()`, `updateFooter`).

- **Header:** small breadcrumb `Video · received` left, `3 / 41` right, 12 sp
  muted. Size and date move out.
- **Caption under the card:** size at 26 sp bold `TEXT` (the focal point), then
  date + section at 12 sp muted.
- **Position bar** (4 dp, under the caption): position in the **current pile**,
  `(index + 1) / pile size`, track `SURFACE_VARIANT`, fill `PRIMARY`. Hidden
  when the pile is empty; fill coerced to 0..1; never divides by zero.
- **Dock 2:1:2** (Trash, Undo, Keep); `weight()` gains a weight argument; 8 dp
  gaps and 48 dp min height stay.
- **Dock (Qwen Option A, applied 2026-12-11):** equal thirds (1:1:1), 16 dp
  side margins, 64 dp row (84 dp at font scale >= 1.5), 24 dp radius. Undo is
  two lines — `Undo` at 15 sp plus the count at 12 sp muted underneath, hidden
  at zero — because `Undo · n` wraps and a corner badge collides. Trash keeps
  the 1.5 dp danger outline, Keep the mint fill, Undo a softer 1 dp muted
  stroke. The count stays in `contentDescription` as well.
- `Done` lives in the header row and the position (`3 / 41`) in the caption;
  at 200 % the tabs row otherwise pushes `Done` off the right edge.
- **Footer:** only `"<bytes> reclaimable in quarantine"` — the whole
  quarantine, which is what a purge would free. The summary uses "this
  session" instead; one word, two scopes is the bug this fixes.
- **Remove the permanent gesture hint** under the footer
  (`"drag: left trash · right keep · tap: play/pause"`); 0.9.5 has one. The
  stamps still teach the gesture while dragging. Do not replace it.

**Accept:** at 360 dp the dock does not wrap; a true count of 128 fits under
`Undo` at 200% font; the size is
the brightest text under the card; an empty pile hides the bar.

### 4. Session summary as a receipt

`showSummary()`, `summaryLine()`. Entry point stays the existing Done button /
"See session summary" after the last card.

- **Hero:** `size(tally.trashedBytes)` at 36 sp, label "reclaimable this
  session". Zero trashed → hero `0 B` and the kept-only note.
- **Bar:** track = decided bytes (kept + trashed), fill = trashed only,
  `PRIMARY`; caption `"<decided> decided this session · <trashed>
  reclaimable"`. Hide the bar and the "Restorable" line when nothing was
  trashed. Fill clamped to the track.
- **Rows:** Decided, Kept (90-day lease), Trashed (quarantine), Exact copies
  (only when > 0). "Exact copies" is the existing passive hint count
  (`tally.duplicateCount`: trashed files the badge had flagged); ADR 0004
  allows the hint, not a finder.
- Note: "Restorable for 3 days. After that they are deleted the next time
  ChatSweep opens."
- Actions unchanged: Open quarantine (trashed > 0), Back to X-ray.

**Accept:** trashed 0 → `0 B`, no bar, no Restorable line; kept bytes never
sit inside a reclaimable bar; duplicate row absent at 0.

### 5. Quarantine list-first

`quarantine/QuarantineActivity.kt`, and the X-ray gets the expiry sweep.

- Root becomes a vertical `LinearLayout`: header, summary, copy, "Restore
  everything", list `height = 0, weight = 1` inside a `ScrollView`, then the
  purge dock padded by the bottom inset. Purge never scrolls away.
- Copy: "Gone from WhatsApp, still on the phone. Deleted for good the next
  time you open or return to ChatSweep after 3 days."
- **Rows:** filename 15 sp; second line `"2 days left · 1.4 MB · trashed 9
  Dec"`; Restore on the row. `daysLeft` = ceiling of epoch ms remaining,
  clamped at 0; 0 shows "Deletes next time you open or return to ChatSweep";
  year included
  when it differs from now.
- **Purge dock:** "Delete N files for good" (`DANGER`), caption `"<bytes>
  reclaimable · cannot be undone"`. N and bytes come from entries whose stored
  file exists, plus orphans; disabled and captioned "Nothing to delete" at 0.
  Confirm says "all N files, including ones with days left". After a purge,
  receipt "Freed <bytes>." (glossary: freed, not cleared).
- Restore confirmation lives here only: "Restored. It is back in New." The deck
  refreshes state without its own toast.
- The application sweeps on every foreground entry (any Activity resume,
  throttled to 30 s), so a warm process honours "the next time you open or
  return to ChatSweep". The X-ray does not need its own hook.

**Accept:** 30 rows keep the dock on screen; a T-0 file reads "Deletes next
time…"; empty list hides the dock; `purgeExpired` is idempotent.

### 6. Plurals, TalkBack, insets, one state block

- **Plurals:** `ui/Plurals.kt` with `files(n)`, `days(n)`, `decisions(n)`; 0,
  1, 2 and negative buckets; days clamped before formatting. Replace the raw
  `"%,d files"` in `XrayActivity`, the mixed count in `SettingsActivity.refresh`,
  and the hand-rolled nouns in `DeckActivity` / `QuarantineActivity`.
- **TalkBack:** merged descriptions on non-interactive summary rows (X-ray
  folder row: "Video, 2.76 GB, 41 percent, 120 files"; quarantine row:
  filename, days left, size). The deck card's description goes on the
  poster/placeholder, **not** on the `FrameLayout` that holds `PlayerView`, so
  the player's own controls stay reachable.
- **Insets:** `WindowCompat.setDecorFitsSystemWindows(window, false)` in every
  Activity; one `ViewCompat.setOnApplyWindowInsetsListener` per root applying
  `systemBars | displayCutout` exactly once. Compose X-ray uses
  `enableEdgeToEdge()` + `windowInsetsPadding(WindowInsets.safeDrawing)`.
  Delete the guessed `dp(48)` top paddings; the dock clears the gesture bar.
  Check API 30 and 35/36 (target 36 enforces edge-to-edge on 15+).
- **State block:** `ui/StateCopy.kt` holds the model + strings; `StateBlock`
  (Compose) and `ViewStyle.stateBlock` (Views) are two renderers of it, not one
  shared view. Five states with five strings:
  - loading: "Scanning…"
  - permission: "All Files Access is off. ChatSweep can't read WhatsApp media
    without it." + Open settings (with the all-files fallback intent)
  - error: "Could not read the media folder. Nothing was changed." + Retry
  - not-found: no WhatsApp media tree
  - empty, three cases: "No WhatsApp media found." / "Nothing to review.
    <bytes> are in folders ChatSweep doesn't review." (Other-only) / "Caught
    up. Nothing to review."
- Scan exceptions are caught (permission revoked mid-scan, IO) and land in the
  error state; the deck's thread load gets the same treatment. No timeout is
  added (open work #5).

**Accept:** no raw `files`/`days` string; permission revoked mid-deck shows the
permission block and writes no decision; 200 % font scale keeps the dock and
the block intact.

### 7. Cache clear stays put

- Action stays in the expanded folder; a quiet `cache` marker joins the row's
  meta line. No red buttons on X-ray rows.
- Confirm: "Clear cache? Link previews and Statuses are regenerable cache.
  This can't be undone. Your media files are not touched." Post-action:
  "Freed <bytes>."
- Never implies re-download: "regenerable" only, no promise that WhatsApp will
  fetch the same preview again.

### 8. Video ghost

- `setKeepContentOnPlayerReset(false)` (`DeckActivity.kt:259`).
- `playerView.visibility = GONE` in `clearPlayer()` and `onPause()`; `VISIBLE`
  only in `revealPlayer()`. `onPause` keeps the poster visible; a tap on play
  from `STATE_READY` already re-reveals (verified in `togglePlayback`), so a
  resumed video needs one tap to show again — that is the intended state.
- `show()` already calls `clearPlayer()`; verify no old frame appears between
  poster clear and the next decode.

**Accept:** five video cards without playing show no previous frame; play,
pause, advance shows no ghost; background/foreground leaves the poster, not a
stale frame.

### 9. "Other" row

- `MediaFolder.OTHER("", "Other")`, `isReviewable = false`, never `isCache`.
  Empty `dirName` is a footgun: `File(root, "")` is the media root, so every
  path that touches media folders must guard it.
- Guards: `WhatsAppStorage.classify` never returns OTHER; `exists(OTHER)` is
  `false` (display comes from the total); `files(OTHER)` is empty;
  `CacheCleaner` rejects OTHER explicitly; the deck's `valueOf` path stays
  unreachable because no Review control renders.
- `total(OTHER)`: every file directly under the media root, plus every file
  under a top-level directory whose name is not a known `dirName` (cache
  folders are known and excluded). Known trees are not walked twice.
  `FolderTotal.detail` carries the per-directory breakdown, capped at the top
  10 by bytes with the remainder aggregated.
- X-ray: always last, after the size-ranked known folders; expanded, lists the unknown directory
  names and sizes; no split, no Review, no Clear. Header total includes Other.
- Honesty target is apparent bytes: the device check compares against
  `du -sb` (not bare `du`, which reports blocks in KiB).

**Accept:** a root with `WhatsApp Video/` and `AI Media/` shows Other with the
AI Media bytes; known folders do not change; known + Other = `du -sb`; a root
with only unknown dirs shows Other and no Review.

### 10. Device pass on every reviewable content type

Test phone, debug root `/sdcard/Movies/ChatSweepTest` mirroring WhatsApp's
layout, one dummy file per folder: Images, Video, Documents, Audio, Voice
notes, Video notes, GIFs, Stickers, Wallpaper, Profile photos. Trash →
quarantine → restore → purge one file. Documents offer Open-with, never an
in-app viewer. Also check 0, 1 and 10k-file folders, and that cache/Other never
enter the deck.

### 11. Units: decimal

- New `Bytes.kt` in `com.cleansweep.whatsapp`: `format(bytes, approx = false)`.
  `< 1000` → `"N B"` (including `"0 B"`); otherwise decimal KB/MB/GB with
  adaptive decimals (>= 100 → 0 dp, >= 10 → 1 dp, else 2 dp), round half-up,
  **promote** when rounding reaches 1000 of a unit (999,950 B → `"1.0 MB"`, not
  `"1000 KB"`). `approx` prefixes `~` for diagnostics.
- Replace the four private formatters (`XrayActivity.sizeText`,
  `DeckActivity.size`, `QuarantineActivity.mb`, `Diagnostics`).
- Tests: 0, 999, 1000, 1500, 999,949, 999,950, 1,000,000, 318 MB, 5.39 GB, and
  the 2.76 GiB value printing 2.96 GB.

**Accept:** every size label goes through `Bytes.format`; the same media reads
within 1 % of Android Settings; no stored byte, hash, sort or count changes.

### 12. Docs before the tag

Build → measure the signed APK → update `README.md` (lines 11, 21, 35, 108)
and `docs/index.html` (version, size, signature filename, any changed
screenshots) → commit → tag. The tag must contain the published numbers, not
the previous ones. Release notes disclose the units change and the restore
behaviour.

## Tests

65 JVM tests today. Add pure models, not UI:

- `BytesTest` — boundaries, promotion, adaptive decimals (~8).
- `PluralsTest` — 0/1/2/negative (~3).
- `WhatsAppScannerTest` — Other bytes, root files, known trees excluded,
  0-byte files (~4).
- `QuarantineTest` — `daysLeft` at 3 days, one second before, at 0, past; purge
  count when a stored file is missing (~4).
- `SessionTallyTest` / new summary model — bar totals, fill clamp, zero track
  (~3).
- Deck progress/history model — position at 0/1/n, empty pile, label cap (~3).
- `WhatsAppStorageTest` — OTHER never classifies, `files(OTHER)` empty (~2).

Target ~92. No new test dependency. Manifest and layout stay manual.

## Verify

```sh
export ANDROID_HOME=~/Android/Sdk
./gradlew testDebugUnitTest assembleDebug
```

Release ritual (`docs/state.md`), with two additions:

1. Fail the release if `~/.android/chatsweep-signing.properties` is missing.
2. After the signed build, assert every component in the assembled manifest is
   fully qualified (`apkanalyzer manifest print` or `aapt2 dump xmltree`), then
   `apksigner verify --print-certs` must print `CN=ChatSweep`.

Device: items 2, 8, 10, plus insets on API 30 and 35/36.

## Out of scope

- 0.9.7 session flow, 0.9.8 quarantine thumbnails/Open/per-section Review.
- i18n, the first-launch scan timeout, Google Play, F-Droid recipe, Orion
  screenshot re-file.
- New permissions, dependencies, network, light theme, Compose migration.
- Per-chat numbers and `Android/data`.
- F-Droid stays parked; the Gradle milestone wrapper is untouched and is still
  a blocker there. The 0.9.6 tag inherits that and says nothing about F-Droid.

## Appendix — grill findings rejected, with evidence

- **"Decisions may persist `MediaFolder` ordinals; adding OTHER shifts them."**
  False. `DecisionStore.key` is `path|sizeBytes|modifiedAt`
  (`decisions/DecisionStore.kt`), and the TSV stores that string. No ordinal,
  no migration.
- **"Restore fails when the original folder is gone."** Already handled:
  `Quarantine.restoreTo` calls `original.parentFile?.mkdirs()`
  (`quarantine/Quarantine.kt:117-118`). Only a missing stored file fails.
- **"Filter purged entries out of `Undo · n`."** Overruled: `history` is an
  in-memory `ArrayDeque` written on the UI path; checking 10k file existences
  to relabel a button is worse. `undo()` already re-adds the entry on failure
  and names the file ("Could not restore X").
- **"Duplicates is a new feature."** False. `SessionTally.duplicateCount`
  increments only when a trashed file was flagged by the existing exact-copy
  hint (`DeckActivity.checkDuplicate`); ADR 0004 permits the passive hint.
  Label clarified to "Exact copies".
- **"Video is hidden forever after onPause."** False. `togglePlayback` calls
  `revealPlayer()` on the `STATE_READY` path, so the next play re-reveals; the
  poster covers the paused state by design.
- **"Rename the signed artifact."** Overruled: the release filename is already
  versioned; the collision is signed vs unsigned with the same name. Fail fast
  on missing signing props, delete the output dir, verify `CN=ChatSweep`;
  renaming would break the documented install command and the site.
- **"One decimal everywhere."** Overruled by the review's own numbers
  (`5.39 GB`, `318 MB`, `1.6 MB`): adaptive decimals reproduce all three;
  a fixed 1 dp prints `318.0 MB`.
