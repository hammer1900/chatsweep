# ChatSweep — state

Last verified 2026-12-08. This is the public resumption point; private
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
| Version | 0.9.5, `versionCode` 8 |
| Tag | `chatsweep-v0.9.5` |
| APK | 6.3 MB, signed `CN=ChatSweep` |
| Releases | <https://github.com/hammer1900/chatsweep/releases> |
| Tests | 65 JVM unit tests |
| Code | ~3,400 lines, package `com.cleansweep.whatsapp` |

0.9.0 and 0.9.1 were published and retired; 0.9.2 through 0.9.5 remain.

The package name and internal namespace still say `cleansweep` on purpose: 0.9.x
already shipped under them, and changing the application id would orphan
installs. Display name, README and store listings say ChatSweep.

## Where we are

0.9.5 is released: new icon, feedback draft, local crash note, and the audit
from 0.9.4. The store screenshots and README clip are pushed to `main`. The
description update was applied on 2026-12-07; the screenshot update is still to
be filed through the store client, because the listing keeps serving the cached
images.

On 2026-12-07 we reviewed Claude's redesign and the screens it generated. The
review recommends the direction; the mockups are not a build spec. The working
plan is 0.9.6 appearance-and-copy, with duplicates-first in 0.9.7. The review,
the things not to copy, and the two open decisions are in
[`docs/design/2026-12-review.md`](design/2026-12-review.md).

On 2026-12-08 the F-Droid path was reviewed. IzzyOnDroid is out (ADR 0005).
F-Droid has no AI policy, but the submission is parked until after 2027-03-03;
the app stays Orion/GitHub-first and no user-facing change is made for F-Droid
today.

The app's core loop works: scan, deck, quarantine, expiry, restore, undo,
feedback. What remains is presentation, three known robustness gaps, and the
duplicate ordering.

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

- `ChatSweepApp` — process start; runs the quarantine expiry sweep.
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

The five `docs/images/` store screenshots and the README clip are captured from
`demo-media/` on the debug demo root, so they contain no real media or storage
numbers. The `fastlane` copies are older real-device captures, not the demo-root
set; they must be replaced before any F-Droid listing uses them, and they remain
in the public history.

## Security

The current audit and its open findings are in [`docs/security.md`](security.md).
Read it before adding a new exported component, a file format, or a quarantine
action.

## Channels

| Channel | State |
|---|---|
| GitHub releases | live, 0.9.5 |
| Orion Store | live since 2026-12-06, issue #4035 closed |
| IzzyOnDroid | ruled out — see ADR 0005 |
| F-Droid | parked; earliest 2027-03-03; recipe at filing |
| Google Play | not attempted; needs a `MANAGE_EXTERNAL_STORAGE` declaration |

F-Droid readiness is a background track: stable Gradle (8.14.7), clean
`fastlane` captures, changelog discipline. No `fdroiddata` recipe, RFP or
reproducible-build work until filing.

Orion serves the five screenshots from `main/docs/images/`. Replacing those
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
now carries the 0.9.5 text. The screenshot update is not filed yet: the five
URLs need a `?v=2` query so the store stops serving the cached images. File it
through the client when the phone is back. One field per request, and roughly
three hours between requests.

Orion mechanics and the submission JSON template live in `../store-submission.md`.

## Open work

Ranked roughly by value:

1. An "Other" row in the X-ray when the known folders do not add up to the
   directory total.
2. All Files Access: fixed 2026-12-07 (`0972294`). A cold launch is gated by
   the X-ray; the deck now shows a permission state instead of a false "caught
   up", and the X-ray re-reads the grant on resume. Ships in 0.9.6.
3. Internationalisation: strings are still hardcoded in Kotlin.
4. A timeout and error state for the first-launch scan stall seen once on 0.9.0.
5. Decide deliberately about Google Play, rather than drifting into it.

## Next

### 0.9.6 — appearance and copy (next)

Not started. It needs a build brief and the two grills required before a
non-trivial change, and the two decisions in the review closed first: restore
semantics and cache clear.

1. Tokens: `#FF8A80` for the danger outline (the label already uses it), stop
   using `#6F7975` for text (4.2:1), keep the neutral outline.
2. First run / "How it works": keep, trash, three days, privacy line. Shown
   once, reachable from Settings.
3. Deck: size as the focal point, caption under the print, 4 dp position bar,
   2:1:2 dock, reclaimable-only footer, no permanent gesture hint.
4. Session summary: one hero reclaimable number, a bytes bar that does not mix
   kept bytes into reclaimable, receipt rows.
5. Quarantine: rows first with days left, purge docked and labelled with the
   deletion, restore returns to New. Thumbnails wait for 0.9.7.
6. Plurals ("1 file"), TalkBack labels on cards and rows, insets, and one shared
   block for loading/empty/error/permission/not-found.
7. Keep the cache clear in the expanded folder with its confirm. No red
   "Delete for good" buttons on the X-ray rows.

F-Droid readiness (stable Gradle, clean `fastlane` captures, changelog
discipline) is a separate track; it does not belong in this brief.

### 0.9.7 — features

1. Duplicates first. At deck load, bucket the folder by size and SHA-256 the
   buckets with two or more files, plus any file whose size matches a kept one.
   Exact duplicates sort ahead of the rest within the New pile, oldest first, so
   the extra copies are the ones proposed for trashing. Cache hashes by
   path + size + modified time. No groups screen, no bulk action; ADR 0004 needs
   an amendment that allows an exact-duplicate priority, not a finder.
2. Quarantine thumbnails and an Open action. Open hands the file to the user's
   chosen app, which covers documents; there is no in-app document viewer.
   Virtualise the list before adding thumbnails.
3. Per-section Review, if wanted: the deck currently takes a media folder, not a
   section, so this needs a queue filter, its own counts and its own Done state.
4. Measure how long the deck takes to open before adding a scan cache. If it is
   fast, fix the two known bugs instead (see Open work).

### Duplicates, the two kinds

- **Within WhatsApp**: exact byte-identical copies, found by size bucket plus
  SHA-256. Detected before review, surfaced first, named on the card, trashed
  one at a time. This is the 0.9.7 item above.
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

### After the features release

1. Save to phone: copy a WhatsApp file into the gallery and index it, so the
   WhatsApp copy can be trashed safely. Works without any matching.
2. Identical copy on this phone: MediaStore size prefilter, then SHA-256, shown
   as a hint. Exact bytes only.
3. Perceptual matching for re-encoded media: only with its own ADR, a measured
   case for it, and a false-positive policy.
4. Cross-storage scanning at all needs its own ADR; ADR 0003 scopes the app to
   WhatsApp media.

Not building: an in-app document viewer or PDF renderer. Open-with is the
honest answer, and Android has no general document renderer.

## Not planned

- Per-chat numbers. The message database is unreachable without root.
- `Android/data` access.
- Shizuku. It runs as `shell` and does not unlock anything this app needs.
