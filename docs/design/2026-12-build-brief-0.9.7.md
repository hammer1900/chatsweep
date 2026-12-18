# Build brief — 0.9.7 section Review, session modes, deck polish

Written 2026-12-17 from the owner's request to ship a 0.9.7 update today
covering: the five small queued items, per-section Review (Received / Sent /
Private), and the session-flow chooser (Oldest first / Largest first / Exact
copies). **Status after grills and owner approval, 2026-12-17: 0.9.7 ships the
five small items, per-section Review, and Oldest first / Largest first only;
Exact copies, hashing and the ADR 0004 amendment are deferred to 0.9.8.** The
dated device-gate exception and decisions are recorded in `docs/state.md`.
This brief absorbs and supersedes the relevant parts of
[`2026-12-brief-scrubber-and-refresh.md`](2026-12-brief-scrubber-and-refresh.md),
[`2026-12-brief-section-balance.md`](2026-12-brief-section-balance.md) and
[`2026-12-session-flow.md`](2026-12-session-flow.md) for 0.9.7.

## Product and current state (for reviewers with no repo access)

ChatSweep is a local-only Android media cleaner for WhatsApp's media tree
(`Android/media/com.whatsapp/WhatsApp/Media`). Package id
`io.github.hammer1900.chatsweep`; minSdk 30, compile/target SDK 36; GPL-3.0+;
one user-facing permission, All Files Access (`MANAGE_EXTERNAL_STORAGE`); no
internet permission, no analytics, no ads; Media3 merges two normal
permissions only. Current release: 0.9.6, `versionCode` 9, signed APK ~6.5 MB;
79 JVM unit tests. Release channels: GitHub releases and Orion Store; F-Droid
is parked until after 2027-03-03; IzzyOnDroid ruled out; Play not attempted;
Uptodown pack prepared but not filed.

Architecture: `~4,700` Kotlin lines in package `com.cleansweep.whatsapp`
(namespace `com.cleansweep`, so all manifest components must be fully
qualified). `XrayActivity` is Jetpack Compose; `deck/DeckActivity`,
`quarantine/QuarantineActivity` and `settings/*` are plain Views; Media3
`PlayerView`/`ExoPlayer` plays video and audio. `WhatsAppScanner` walks the
media root, returns `FolderTotal`s and `MediaFile`s; `MediaFile` carries
`path`, `sizeBytes`, `modifiedAt`, `section`. `Section` is `ROOT` (files
directly in a media folder), `SENT` (`Sent/` subfolder) or `PRIVATE`
(`Private/`). Voice notes and video notes are nested per chat; their files
classify as `ROOT` today. `.nomedia` placeholders are counted in X-ray byte
and file totals (so totals reconcile with `find -type f`) but excluded from the
deck's file list. `WhatsAppScanner` already has all-section data; no scanner
change is planned.

The existing loop: X-ray ranks reviewable media folders by apparent size
(decimal units, 1000-based), with cache folders marked and the synthetic
`Other` row always last. Tapping a folder row expands it to three plain
`SectionLine` rows in fixed order — Received, Sent, Private — each showing
only bytes, plus one `Review <Folder>` button. The deck opens for a folder,
builds New (never decided) and Revisit (keep lease expired) piles oldest
first, shows one card at a time, drags left to trash / right to keep, and has
an Undo history. A keep is a 90-day lease; a trash moves into app-private
quarantine (`getExternalFilesDir(null)/quarantine`), restorable for three days,
then purged automatically on app foreground entry after expiry. Trashing can
be undone in the deck; restoring from quarantine forgets the trash decision and
returns the file to New. The Done summary reports reclaimable bytes from files
still in quarantine; Quarantine owns the irreversible "Delete for good" action.
Settings shows decision counts, How it works, Forget all decisions, and Send
feedback; the feedback preview is a draft mail intent, never automatic send.
`DuplicateIndex` stores SHA-256 hashes of files the user kept; the deck shows a
passive "Identical to <name> · trash this copy" badge when a current card's
hash matches a still-kept file (with the rule that it never suggests deleting a
received copy to keep a sent one). `FileHash.sha256` reads a file once.

Visual/system authority: dark-only; palette tokens live in
`ui/ViewStyle.kt` and `ui/Palette` — Background `#0F1113`, Surface `#171A1C`,
SurfaceVariant `#23282B`, Primary mint `#9BE3B8`, OnPrimary `#06251A`, Danger
fill `#B3261E`, DangerText `#FF8A80`, Warning `#F0C674`, Muted `#A7B0AC`,
Text `#E6EAE8`; neutral outline `#3A4245`. The 0.9.6 "look" brief already
settled hierarchy, tokens, first run, plurals, TalkBack labels, insets, shared
state copy, decimal units, the honest Other row, and the 0.9.6 deck dock
(equal thirds, 24 dp radius, 64 dp/84 dp row). Treat 0.9.6 as the incumbent
authority: this is Operate-mode refinement for a task app, not a visual
redesign. Keep restrained native affordances, one clear primary action per
region, accessible 48 dp touch targets where possible, no new visual world,
no new dependency, no new permission, no network, no light theme.

Domain language (`GLOSSARY.md`): Media folder (not category/bucket/type);
Root = files directly inside a media folder, received from others (avoid
"received folder"; screen label "Received" conflicts with the glossary and
needs a decision); Sent = copies the user sent, cheapest to clear; Private =
received media outside the gallery index, an active inbox of ~60% of incoming
media on the reference device, not junk; X-ray; Deck; Review session; Decision;
Reclaimable (scoped: this session vs in quarantine) vs Freed; Quarantine;
Purge (button copy "Delete for good"); Reset; Bulk brake = removed in 0.9.2,
the deck is the only way to decide. ADR 0004 removed a duplicate finder:
no clustering/groups screen/similarity/"keep newest"/bulk duplicate action; a
passive per-card exact-hash badge is allowed. Any Exact copies mode requires
an ADR 0004 amendment for a filtered queue, not a finder.

Device gate: on 2026-12-15 the owner recorded in `docs/state.md` that before
any feature, fix or release work, ChatSweep's behavior across Android versions
and screen sizes must be established, gaps recorded as an explicit dated
exception, and defects fixed. Proven so far: reference phone Android 13/API 33
(phone width, real bars, insets, 200% font on deck dock); `cs30` AVD Android
11/API 30 320×640 mdpi (permission gate, granted scan); `cs35` AVD Android 15/
API 35 320×640 (deck→trash→summary→quarantine→purge). Gaps: API 31, 32, 34,
36 never run; Android 15/16 edge-to-edge only inferred from API 33 real bars;
widths above ~360 dp, landscape, tablets/foldables untested; 200% font only on
deck dock; content types other than Video/Images untested; only android-30
and android-35 system images installed locally; no phone attached at write
time. The owner's request to ship 0.9.7 today conflicts with the full matrix
until an explicit dated exception or a pass with recorded gaps is agreed.

Release constraints: versionCode/versionName bump together (`versionCode`
9→10, `versionName` 0.9.6→0.9.7); delete
`app/build/outputs/apk/release/` before signed build; signing properties live
outside the repo (`~/.android/chatsweep-signing.properties`), never generated
or committed; `apksigner verify --print-certs` must print `CN=ChatSweep`;
manifest components fully qualified; stable Gradle replacement is still owed
for F-Droid but the wrapper currently pins Gradle 9.0-milestone-1 and is not
part of this change. Never `git push --tags`; push one tag
`chatsweep-v0.9.7`; published tag/release immutable. Update
`docs/state.md`, README, site version/size/signature filename, ADR 0004 /
glossary where touched. No new permission or dependency.

## Goal for 0.9.7

One coherent 0.9.7 release that:

1. Makes the X-ray able to start a review session scoped to one section
   (Received / Sent / Private) or the whole folder, without "hoping" to meet
   Private files; and lets the user choose how the queue is prepared —
   Oldest first, Largest first, or Exact copies — before the deck opens.
2. Fixes the small 0.9.6 follow-ups: remove the feedback address helper line
   in Settings; move the deck queue position bar to the top; move the video
   scrubber away from the dock with a taller touch band; re-count X-ray totals
   on resume with an honest quiet refreshing state; replace the TRASH/KEEP
   text stamps with a red/green drag glow frame around the media.
3. Preserves every existing promise: no network/permission changes, one
   decision space per file, the 3-day quarantine, 90-day keep lease, exact
   hashing only, passive duplicate badge, honest disk bytes, Shared state copy,
   plurals/TalkBack, insets, dark-only 0.9.6 visual language.

## Proposed decisions (grills attack these; "yes" accepts)

### Small items

- **S1 Settings:** remove the helper TextView under `Send feedback` that names
  `Feedback.ADDRESS`; keep the button, preview dialog, mailto intent behavior,
  version footer, and spacing. The address appears only in the mail intent.
- **S2 Queue bar:** move the 4 dp `positionBar` from under the caption to
  directly below the header/Done row and above New/Revisit, same track/fill
  colors and `(index+1)/pile size` fill, hidden whenever it is hidden today
  (empty/no-access/loading). Caption remains size/date/position as in 0.9.6.
- **S3 Scrubber:** move `seekBar` + `timeText` into the slot the queue bar
  vacates (between caption and `playerMessage`), delete the old `transport`
  row, give the SeekBar a 40 dp minimum touch box (proposal; Android asks 48
  dp — decide), keep the slim Material track, move `--:-- / --:--` with it,
  and keep visibility only for playable VIDEO/AUDIO cards. Keep the
  `isPressed` guard so the ticker never fights the finger. No new hardcoded
  string unless a contentDescription is deliberately added.
- **S4 X-ray refresh:** add a resume epoch and fold it into the existing scan
  effect key (`granted`, `refresh`, onboardingDone, resumeEpoch). On resume,
  re-count the tree; while a scan runs with existing totals, keep the old
  numbers visible without a loading-block flash and show a quiet `refreshing…`
  marker; `rescan` remains the manual escape hatch and stays disabled while
  scanning. Every resume vs throttle/dirty flag, rotation de-duplication, and
  scan-stall timeout are open questions below.
- **S5 Drag glow frame:** delete `trashStamp` / `keepStamp` text views and the
  stamp helper; add a non-interactive overlay view around the media inside
  the card, showing red (left/trash) or green (right/keep) frame whose opacity
  follows drag strength exactly as the stamps did; reset/springBack clears it.
  Frame follows the card outline (card is currently square; decide whether to
  round the card or keep square). Use existing stamp colors `#FF5252` and
  `#69F0AE` or existing tokens; no text over media. Dock labels and
  REJECT/CONFIRM haptics remain the non-colour cues. No accessibility focus.

### Section Review and session modes (the main flow)

- **R1 X-ray interaction:** keep folder-row tap expanding a folder. In the
  expanded panel, Received / Sent / Private rows become actionable for
  non-empty sections (full-row affordance with bytes + a Review cue, or a
  compact per-row Review control — final shape open), and the whole-folder
  Review button remains as the all-sections path, labelled/positioned so the
  two levels do not read as duplicates. Sections may be sorted largest-first
  (proposal) or kept fixed; zero sections are hidden or shown inert; the
  existing `percent`/bytes copy stays bytes-only unless the grill argues
  otherwise. Nested-per-chat folders (Voice notes / Video notes: only ROOT)
  must not show dead Sent/Private actions.
- **R2 Section filter at the deck:** add an optional `EXTRA_SECTION` parsed in
  `DeckActivity`; absent means all sections exactly as today. Filter
  `WhatsAppScanner(mediaRoot).files(folder)` by `MediaFile.section` before
  splitting New/Revisit; decisions and duplicate index remain one global
  space per path. Header, caption/empty state and Done summary name the
  section scope when set; debug `EXTRA_ROOT` still reaches the deck; whole
  folder Review stays all sections.
- **R3 Chooser:** after a Review action (section or whole folder), show a
  small in-app chooser for the three modes: **Oldest first**, **Largest
  first**, **Exact copies**. No per-mode counts on the chooser. Remember one
  last choice (globally, or per content type — decide). Do not add a mode
  switch inside the deck; Done/back exits. The chooser knows whether it was
  opened for a section or the whole folder.
- **R4 Preparation:** reading a content type shows the shared indeterminate
  loading state with a discovered file count (and is cancelable/back-safe);
  sorting is instant and gets no fake phase; Exact copies shows determinate,
  cancelable hash progress and is the only mode that hashes. Keep Trash/Keep
  unavailable until the deck is ready. If the user backs out of prep and picks
  another mode, reuse the folder read and any hash results; do not re-walk.
  No scan cache is added without measuring deck-open/hash time first.
- **R5 Modes:**
  - **Oldest first** — current behavior: New and Revisit both oldest first
    (`modifiedAt` ascending).
  - **Largest first** — same queues, size descending (define deterministic
    tie-break; proposal: oldest first, then path).
  - **Exact copies** — a filtered queue, not a sort layered on the other
    modes. Hash exact bytes (SHA-256) for the selected content type scope,
    group identical files, and include only pending cards that have an exact
    twin; optionally include a twin hidden by a keep decision in deciding
    whether a card is a twin. Define "extra copy first" precisely (proposal:
    pending/unkept copies before any kept twin, then oldest first). The
    passive duplicate badge stays a safety hint in all modes. Cross-type
    duplicates are out; no perceptual matching; no groups/clusters screen;
    no bulk action. Amend ADR 0004 to permit the filtered queue.
- **R6 Deck header/scope:** keep the 0.9.6 header structure (breadcrumb left,
  Done right) and caption (date + `3 / 41`), adding mode and section scope
  clearly without crowding 320 dp / 200% font. Proposal: header breadcrumb
  `Folder · section · Mode` (e.g. `Images · private · Largest`), caption
  unchanged; Done summary names the session scope. Empty state, including
  "No exact copies in <scope>", must use existing empty-state copy patterns.
  Position bar still reflects position in the current pile.

## Work items / files

- `app/src/main/java/com/cleansweep/whatsapp/settings/SettingsActivity.kt` —
  S1 helper-line removal.
- `app/src/main/java/com/cleansweep/whatsapp/XrayActivity.kt` — S4 resume
  refresh; R1 actionable section rows; R3 chooser dialog/sheet; prep state
  routing to deck (Compose).
- `app/src/main/java/com/cleansweep/whatsapp/deck/DeckActivity.kt` — S2 queue
  bar position; S3 scrubber row; S5 glow overlay; R2 optional section filter;
  R4/R5 sorting, exact-copy filtered queue, prep/loading/empty state, header
  and summary labels; keep existing touch/drag/undo/quarantine safety.
- `WhatsAppScanner.kt` — likely no scan rule change; add only small pure
  helpers for mode/section filtering or exact-copy grouping if needed.
- `decisions/DuplicateIndex.kt` / `FileHash.kt` — only if hash reuse/cache
  needs a small pure helper; no new persistent storage without a decision.
- New JVM tests under `app/src/test/java/com/cleansweep/whatsapp/`: section
  filter (null = all; PRIVATE only; nested-per-chat ROOT; empty section),
  Oldest/Largest ordering + deterministic ties, exact-copy grouping/filtered
  queue (single copy excluded, twin included, kept twin behavior, duplicate
  groups, empty scope), and any pure prefs/last-mode helper. No UI test
  dependency.
- Docs before tag: `docs/state.md` (close completed open-work items, record
  device matrix/gaps, release row, version, Orion note), ADR 0004 amendment
  for filtered exact-copy mode, `GLOSSARY.md` only for new user-facing terms
  (mode names / section wording), README/site version-size-signature update,
  release notes. Keep `docs/design/2026-12-build-brief-0.9.7.md` as the record.

## Accept (draft)

- From expanded Images, tapping Private's Review action opens a deck whose
  cards are only Private images; header/summary say Images · Private (plus
  mode). Tapping whole-folder Review still shows all sections mixed.
- Choosing Oldest first / Largest first orders both New and Revisit piles as
  named; Last choice is remembered per the decided rule; returning to X-ray
  and picking another mode reuses the read/hashes and does not re-walk.
- Exact copies hashes only when chosen, shows cancelable determinate progress,
  opens a queue containing only pending cards with an exact twin, excludes a
  lone file, keeps the badge passive, and says `No exact copies in <scope>`
  when empty; back/cancel during prep returns safely to X-ray with no
  decisions changed.
- A file trashed in a Private session is not shown in a full Images session;
  undo/quarantine/restore/lease behavior unchanged.
- At 320 dp width, 360 dp phone width, 200% font, landscape, API 30 and API 35
  emulators (and reference phone where available), all screens avoid clipping,
  dock remains usable, section/action rows meet accessibility sizing and
  TalkBack labels/merged descriptions, insets hold, and no dead actions appear
  for zero/nested sections.
- Settings no longer contains the feedback address anywhere on screen; it
  remains only in the mail intent. X-ray keeps old totals readable while
  refreshing and updates after trashing; permission revoke still gates and
  never scans on a revoked grant. Deck scrubber starts a vertical gesture on
  its own row without reaching Trash/Keep; glow frame replaces all text stamps
  and clears on cancel/reset.

## Open questions for the grills (attack these)

1. **Scope/release feasibility:** small items + section Review + chooser +
   preparing/sorting + Exact-copy hashing + ADR 0004 amendment + tests + device
   pass in one 0.9.7: what must be cut, split, or sequenced? Does the
   Exact-copy hash pass on a ~10,979-file reference tree change the answer
   (measurement rule in proposal: measure deck open/hash time before adding a
   cache)? What is the cheapest honest implementation?
2. **Device gate conflict:** the owner's 2026-12-15 rule says no feature/fix/
   release work until the device matrix is filled or an explicit dated
   exception is recorded. Which exact rows must be tested for this UI-heavy
   release (API 30/35 AVDs, 320 dp, 200%, landscape, share/choice states), and
   what wording records an exception honestly if the owner wants 0.9.7 today?
3. **X-ray section affordance:** per-row action vs whole row tap; where the
   whole-folder Review sits; sort sections by bytes vs fixed; show/hide zero
   sections; "Received" vs glossary "Root"; should section rows show share
   bars/percent? How does this stay accessible at 320 dp / 200% / TalkBack?
4. **X-ray refresh policy:** every resume vs dirty flag vs throttle; manual
   rescan label; scan failure with old totals; scan cancellation/rotation
   "one scan, not two"; should 0.9.7 also add a timeout/error state for the
   0.9.0 stall? What is the cheapest way to keep old totals visible?
5. **Chooser/prep UX:** dialog vs bottom sheet vs full screen (Compose/Xray
   conventions); exact copy and hierarchy between section Review, whole-folder
   Review, and mode choice; one remembered mode globally vs per content type;
   how cancel/back behaves in prep; how reading count and hash progress are
   shown without fake phases; can the chooser and prep be tested at 200% and
   320 dp?
6. **Exact copies semantics:** what exactly does "extra copy first" mean? Hash
   all files in content type vs only pending; when a kept twin is hidden from
   the deck, does its pending twin count as a copy? Is hashing scoped to the
   selected section or the whole content type (a Private/Sent twin question)?
   How is a hash cache keyed and stored without new permissions/network or
   leaking paths, and when is it invalidated? What happens when a card is
   trashed/kept/undo? Does Exact copies violate ADR 0004 in its original
   wording, and what amendment is minimal and honest?
7. **Deck labels/state:** header composition `Folder · section · Mode` at
   320 dp and 200% with Done; whether section stays per-card or session-wide
   in a mixed session; Done summary wording; empty/pending states for
   Oldest/Largest/Exact copies; should position bar count the filtered queue
   or full pile; what does `New`/`Revisit` mean in Exact copies?
8. **Scrubber/touch:** 40 dp vs 48 dp; where the extra height comes from on
   short screens; whether moving it to the old position-bar slot actually
   clears the dock; TalkBack contentDescription (hardcoded English vs i18n
   debt) or not; seek behavior while preparation/disabled.
9. **Glow frame:** square card vs introduce radius; exact visual layering
   (stroke + soft falloff without unsupported blur on hardware); opacity
   mapping at 0/full drag; colors as tokens or stamp literals; contrast on
   dark media; does removing text stamps harm discoverability for users who
   never read dock labels, and what non-colour cue remains besides haptics?
10. **Settings copy:** removing the whole "Builds a draft for…" line removes
    the explanatory "Nothing is sent until you press send… no internet
    permission" reassurance; is that acceptable, should it be reworded without
    the address, or does the mail/toast flow make it clear? Store screenshot
    privacy: address must not appear in Settings images.
11. **Docs/promises:** which glossary/ADR/state entries change; does calling a
    mode a "Review session" preserve the existing definition; any promise
    against bulk brake/finder that Exact copies or section queues could
    accidentally break; should the site/README update happen before or after
    the signed APK measurement?

## Appendix — prior evidence to keep in mind

- 0.9.6 shipped 2026-12-11: versionCode 9, 79 JVM tests, signed CN=ChatSweep;
  restore returns to New; cache clear irreversible; units decimal; Other row
  always last; expiry sweeps on every foreground entry (30 s throttle).
- 0.9.6 deck: position bar under caption (to move top); transport row directly
  above dock (to move); TRASH/KEEP text stamps exist (to replace); card is
  square with media fill; playback uses PlayerView `useController=false`,
  `setKeepContentOnPlayerReset(false)`; ticker updates 500 ms and skips while
  `seekBar.isPressed`.
- 0.9.6 feedback preview is a draft mail intent; Feedback.ADDRESS currently
  printed on Settings; the address must stay out of store screenshots.
- Prior briefs explicitly label scrubber/refresh, forget-by-placeholder, and
  section-balance as draft/not grilled; session flow as proposal/not approved.
  This 0.9.7 brief does not include per-type forget or placeholder copy
  changes (not selected by the owner for this scope).
- Griller rule: no repo access; same context block; domain grill Qwen finds
  contradictions with glossary/ADR/promises/scope and exact wording; build
  grill DeepSeek attacks implementation, permissions, API level, persistence/
  migration, tests, release/F-Droid constraints, failure modes, cheaper
  alternative. There is no user on the web side: attack the plan, list what it
  leaves unanswered, and give recommendations in ❓/➡️ form so "yes" accepts.
