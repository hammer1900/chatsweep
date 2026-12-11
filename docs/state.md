# ChatSweep — state

Last verified 2026-12-11. This is the public resumption point; private
measurements and device details stay out of this repository.

## What it is

A WhatsApp media cleaner for Android. It shows where the storage went (X-ray),
lets you review media one file at a time in two piles (New / Revisit) where a
keep is a 90-day lease, and moves trashed files into a quarantine that can be
undone for three days before an automatic purge.

0.9.5, GPL-3.0-or-later, one user-facing permission (All Files Access), no
network access. Media3 merges two normal permissions; no `INTERNET`.

## Release

| | |
|---|---|
| Version | 0.9.6, `versionCode` 9 |
| Tag | `chatsweep-v0.9.6` |
| APK | 6.5 MB, signed `CN=ChatSweep` |
| Releases | <https://github.com/hammer1900/chatsweep/releases> |
| Tests | 79 JVM unit tests |
| Code | ~4,700 lines, package `com.cleansweep.whatsapp` |

0.9.0 and 0.9.1 were published and retired; 0.9.2 through 0.9.6 remain.

The package name and internal namespace still say `cleansweep` on purpose: 0.9.x
already shipped under them, and changing the application id would orphan
installs. Display name, README and store listings say ChatSweep.

## Where we are

0.9.6 is released (2026-12-11): the look, first run, honest totals, decimal
units, the expiry trigger fix and the audit from 0.9.5. The four store
screenshots are pushed to `main`; the README clip still shows 0.9.5. The Orion description was updated on
2026-12-07 for 0.9.5; the 0.9.6 metadata and screenshot update is still to be
filed through the store client, because the listing keeps serving cached
images.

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
feedback. What remains is presentation, the session flow, three known
robustness gaps, and the exact-copy mode.

## Next thread

1. **Orion → 0.9.6.** The live listing still serves the 0.9.5 description,
   size and screenshots. Client flow: app detail → three dots → **App Update
   Request**, one field per request, roughly three hours apart. Description and
   the new behaviour (decimal units, restore to New, expiry on open/return)
   first; then re-file the four image URLs with `?v=2` so the cache drops (filed
   2026-12-11 as #4469). Never a new submission. Template:
   `../store-submission.md`.
2. **Store and site screenshots → 0.9.6 look.** `docs/images/` and the
   `fastlane` captures still show 0.9.5. Recapture from the demo root only,
   record provenance, and publish nothing until the user approves the images.
   The set is four: X-ray, deck video, deck images, quarantine. Settings is
   deliberately dropped because 0.9.6 prints the feedback address on that
   screen; the address must not appear in a store image.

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

Before the signed build, delete `app/build/outputs/apk/release/`. The unsigned
release APK has the same filename as the signed one, so a stale unsigned build
can be uploaded by the glob. After building, `apksigner verify --print-certs`
must print `CN=ChatSweep`.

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
- `XrayActivity` — Compose X-ray: folder sizes, received / sent / private split.
- `deck/` — one file at a time, oldest first; Views plus a Media3 player;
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
numbers. The `fastlane` copies are older real-device captures, not the demo-root
set; they must be replaced before any F-Droid listing uses them, and they remain
in the public history.

### Website

`docs/index.html` is the landing page, served by GitHub Pages from `main` /
`docs` at <https://hammer1900.github.io/chatsweep/>. The repo Website field
points there. It is plain HTML and CSS with no build step. `docs/tokens.css`
holds the palette and the self-hosted fonts in `docs/fonts/` (OFL);
`docs/site.css` holds the page. It reuses all four store screenshots.

Per release, update the version, the APK size, the filename in the signature
command, and replace the screenshots. The page is not generated from this file.
The 2026-12 mockups are not site assets.

## Security

The current audit and its open findings are in [`docs/security.md`](security.md).
Read it before adding a new exported component, a file format, or a quarantine
action.

## Channels

| Channel | State |
|---|---|
| GitHub releases | live, 0.9.6 |
| Orion Store | live since 2026-12-06; 0.9.5 metadata, 0.9.6 requests filed (#4469), awaiting approval |
| IzzyOnDroid | ruled out — see ADR 0005 |
| F-Droid | parked; earliest 2027-03-03; recipe at filing |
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

## Open work

Ranked roughly by value:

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
   New/Revisit. The New/Revisit row, size/date line and video scrubber do not
   move. Future release; not built.
3. Deck drag feedback: drop the TRASH/KEEP text stamps that fade over the card
   (`trashStamp`, `keepStamp`) and show a glow frame around the media instead —
   red for trash (drag left), green for keep (drag right), opacity following the
   drag strength as the stamps do now. Frame follows the card's corner radius;
   no text over the media. Colour is not the only cue: the dock labels and the
   REJECT/CONFIRM haptics stay. Future release; not built.
4. An "Other" row in the X-ray when the known folders do not add up to the
   directory total. `AI Media` / `WhatsApp AI Media` are on the reference device
   and are not in the scanner.
5. All Files Access: fixed 2026-12-07 (`0972294`). A cold launch is gated by
   the X-ray; the deck now shows a permission state instead of a false "caught
   up", and the X-ray re-reads the grant on resume. Ships in 0.9.6.
6. Device pass for every reviewable content type, not just Video and Images.
   Untested: Documents, Audio, Voice notes, Video notes, GIFs, Stickers,
   Wallpaper, Profile photos. The debug root can hold one dummy file per folder.
7. Internationalisation: strings are still hardcoded in Kotlin.
8. A timeout and error state for the first-launch scan stall seen once on 0.9.0.
9. Decide deliberately about Google Play, rather than drifting into it.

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
Not approved; needs a brief and the two grills.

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

Not building: an in-app document viewer or PDF renderer. Open-with is the
honest answer, and Android has no general document renderer.

## Not planned

- Per-chat, per-group or per-community numbers. The message database is
  unreachable without root; the media tree carries no chat identity.
- `Android/data` access.
- Shizuku. It runs as `shell` and does not unlock anything this app needs.
