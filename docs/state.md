# ChatSweep — state

Last verified 2026-12-26. This is the public resumption point; private
measurements and device details stay out of this repository.

## What it is

A WhatsApp media cleaner for Android. It shows where the storage went (X-ray),
lets you review media one file at a time in two piles (New / Revisit) where a
keep is a 90-day lease, and moves trashed files into a quarantine that can be
undone for three days before an automatic purge.

0.9.8 published (2026-12-24), GPL-3.0-or-later, one user-facing permission
(All Files Access), no network access. Media3 merges two normal permissions;
no `INTERNET`.

## Release

| | |
|---|---|
| Version | 0.9.8, `versionCode` 11 (published) |
| Tag | `chatsweep-v0.9.8` published |
| APK | 0.9.8: 6.6 MB, signed `CN=ChatSweep` (6,562,324 bytes) |
| Releases | <https://github.com/hammer1900/chatsweep/releases> |
| Tests | 93 JVM unit tests (0.9.8) |
| Code | package `com.cleansweep.whatsapp` |

0.9.0 and 0.9.1 were published and retired; 0.9.2 through 0.9.8 remain
published. 0.9.7 shipped on 2026-12-18; 0.9.8 shipped on 2026-12-24.

The package name and internal namespace still say `cleansweep` on purpose: 0.9.x
already shipped under them, and changing the application id would orphan
installs. Display name, README and store listings say ChatSweep.

## Device coverage — do this first (2026-12-15)

> **Superseded 2026-12-24 (owner decision, cross-app):** the exhaustive
> device-matrix gate below is retired; checks and releases follow the cross-app
> tiered QA policy in `../../AGENTS.md` (Tier 0–3, core flow, release order
> build → verify → record → tag → publish). Kept as history; do not reopen the
> old grid.

Owner decision, 2026-12-15: **before any feature, fix or release work in this
repo, establish how ChatSweep behaves across Android versions and screen
sizes.** Shipping an app that is only proven on one phone is not acceptable.
Nothing in `## Open work` starts until the matrix is filled in and the defects
it finds are fixed, or a gap is written down here as an explicit, dated
exception.

Proven as of 2026-12-15:

| Evidence | Android | Size | What it covers |
|---|---|---|---|
| Reference phone | 13 / API 33 | phone width | real system bars, ten reviewable content types open, 200 % font on the deck dock |
| `cs30` AVD (AOSP ATD) | 11 / API 30 | 320×640 mdpi | permission-denied gate, granted scan (6 B / 6 files) |
| `cs35` AVD (AOSP ATD) | 15 / API 35 | 320×640 mdpi | deck → trash → summary → quarantine → purge (`Freed 1 B.`) |

Supported range: minSdk 30, target 36 (Android 11–16).

Known gaps:

- API 31, 32, 34 and 36 have never been run.
- Android 15/16 edge-to-edge: ATD images have no system bars, so API 35 only
  proves layout at 320 dp, not inset handling; insets were only seen on API 33.
- Widths: only 320 dp and the phone (~360 dp). No 411 dp, 480 dp, tablet
  (sw600dp+), foldable or landscape run; densities only mdpi plus the phone.
- 200 % font only on the deck dock; other screens and dialogs unchecked.
- Content types still untested on a device (open work item 11).
- No device attached at write time. Locally installed: AVDs `cs30` / `cs35`
  (x86_64 ATD, 320×640); system images only android-30 and android-35.

Owner exception, 2026-12-17: 0.9.7 may ship today after targeted AVD checks
only — `cs30` (Android 11/API 30) and `cs35` (Android 15/API 35) at 320×640
mdpi, with 200 % font and landscape/width checks where the AVD supports them,
using the debug demo root. The reference phone is unavailable. API 31, 32, 34
and 36, physical-device edge-to-edge insets on Android 15/16, widths above
360 dp, tablet/foldable layouts, full content-type coverage, and real-tree
performance remain untested and owed; 0.9.7 notes and state must say so.

First pass:

1. Emulators: widths 320, 360, 411, 480 and 800 dp, portrait and landscape,
   font scale 1.0 / 1.5 / 2.0 — new AVDs or `wm size` / `wm density` overrides.
   Run gate → scan → X-ray → deck → trash → summary → quarantine → purge on
   each.
2. API levels: cover 30, 31, 32, 33, 34, 35, 36; install missing images or
   record why a level is skipped.
3. Real phone: edge-to-edge insets on API 35/36, landscape, 200 % on every
   screen (only a device with real bars can prove insets).
4. Fix every defect found; record the filled matrix and any remaining owed
   rows here before moving on.

## Where we are

0.9.6 is released (2026-12-11): the look, first run, honest totals, decimal
units, the expiry trigger fix and the audit from 0.9.5. The four store
screenshots are pushed to `main`; the README clip now shows 0.9.8 (refreshed
2026-12-26). The Orion description was updated on
2026-12-07 for 0.9.5; the 0.9.6 metadata and screenshot update is still to be
filed through the store client, because the listing keeps serving cached
images.

The README now points a stranger at Orion Store first and the release second
(added 2026-12-14). The catalogue entry still says 6.2 MB; the 0.9.6 APK is
6.5 MB (`6544824` bytes), so the size goes in the same store-client update.

On 2026-12-07 we reviewed Claude's redesign and the screens it generated. The
review recommends the direction; the mockups are not a build spec. The review,
the things not to copy, and the two open decisions are in
[`docs/design/2026-12-review.md`](design/2026-12-review.md).

On 2026-12-09 we settled the session-flow proposal: tap a content type, choose
Oldest / Largest / Exact copies, prepare only that mode, then review. It is a
proposal, not approved; see
[`docs/design/2026-12-session-flow.md`](design/2026-12-session-flow.md).
0.9.6 is now the look, 0.9.7 the flow.

On 2026-12-11 the 0.9.6 brief was written and both grills ran against it:
[`docs/design/2026-12-build-brief-0.9.6.md`](design/2026-12-build-brief-0.9.6.md).
The brief integrates what survived; the appendix records the findings that were
overruled and why. The two open decisions are closed (restore returns to New;
cache clear stays irreversible), the glossary now allows "Delete for good",
and ADR 0006 now sweeps on the X-ray's foreground as well as at process start.

0.9.6 shipped: `versionCode` 9, 79 JVM tests, 6.5 MB signed
(`CN=ChatSweep`), every manifest component fully qualified. The device pass ran
on the reference phone (Android 13): all ten reviewable content types open, a
file moves through trash → quarantine → restore, a manual purge reports the
freed bytes, the summary renders, the video surface does not leak between
cards, Other expands to the unknown directory, and the cache marker shows.

The deck dock follows Qwen's Option A (2026-12-11): equal thirds (1:1:1), 16 dp
side margins, 64 dp row (84 dp at font scale >= 1.5), 24 dp radius. Undo stacks
its count under the label, so the count never wraps or collides; the label
stays 15 sp. Trash keeps the 1.5 dp danger outline, Keep the mint fill, and
Undo gets a softer 1 dp muted stroke. A 200 % font pass on the reference phone
showed no wrap or clipping in the dock, including Qwen's stress case: a
128-decision session at 200 % renders `Undo` over `128`, keeps the summary
button on screen, and does not clip either button. The old "99+" cap was
removed because the stacked line has room for the true count. `Done` moved to the header and
the position (`3 / 41`) into the caption, because the tabs row pushed `Done`
off-screen at 200 %.

The X-ray and deck now share the debug root: when the X-ray runs on a demo
tree, Review forwards the same root, so the two screens can never report
different media. The demo tree used for these checks has been deleted from the
reference phone.

It was tagged and released on 2026-12-11: `chatsweep-v0.9.6`, APK 6,544,824
bytes, `CN=ChatSweep`. The tag is immutable; anything after it ships as 0.9.7.

X-ray ordering is explicit: known folders rank by size, and Other is always
last. It is not reviewable, so leading with it read like a bug (user decision
2026-12-11; the domain grill had argued for ranking it by size).

The pre-push grills came back NO-GO on 2026-12-11; both are closed. API 30
(permission denied → gate with no scan; granted → 6 B / 6 files) and API 35
(target 36, deck → trash → summary → quarantine → purge → `Freed 1 B.`) ran on
emulators. The ATD images have no system bars, so the API 35 run proves the
app and layout at 320 dp, not the bar insets; those were checked on the
reference phone (API 33). What was real and fixed:
expiry now sweeps on every foreground entry (throttled 30 s), so "the next time
you open or return to ChatSweep" is true even when recents resumes the deck;
the irreversibility line names automatic expiry; the summary hero counts only
bytes still in quarantine; the Freed receipt counts only bytes this purge
deleted; onboarding is not marked seen by a rotation or Home; and the X-ray
re-checks the grant immediately before scanning. The signing certificate
matches 0.9.5 byte for byte (`4fb1d294…`). The quarantine mutation lock and the
missing-source restore guard were already in place; those findings were
overruled with the code that implements them.

On 2026-12-09 the landing page went live at
<https://hammer1900.github.io/chatsweep/>, served from `main` / `docs`; the repo
Website field points there. It is plain HTML and CSS and reuses all four
store screenshots.

On 2026-12-08 the F-Droid path was reviewed. IzzyOnDroid is out (ADR 0005).
F-Droid has no AI policy, but the submission is parked until after 2027-03-03;
the app stays Orion/GitHub-first and no user-facing change is made for F-Droid
today.

The app's core loop works: scan, deck, quarantine, expiry, restore, undo,
feedback. 0.9.7 (shipped 2026-12-18) adds per-section Review, Oldest/Largest
ordering, the queue-bar/scrubber/glow/refresh/feedback-helper changes, and the
Settings forget-confirm plural fix. Owner feedback from testing the draft is
recorded above and explicitly deferred to the next cosmetic/bug pass. Exact
copies and duplicate work remain deferred.

## Next thread

1. **0.9.8 — cosmetic/bug pass.** Address the owner feedback recorded above:
   image-deck caption/dock spacing, chooser dialog styling, X-ray resume-rescan
   policy, startup scan feel, and deck swipe discoverability (new, 2026-12-18:
   the core swipe interaction is not taught anywhere; users can finish a
   session with the Trash/Keep buttons and never discover swipe). Exact copies /
   duplicate work stays deferred. Owner direction (2026-12-17): mainly cosmetic
   changes plus security/bug fixes.
2. **Orion metadata → 0.9.8 (metadata only; not part of any release).** The
   live listing's version already auto-tracks GitHub releases; only the cached
   0.9.5 description, size and screenshots lag. Do not touch Orion as part of a
   GitHub release, and only proceed when the owner explicitly asks for this
   metadata update. Client flow: app detail → three dots → **App Update
   Request**, one field per request, roughly three hours apart. The 0.9.6
   screenshot update was filed 2026-12-11 as #4469 and is awaiting approval;
   after it lands, update description, size and screenshots for 0.9.8. Never
   a new submission. Template: `../store-submission.md`.
3. **(Done 2026-12-26) Store and site screenshots → current look.** The four
   demo-root captures were recaptured on the 0.9.8 debug build (u33 emulator,
   1080×2210 before the 540-wide web resize), status/navigation bars cropped;
   `docs/images/`, `fastlane/.../phoneScreenshots/` (4, Settings dropped),
   `docs/store/uptodown/screenshots/`, `hero.png`, `featureGraphic.png` and the
   featured image all read 0.9.8 now. The README demo clip was re-recorded on
   the same demo tree (6.5 s, 720×1474 mp4 and 360×737 gif).

## Build

```sh
export ANDROID_HOME=~/Android/Sdk
./gradlew testDebugUnitTest assembleDebug
./gradlew assembleRelease          # needs the signing properties file
```

JDK 17 toolchain, SDK platform 36. Release signing is read from
`~/.android/chatsweep-signing.properties`; without it the release build is
unsigned, which is what F-Droid expects.

F-Droid's inclusion policy rejects some pre-release toolchains. The 0.9.5
wrapper pins a Gradle milestone; replace it with a stable 8.14.x (8.14.7 tested)
before the next F-Droid build. Run the JVM tests and verify the unsigned release
path.

## Release ritual

Follow the cross-app tiered QA policy in `../../AGENTS.md`: green gate → signed
build → verify certificate and permissions → write `docs/releases/vX.Y.Z.md`
(at most 15 lines) → tag → publish. Before the signed build, delete
`app/build/outputs/apk/release/`; the unsigned APK shares the filename, so a
stale unsigned build can be uploaded by the glob. After building,
`apksigner verify --print-certs` must print `CN=ChatSweep`; check
`allowBackup=false`, no `INTERNET`, and only `MANAGE_EXTERNAL_STORAGE`,
`ACCESS_NETWORK_STATE`, `WAKE_LOCK` (plus AndroidX's
`DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`). Tier: code changes are Tier 2
(install over previous release and core flow on minSdk + API 36); adding a
dependency, permission, minSdk/targetSdk change or minification is Tier 3.

```sh
git tag -a chatsweep-vX.Y.Z -m "ChatSweep X.Y.Z"
git push origin chatsweep-vX.Y.Z
gh release create chatsweep-vX.Y.Z app/build/outputs/apk/release/*.apk \
  --repo hammer1900/chatsweep --title "ChatSweep X.Y.Z" --notes-file <notes>
```

Never `git push --tags`. The eight `v0.9.x` tags that are not prefixed came in
with the fork and belong to upstream.

A published tag or release is immutable. A bad build or a regression goes out as
a new patch; never re-tag, delete a tag, or edit a release.

## Structure

- `ChatSweepApp` — process start and every foreground entry; runs the
  quarantine expiry sweep (30 s throttle).
- `XrayActivity` — Compose X-ray: folder sizes, received / sent / private split,
  section Review actions, Oldest/Largest chooser, resume refresh with timeout.
- `deck/` — one file at a time, Oldest first or Largest first, optional section
  filter; Views plus a Media3 player, 48 dp scrubber row, drag glow frame;
  `SessionTally` feeds the Done summary.
- `quarantine/` — trashed files, restore, automatic purge after three days.
- `settings/` — settings.
- `decisions/` — `DecisionStore`, `DuplicateIndex`, `FileHash`.
- `diagnostics/` — feedback text, redaction, local crash note.
- `WhatsAppScanner`, `WhatsAppStorage`, `CacheCleaner`.
- `ui/` — palette and view styling.

Durable decisions are in `docs/adr/`; domain language is in `GLOSSARY.md`.
Design reviews and mockups are in `docs/design/`.

## Marketing assets

`demo-media/` holds six licensed Pexels photos and two short clips, with
sources, licence and rebuild instructions in `demo-media/CREDITS.md`. They are
marketing-only, never shipped in the APK. Rebuild with
`tools/fetch-demo-media.sh`.

The stock is royalty-free, not public domain: do not imply that the people in
the photos endorse ChatSweep.

`docs/brand/` holds the traced icon source and `docs/brand/README.md`.
`tools/make-icons.sh` regenerates the adaptive foreground, monochrome layer,
legacy square/round mipmaps and the 512 px store icon from that source. The
shipped mark is a mint tile (`#9BE3B8`) with the glyph in `#0F1113`.

The four `docs/images/` store screenshots and the README clip are captured from
`demo-media/` on the debug demo root, so they contain no real media or storage
numbers. They were recaptured for 0.9.8 on 2026-12-26 (demo tree under
`/sdcard/Movies/ChatSweepDemo`; X-ray, deck video, deck images and quarantine,
status/navigation bars cropped). The `fastlane` copies are now the same
demo-root set at 1080×2210 (no longer real-device captures); the old real-device
files remain in the public history, as do the previous hero and clip.

### Website

`docs/index.html` is the landing page, served by GitHub Pages from `main` /
`docs` at <https://hammer1900.github.io/chatsweep/>. The repo Website field
points there. It is plain HTML and CSS with no build step. `docs/tokens.css`
holds the palette and the self-hosted fonts in `docs/fonts/` (OFL);
`docs/site.css` holds the page. It reuses all four store screenshots.

Per release, update the version, the APK size, the filename in the signature
command, and replace the screenshots. The page is not generated from this file.
The 2026-12 mockups are not site assets. Since 2026-12-26 the hero meta and the
close section show the GitHub release download total; static fallback is
`1,000+`, and a small inline script sums `download_count` over the public
releases API (no cookies, no third-party script). README carries the live
shields.io `downloads` badge and a dated exact number.

## Security

The current audit and its open findings are in [`docs/security.md`](security.md).
Read it before adding a new exported component, a file format, or a quarantine
action.

## Channels

| Channel | State |
|---|---|
| GitHub releases | live, 0.9.8 |
| Orion Store | live since 2026-12-06; version auto-tracks GitHub releases; 0.9.5 metadata, 0.9.6 screenshot request #4469 awaiting approval; 0.9.8 metadata update owed (owner ask only) |
| IzzyOnDroid | ruled out — see ADR 0005 |
| F-Droid | parked; earliest 2027-03-03; recipe at filing |
| Uptodown | not filed; pack updated for 0.9.8 in `docs/store/uptodown/` (2026-12-26) |
| Google Play | not attempted; needs a `MANAGE_EXTERNAL_STORAGE` declaration |

F-Droid readiness is a background track: stable Gradle (8.14.7), clean
`fastlane` captures, changelog discipline. No `fdroiddata` recipe, RFP or
reproducible-build work until filing.

Orion serves the four screenshots from `main/docs/images/`. Replacing those
files is supposed to update the live listing without a request, but after the
0.9.5 replacement the store still served the old images, even after the client's
data was cleared, so a cache keyed by the unchanged URLs is suspected. The plan
is to re-file the image URLs with a `?v=2` query in a separate App Update
Request. Other metadata — description, size, fields — is changed from the Orion
Store client: open ChatSweep's app detail, use the three-dot menu, and choose
**App Update Request**. That files a pre-filled issue with an automation
payload; the maintainer applies `approved` and runs the workflow. Do not open a
manual "App Update" issue or a second submission.

Description request #4203 was applied on 2026-12-07 and is closed; `apps.json`
now carries the 0.9.5 text. The screenshot update was filed on 2026-12-11 as #4469 with the four `?v=2`
URLs; the store applies it manually. One field per request, and roughly three
hours between requests.

Orion mechanics and the submission JSON template live in `../store-submission.md`.

## 0.9.7 — decision after the grills (2026-12-17)

Both grills returned NO-GO on the full brief and recommended splitting Exact
copies out. Owner approved the split the same day. **0.9.7 ships today**:
Settings address-free feedback helper (replaces the line printing the address);
queue position bar moved above New/Revisit; video scrubber in the vacated slot
with a 48 dp touch band and `Seek position` description; X-ray refresh on every
resume with quiet `refreshing…` marker, 60 s timeout and old totals kept; glow
frame drag feedback using `DangerText` / `Primary` tokens on the square card;
per-section Review rows for non-empty Received / Sent / Private sections in
fixed order, zero sections hidden, nested per-chat folders showing only the
whole-folder action; and a chooser for **Oldest first** and **Largest first**
with the last choice remembered globally. Whole-folder button copy is
`Review all <Folder>`; chooser title is `Review <Folder> · <Section>` (or
`Review <Folder>`), heading `Order this session`, buttons `Review` / `Cancel`;
refresh failure marker `Couldn't refresh` beside `rescan`; Done summary repeats
folder, section when scoped, and order. All new copy was approved verbatim.

Left out and moved to 0.9.8: Exact copies, hashing/progress, hash cache,
ADR 0004 amendment (unchanged), per-type forget, placeholder copy changes.
The grill findings for Exact copies are kept for 0.9.8: hash the whole media
folder after a size prefilter; in-memory cache validated by size+mtime; kept
twins count only while the lease is active; quarantined/trashed never count;
last-copy guard after trash/keep/undo; never propose a Received/Private card
solely because a Sent twin is kept; snapshot or explicit recompute decision;
minimal ADR 0004 filtered-queue amendment.

Overruled with evidence: stamps never confirmed dock-button decisions
(`animateOut` never touched stamps), so the glow does not pulse on button
press; the feedback preview dialog contains no address and the no-mail-app
guard already exists; Other/cache already have no section rows or Review; the
deck header already names the current card's section; app copy is hardcoded in
Kotlin today (i18n debt stays logged, no dead resource strings added); and the
quarantine sweep already runs on every Activity resume while the X-ray never
counts quarantine, so sweep order cannot affect totals.

Shipped status, 2026-12-18: `versionCode` 10 / `versionName` 0.9.7 committed
and tagged `chatsweep-v0.9.7`. Final signed APK:
`app/build/outputs/apk/release/chatsweep-v0.9.7-release.apk`, 6,563,984 bytes
(6.6 MB), `apksigner verify --print-certs` prints `CN=ChatSweep` with SHA-256
`4fb1d294a0da0ff01a65c12495b6f87dd79a5fcb73eb9b2905a6b23a5b37e526`; manifest
components are fully qualified; merged permissions are
`MANAGE_EXTERNAL_STORAGE` plus the two Media3 normal permissions and no
`INTERNET`; 83 JVM unit tests pass. A final rebuild before publishing fixed one
copy bug found during the phone pass: the Settings forget confirm read
`Forget 1 decisions?` and now uses `Plurals.decisions`.

Reference phone pass on the final 0.9.7 release build (2026-12-18, Android 13 /
API 33, real WhatsApp tree): first-run How it works, permission gate and
re-check, X-ray totals, per-section Review rows, chooser (Oldest first / Largest
first, last choice remembered), deck header/position bar/tabs, Keep + Undo,
Trash + Undo count, drag glow frame, video playback and scrubber seek (stays on
the card, clock updates), session summary scope and receipt, Quarantine restore
(`Restored. It is back in New.`) and permanent purge (`Freed …`), Settings with
no feedback address, forget confirmation, and resume refresh all worked.
Temporary generated demo files were used for the destructive steps and removed
afterward; the app was left installed, granted and clean.

Targeted AVD pass on the 0.9.7 debug build (2026-12-17, demo root):
- `cs35` API 35, 320×640 mdpi: X-ray section rows 48 dp with bytes-only and
  Review cue; nested Voice notes show only whole-folder Review; chooser title
  names folder · section, remembers Oldest / Largest; deck header shows
  folder · section · order with full TalkBack description; scrubber 48 dp with
  an 8 dp gap above the dock, seek/play clock works (0:02 / 0:06); drag trash,
  Undo, Keep and Done summary work; returning to X-ray updated 6.73 MB / 7 files
  to 6.61 MB / 6 files without tapping rescan; Settings contains no feedback
  address; 200 % font fits X-ray (links stacked, section rows two-line),
  chooser and deck (Done visible, dock 84 dp, scrubber 48 dp); landscape
  rotation keeps the X-ray state without recreating the activity. Fixed while
  passing: 200 % X-ray link row and section row squeezed into vertical
  character wraps.
- `cs30` API 30, 320×640 mdpi: permission-denied gate verified (a granted scan
  and the section/deck flow were verified on API 35; the API 30 emulator was
  killed by the shared environment before the final debug pass could repeat
  the granted flow).
- Untested as recorded in the owner exception: API 31/32/34/36, real device
  insets, widths above 360 dp, tablets/foldables, full content-type coverage,
  real WhatsApp tree timing, and glow-frame visibility
  over a playing SurfaceView (no screenshot possible on ATD; overlay is a
  non-focusable view above the PlayerView and drag/trash completed without
  error). TalkBack is not a gate (owner decision 2026-12-19); no accessibility
  claim is made.

## Owner feedback after testing the 0.9.7 debug draft (2026-12-17)

**Deferred to 0.9.8 on 2026-12-18.** The owner tested the debug build and asked
for these to be documented for the next pass; 0.9.7 shipped as drafted with
these explicitly deferred. **Next update direction (owner): mainly cosmetic
changes plus security/bug fixes; duplicate work stays deferred.**

1. **Startup scan feels slower than before.** Opening the app and scanning
   does not take very long, but it feels longer than the previous build. The
   owner noted earlier the scan was fast enough to hide behind an animation;
   this is an observation to diagnose (measure startup scan time against
   0.9.6) rather than a confirmed regression.
2. **Image deck layout looks different from video deck.** On an image card
   the date line sits directly against the Trash/Undo/Keep dock because the
   scrubber row is hidden; on a video card the 48 dp scrubber + 8 dp gap
   separates the caption from the dock. It reads as a completely different
   screen even though only video/audio should show a seek bar. Diagnose and
   make the caption/dock spacing consistent across card kinds without showing
   a scrubber on images.
3. **Chooser dialog looks foreign.** The `Review <Folder> · <Section>` Order
   this session popup uses the default Material dialog shape/typography and
   reads like a different app next to ChatSweep's dark custom surfaces. The
   owner calls it a design drawback; restyle/replace it in the cosmetic pass.
4. **Duplicates still untouched.** Duplicate work / Exact copies is not done
   and remains deferred for a later update.
5. **X-ray rescans on every return to an already-open app.** Switching to
   another app and coming back to the still-open X-ray triggers a full rescan
   even when nothing changed. It is harmless but feels wrong; the owner asks
   why the app re-counts when it already knows the totals. Diagnose a
   non-annoying policy (e.g. refresh after deck trash/quarantine work, on cold
   start or explicit rescan, or a dirty flag) instead of every resume; keep
   the honest totals promise when it does refresh.
6. **Deck swipe discoverability (new, 2026-12-18, for 0.9.8).** Swiping is
   the core perk of the app — drag left to trash, drag right to keep — but it
   is not mentioned in the deck or on the How it works screen. Users can do a
   whole session using only the action-dock buttons and never discover swipe.
   Plan some first-session teaching: a one-time coach overlay/hint on the deck
   (and/or swipe mention in How it works) that points out drag left/right and
   tap to play, without adding a permanent gesture hint (0.9.6 deliberately
   dropped that). Keep button-only use fully working (TalkBack-specific work is
   dropped by the owner decision below); this is for 0.9.8, not now.

## Owner decision (2026-12-24): no TalkBack work

TalkBack passes and accessibility-focused work are dropped. The 2026-12-19
cross-app decision already made TalkBack not a gate; this extends it: do not
spend time on TalkBack testing, descriptions or accessibility rounds. Existing
labels stay as they are (no cleanup pass), gain no new requirement, and no
accessibility claim is made anywhere.

## Owner decision (2026-12-24): deck drag feedback → slot reveal

The red/green glow frame around the media (`DragGlowView`) is replaced in the
next update by the **Slot reveal** study chosen from
[`design/2026-12-swipe-feedback.html`](design/2026-12-swipe-feedback.html)
(option 03). No overlay on the media: the stage behind the card splits into two
wells — mint `Keep / 90-day lease` on the left, coral `Trash / 3-day quarantine`
on the right; the card slides aside to reveal the matching well, and a 1.5 dp
hairline in the verdict colour traces the card edge. Same palette tokens and
28 % commit line; words + icon carry the meaning, not colour alone. Logged
only, not built. Watch at build time: the revealed strip is narrow at 320 dp,
and 200 % font needs a stacked or shortened caption (`90 d` / `3 d`).

## Owner reports (logged 2026-12-20, not yet diagnosed)

1. **Deck video player failed to play a video.** Owner reported that on the
   deck a video would not play (no further detail yet: which file/format, codec,
   size, local vs WhatsApp path, whether play never started or errored, and
   whether the scrubber moved). This contradicts the 0.9.7 phone-pass result
   where video playback worked on the demo/real tree, so it is an unexplained
   playback failure, not a known limitation. Needs reproduction on the test
   phone with the exact file kept aside, `PlayerView`/Media3 error logging, and
   a check of what happens on unsupported codecs/containers or a trashed-while-
   open source. Treat as a bug fix for the next pass; do not assume the cause.
   **Diagnosed 2026-12-24 on the reference phone (release build, live deck):**
   the file is HEVC Main 10 (10-bit), 1080x1920, 30 fps, ~8.1 Mbps. ExoPlayer
   selected `c2.mtk.hevc.decoder`, logged `format_supported=NO_EXCEEDS_CAPABILITIES`
   (10-bit colour), and the codec failed with `Error 0x80000000`; the deck
   showed "Cannot play this file". The device's only other HEVC decoder,
   `c2.android.hevc.decoder`, is Main profile, max 1920x1088 and 5 Mbps, so
   this file is not playable on this phone by any system decoder. Not a
   ChatSweep codec-selection bug; 0.9.8 fixes the UX (clear message that the
   phone cannot play this video; optional decoder fallback only where a
   software decoder can handle it) and keeps Trash/Keep working. Do not log
   paths/filenames.
2. **Same forwarded media duplicated across family groups.** Owner is in 4–5
   family groups and members forward the exact same thing into all of them, so
   the same file shows up 4–5 times. This is the demand case for the deferred
   duplicate work: exact byte-identical copies of forwarded media (the deferred
   Exact copies mode and ADR 0004 amendment). The media tree carries no chat or group
   identity (see Not planned), so the app cannot say which group or dedupe by
   group; it can only surface identical copies and let the user review/trash
   the extras one at a time (or via a future exact-copy session). Recorded as
   owner evidence for prioritising Exact copies under the duplicate policy in
   "Duplicates, the two kinds"; no design or code change decided yet.

## 0.9.8 grill result (2026-12-24)

The 0.9.8 brief (A1–A7, document viewer, Discord link, star-repo nudge) was
grilled by Claude Sonnet 5.6 (domain seat, fixed) and Qwen (build seat; the
second seat is model-agnostic). Both returned not ready to build on the brief
as written; the recommended split below awaits owner sign-off before any code.

Reconciled against the repo: the 2026-12-15 device-coverage gate is superseded
by the 2026-12-24 cross-app tiered QA policy, so no per-release exception is
needed; 0.9.8 is Tier 2 (no permission, minSdk, targetSdk, dependency, build
tool or minification change — `androidx.core` already provides the FileProvider
declared in the manifest). The FileProvider exists and exposes only the
quarantine (`file_paths.xml`), so deck Open would widen its scope and needs the
security audit rerun. `PdfRenderer` is in-process libpdfium, not a sandboxed
service, so in-app PDF rendering is not a cosmetic-pass item. The Discord
invite is live (server currently named "Hammer1900 Support", never-expires
invite confirmed) and needs a rename before it is hardcoded. `state.md` still
has a stale glossary line calling Exact copies "deferred to 0.9.8".

Approved by owner 2026-12-24. 0.9.8 split: A2 image/video caption-dock
spacing (constant 8 dp gap), A3 custom dark dialog (shared with the nudge),
A4 refresh on dirty flag + cold start + explicit rescan + 10-minute age cap,
A5 one-time deck coach hint + stale How-it-works line fix, A6 video playback
fix, C Discord link in Settings and README only (no popup; owner handles the
server name/invite), D star-repo nudge with three actions (Star repo / Later /
Don't ask again), B(ii) quarantine Open only plus a dark PDF-glyph document
tile in the deck, the Open-with privacy copy fix, `.part` leftovers fix, and
the `.nomedia` placeholder copy fix. Out of 0.9.8: in-app PDF/office rendering
(0.9.9 + ADR), deck Open (0.9.9 + provider scope/audit), quarantine
thumbnails/virtualization, Exact copies, per-type forget, i18n. A1 is a
measurement (0.9.6 vs 0.9.7 release on the same corpus), not a fix.

## 0.9.8 — built and verified (2026-12-24)

Implemented the approved scope: A2 caption/dock spacing (8 dp under the
caption on every card, no scrubber on images), A3 compact dark dialog for the
chooser/cache clear/nudge (right-aligned text buttons, not stretched bars),
A4 X-ray refresh on cold start / dirty flag / 10-minute age cap with the 60 s
timeout kept, A5 one-time deck coach hint plus the How-it-works copy fix, A6
decoder fallback and a clear "This phone can't play this video." message (the
TECNO file is HEVC Main 10, not decodable by that phone's codecs), C Discord
and Star ChatSweep on GitHub in Settings (README link already present; owner
kept the server name "Hammer1900 Support"), D star-repo nudge (24 h after first
seen, then 30-day snooze loop; Star repo / Later / Don't ask again), `.part`
leftover cleanup and `.nomedia` empty-row copy. Owner follow-up 2026-12-24:
Open-with was removed everywhere (quarantine included); Quarantine is grouped
by type (Images/Video/Documents/Audio/Other) with thumbnails and tap-to-preview
(image, video, audio, txt/csv, PDF pager) with Restore/Close; PDF viewing was
added in-app via platform PdfRenderer (ADR 0008): deck page-1 preview + pager,
quarantine page-1 thumbnail + pager; office formats stay a type tile. Privacy
copy restored to "Your files stay on the device"; `docs/privacy.md` Open-with
bullet removed. versionCode 11 / versionName 0.9.8; 93 JVM tests pass; final
APK hash and Tier 2 recheck recorded in `docs/releases/v0.9.8.md`. A1
measurement skipped: it needs the reference phone with the real WhatsApp tree.
Awaiting owner consent to tag and publish.

## Owner report (2026-12-24): GitHub page and website are far behind

Owner: the GitHub page (README) and the website page (`docs/index.html`) are
"WAY WAY behind"; update all of them.

Audit against 0.9.8:

- **README.md** — build example still says `chatsweep-v0.9.7-debug-debug.apk`
  and `83 unit tests` (now 93); signature example still uses
  `chatsweep-v0.9.7-release.apk`. "What it does" does not mention 0.9.8:
  grouped quarantine with previews (image/video/audio/txt/csv/PDF), in-app PDF
  pager and deck page-1 preview/document tiles, one-time deck coach hint,
  star-repo nudge, Settings Discord/GitHub links, X-ray refresh policy, compact
  dark dialog, no Open-with, `.part` / `.nomedia` fixes, unplayable-video
  message. Screenshots and hero (`docs/images/`) are from 0.9.6 (Dec 11) and
  the deck demo clip is still 0.9.5 (Dec 7).
- **Website `docs/index.html`** — hero, footer and signature command still say
  0.9.7; `docs/images/` screenshots are 0.9.6-era; copy stops before the 0.9.7
  order chooser/per-section Review and the 0.9.8 features above.
- **Other outward-facing files** — `fastlane/metadata/android/en-US/`
  `full_description.txt` still says oldest-first only and lists no 0.9.8
  features; `changelogs/` stops at `8.txt` while versionCode is 11;
  `docs/store/uptodown/submission.md` is still the 0.9.6 pack. Orion/store
  listing metadata is also behind and needs the separate owner-requested
  store-client update (not a GitHub release action).

No public page was changed in that pass; logged only. Recapture shots from the
generated demo tree only (never real media), crop status/navigation bars, and
keep the screenshots refreshed only after the update.

**Resolved 2026-12-26.** README.md and `docs/index.html` now read 0.9.8 and
carry the download count: shields.io live badge plus a dated **1,018** total on
README, and a live GitHub releases-API sum (fallback `1,000+`) in the site hero
and close section. README "What it does", build example, signature filename and
unit-test count are current. `docs/images/` recaptured from the 0.9.8 debug demo
tree on u33 (1080×2210 full-res, 540-wide web set); `hero.png` rebuilt from the
demo X-ray (the old hero leaked a real 11.24 GB storage reading);
`deck-demo.mp4`/`.gif` re-recorded on 0.9.8. `fastlane` phone screenshots
replaced with the demo-root set (05 Settings dropped), `featureGraphic.png`
replaced, `full_description.txt` and changelogs 9/10/11 added; Uptodown pack
updated for 0.9.8 (screenshots, featured image, description, changelog). Copy on
README, the site, fastlane and Uptodown names Preview mode, PDF viewing in-app
with Prev/Next paging, planned future document types, and Oldest first /
Largest first sorting. Orion metadata is still untouched and remains an
explicit owner request.

## Open work

**0. Public pages update (owner report 2026-12-24) — done 2026-12-26.**
README, website, screenshots/hero/demo clip, fastlane metadata/changelogs and
Uptodown pack are at 0.9.8. Only the Orion listing metadata remains; it needs
the separate owner-requested store-client update (not a GitHub release action).

Ranked roughly by value. Items 1–4, 7 and 8 shipped in 0.9.7 on 2026-12-18
(see the decision above); items 5, 6 and 9–14 remain open, and Exact copies
moves to 0.9.8.

1. **First change when the next version starts.** Settings prints the
   feedback address in the "Builds a draft for …" line. Remove that line so the
   address exists only inside the mailto intent; the user still sees it in their
   mail app after pressing Send feedback. 0.9.6 already displays it, so the fix
   waits for the next release.
2. Deck: move the queue position bar to the top of the screen. It is the thin
   4 dp bar (`positionBar`) that fills as you move through the pile. Today it
   sits under the size/date line below the card, so the fill is only read after
   the swipe. Put it above the card, under the header: the assumption to
   confirm when building is directly below the Done row and above
   New/Revisit. The New/Revisit row and size/date line do not move; the video
   scrubber does (next item). Future release; not built.
3. Deck: take the video scrubber out of the dock's shadow. Today the `SeekBar`
   in the `transport` row sits directly above Trash/Undo/Keep, with nothing
   between them, so a scrub that drifts down lands in the dock and the user taps
   "very carefully". Move the scrubber up into the slot the queue bar
   (`positionBar`) leaves behind once item 2 moves it to the top, and give it a
   taller touch target (keep the track slim, but ~36–40 dp of tappable height).
   The `--:-- / --:--` readout moves with it. Future release; not built.
   (User request, 2026-12-14. Brief:
   [`design/2026-12-brief-scrubber-and-refresh.md`](design/2026-12-brief-scrubber-and-refresh.md).)
4. X-ray: refresh totals when the screen comes back, not only on `rescan`.
   Complained symptom: after a deck session and a quarantine purge, returning to
   the X-ray shows the old numbers until the user taps `rescan` — "why did
   nothing change?". Correction to the premise, verified in code: the purge
   deletes from app-private storage (`filesDir`), which the X-ray never counts,
   so a purge alone cannot move those numbers; the drop the user sees after a
   rescan comes from the earlier trashing in the deck. The suggested fix (stretch
   the delete progress over a hidden scan) is overruled: the scan walks a
   different tree, costs real I/O, and a "deleting" bar that is really scanning
   becomes a slow lie on a large tree. Instead: real refresh on X-ray resume
   (with a quiet "refreshing" state that keeps the last numbers on screen),
   cheap enough to gate on a "totals dirty" flag set by deck trashing. The purge
   itself keeps its own honest progress and freed-bytes receipt (0.9.6 already
   reports the receipt). Future release; not built. (User request, 2026-12-14.
   Same brief as item 3, which also carries the six open questions for the
   grill.)
5. Settings: forget decisions per content type. Today `Forget all decisions`
   clears every folder at once (`SettingsActivity.kt:142-143`); a Documents-only
   or Images-only forget has no path. Decisions are keyed `path|size|mtime`, so
   both stores can be filtered by media-folder prefix without touching any file
   or the quarantine. Also gives stale keys (purge does not clear TRASH
   decisions, external wipes leave keys) a way out. Future release; not built.
   (User request, 2026-12-14. Brief:
   [`design/2026-12-brief-forget-by-type-and-placeholders.md`](design/2026-12-brief-forget-by-type-and-placeholders.md).)
6. X-ray: stop calling `.nomedia` placeholders "files". A folder wiped clean
   shows 0 B in the X-ray and nothing to review in the deck, yet still says
   "2 files": the scanner counts every regular file, `.nomedia` included, so
   totals match `find` (`WhatsAppScanner.kt:29-31`, `WhatsAppScannerTest.kt:51`),
   while the deck skips `.nomedia` (`WhatsAppScanner.kt:125`). Keep the byte and
   file totals; change the row copy so a placeholder-only folder reads as empty
   and does not offer Review. Confirm the Audio folder's two entries are
   `.nomedia` on the phone first. Same brief as item 5. Future release; not
   built. (User request, 2026-12-14.)
7. Per-section Review from the X-ray. Screenshot case: Images 1.95 GB, with
   Received 754 MB, Sent 55 MB, Private 1.14 GB — one `Review Images` button,
   so the user can only start a mixed session and "hope" to meet Private files.
   Add a Review action per section (folder + section filtered deck, optional
   `EXTRA_SECTION`; `MediaFile.section` already exists), rank sections by size
   or keep fixed order (grill), hide/disable zero sections, keep whole-folder
   Review. This is the parked per-section Review (0.9.8 item 2, design review
   §8), now requested. Future release; not built. (User request, 2026-12-14.
   Brief:
   [`design/2026-12-brief-section-balance.md`](design/2026-12-brief-section-balance.md).)
8. Deck drag feedback: **owner decision 2026-12-24 — Slot reveal** (see the
   owner decision section above; mock:
   [`design/2026-12-swipe-feedback.html`](design/2026-12-swipe-feedback.html)).
   Remove `DragGlowView`'s red/green frame and put the two verdict wells behind
   the card in the deck stage; keep the 28 % commit line and the existing
   REJECT/CONFIRM haptics. Future release; not built.
9. An "Other" row in the X-ray when the known folders do not add up to the
   directory total. `AI Media` / `WhatsApp AI Media` are on the reference device
   and are not in the scanner.
10. All Files Access: fixed 2026-12-07 (`0972294`). A cold launch is gated by
   the X-ray; the deck now shows a permission state instead of a false "caught
   up", and the X-ray re-reads the grant on resume. Ships in 0.9.6.
11. Device pass for every reviewable content type, not just Video and Images.
   Untested: Documents, Audio, Voice notes, Video notes, GIFs, Stickers,
   Wallpaper, Profile photos. The debug root can hold one dummy file per folder.
12. Internationalisation: strings are extracted (409) and Italian ships, but the
   app is not ready for a third locale — English date formatting, 13 hardcoded
   Compose strings and no completeness gate. Findings, demand evidence and a
   ranked language shortlist are in [`docs/i18n.md`](i18n.md), written
   2026-12-12. Parked: no implementation started, and it needs the two grills
   when it is picked up.
13. A timeout and error state for the first-launch scan stall seen once on 0.9.0.
14. Decide deliberately about Google Play, rather than drifting into it.

## Next

### 0.9.6 — the look (shipped 2026-12-11)

Brief written and grilled 2026-12-11:
[`docs/design/2026-12-build-brief-0.9.6.md`](design/2026-12-build-brief-0.9.6.md).
Build from the brief, not from this list; the list is the shape, the brief is
the spec.

1. Tokens: `#FF8A80` for the danger outline (the label already uses it). Keep
   `#A7B0AC` for muted text; the mock's `#6F7975` was 4.2:1 and must not be
   copied. Keep the neutral outline.
2. First run / "How it works": keep, trash, three days, privacy line. Shown
   once, reachable from Settings.
3. Deck: size as the focal point, caption under the print, 4 dp position bar,
   2:1:2 dock, reclaimable-only footer, no permanent gesture hint.
4. Session summary: one hero reclaimable number, a bytes bar that does not mix
   kept bytes into reclaimable, receipt rows.
5. Quarantine: rows first with days left, purge docked and labelled with the
   deletion, restore returns to New. Thumbnails wait for 0.9.8.
6. Plurals ("1 file"), TalkBack labels on cards and rows, insets, and one shared
   block for loading/empty/error/permission/not-found.
7. Keep the cache clear in the expanded folder with its confirm. No red
   "Delete for good" buttons on the X-ray rows.
8. Video ghost: hide the player surface on every card change and show it only
   on play; `setKeepContentOnPlayerReset(false)`. The old frame currently leaks
   through the cleared poster on video cards.
9. An "Other" row for folders the scanner does not know (`AI Media`), so the
   X-ray total stays honest.
10. Device pass on every reviewable content type, not just Video and Images.
11. Units: the X-ray (and every other size label) divides by 1024 but prints
    "GB"/"MB", while Android Settings, Play Store and other cleaners divide by
    1000. On the reference device the same media read 5.02 GB here and
    5.39 GB there, and every row converts exactly (2.76 GiB is 2.96 GB,
    1.85 GiB is 1.99 GB, 303.5 MiB is 318 MB). Same bytes, mislabelled unit.
    Recommendation: switch the formatter to 1000 so we agree with Settings and
    no longer look like we disagree with other apps; the alternative is to keep
    1024 and relabel GiB/MiB. Display only — no scan, storage or decision logic
    changes, and file counts are unaffected. Confirmed decimal in the 0.9.6
    brief.
12. Refresh the landing page after the release: version, APK size, the filename
    in the signature command, and the screenshots.

F-Droid readiness (stable Gradle, clean `fastlane` captures, changelog
discipline) is a separate track; it does not belong in this brief.

### 0.9.7 — the session flow

Proposal in [`docs/design/2026-12-session-flow.md`](design/2026-12-session-flow.md).
0.9.7 (2026-12-18) shipped the chooser with Oldest first / Largest
first, per-section Review, and the five small follow-ups. Exact copies,
hashing/prep progress, hash caching and the ADR 0004 amendment were cut by
the grills and deferred to 0.9.8 after measuring the reference tree.

1. Chooser before the deck: Oldest first / Largest first / Exact copies. No
   per-mode counts; remember the last choice. Applies at session start; no
   mode switch inside the deck.
2. Preparation for the chosen mode only: reading is indeterminate; sorting is
   instant and gets no fake phase; Exact copies gets a determinate, cancelable
   hash progress. Reuse the read and hashes if the user backs out.
3. Exact copies is a filtered queue within the content type, not an ordering on
   top of the other modes. The duplicate badge stays a passive hint in all
   modes. Cross-type duplicates are out; the badge covers the card case.
4. ADR 0004 amendment: an exact-copy priority as a filtered mode, not a finder,
   groups screen or bulk action.
5. Measure deck open and hash time before adding a scan cache.

Sent first is not in this release: a sent file is a copy, but the original may
not exist, may be re-encoded, or may have come from another device. It waits for
the local-copy pipeline below.

### 0.9.8 — after the flow

1. Quarantine thumbnails and an Open action. Open hands the file to the user's
   chosen app, which covers documents; there is no in-app document viewer.
   Virtualise the list before adding thumbnails.
2. Per-section Review, if wanted: the deck takes a content type, not a section,
   so this needs a queue filter, its own counts and its own Done state.
3. Cross-type duplicate sessions, if wanted: a different queue mixing types.
4. Sent first, only after the local-copy pipeline: MediaStore query outside the
   WhatsApp tree, size prefilter, SHA-256, "Original on this phone" or "No exact
   copy found". Even then, exact matches only; a missing match is not proof.

### Duplicates, the two kinds

- **Within WhatsApp**: exact byte-identical copies, found by size bucket plus
  SHA-256. On demand as the **Exact copies** mode: a filtered queue within the
  content type, named on the card, trashed one at a time. The badge stays a
  passive hint in every mode. This is the 0.9.7 item above.
- **WhatsApp against local storage**: a MediaStore query outside the WhatsApp
  tree, size prefilter, then SHA-256. Shown on the card as "Identical copy:
  <path>" — a hint, never an automatic trash. When there is no local copy,
  offer Save to phone, then the user can trash the WhatsApp one. Exact bytes
  only; re-encoded sends will not match. Approximate/perceptual matching is a
  separate ADR.

Both are exact-hash claims. A shared size is only a candidate filter and is
never shown as a duplicate on its own.

Device note, 2026-12-07:

- A clip sent with WhatsApp's Document picker landed in
  `WhatsApp Documents/Sent/` after upload and was byte-identical to the source.
- The same clip sent through Gallery landed in `WhatsApp Video/Sent/` with
  different bytes, and the received copy was re-encoded again and smaller.

Exact-hash matching therefore covers documents and forwarded files, not ordinary
gallery sends. That is why Save to phone comes first, and why perceptual
matching needs its own decision.

### Later

1. Save to phone: copy a WhatsApp file into the gallery and index it, so the
   WhatsApp copy can be trashed safely. Works without any matching.
2. Identical copy on this phone: MediaStore size prefilter, then SHA-256, shown
   as a hint. Exact bytes only.
3. Sent first, only after 2: the order implies the original exists, and only the
   local-copy check can say whether an exact copy was found. A missing match is
   not proof.
4. Perceptual matching for re-encoded media: only with its own ADR, a measured
   case for it, and a false-positive policy.
5. Cross-storage scanning at all needs its own ADR; ADR 0003 scopes the app to
   WhatsApp media.

Not building: an office document renderer (docx/xlsx/pptx) and Open-with.
PDF preview is rendered in-app with the platform PdfRenderer since 0.9.8
(ADR 0008); office files stay a type tile. Android has no general document
renderer.

## Not planned

- Per-chat, per-group or per-community numbers. The message database is
  unreachable without root; the media tree carries no chat identity.
- `Android/data` access.
- Shizuku. It runs as `shell` and does not unlock anything this app needs.
