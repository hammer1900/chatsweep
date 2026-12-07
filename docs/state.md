# ChatSweep — state

Last verified 2026-12-06. This is the public resumption point; private
measurements and device details stay out of this repository.

## What it is

A WhatsApp media cleaner for Android. It shows where the storage went (X-ray),
lets you review media one file at a time in two piles (New / Revisit) where a
keep is a 90-day lease, and moves trashed files into a quarantine that can be
undone for three days before an automatic purge.

0.9.3, GPL-3.0-or-later, one user-facing permission (All Files Access), no
network access. Media3 merges two normal permissions; no `INTERNET`.

## Release

| | |
|---|---|
| Version | 0.9.4, `versionCode` 7 |
| Tag | `chatsweep-v0.9.4` |
| APK | 6.2 MB, signed `CN=ChatSweep` |
| Releases | <https://github.com/hammer1900/chatsweep/releases> |
| Tests | 52 JVM unit tests |
| Code | ~2,900 lines, package `com.cleansweep.whatsapp` |

0.9.0 and 0.9.1 were published and retired; 0.9.2, 0.9.3 and 0.9.4 remain. The
0.9.3 release APK was installed over 0.9.2 and launched, and its debug build
carries the demo harness used for device checks.

The package name and internal namespace still say `cleansweep` on purpose: 0.9.x
already shipped under them, and changing the application id would orphan
installs. Display name, README and store listings say ChatSweep.

## Where we are

0.9.4 is released: the security fixes, undo for keeps, and the audit itself are
public together. `docs/security.md` is the work list; finding 4 is partial and
finding 15 remains open.

Next is 0.9.5: duplicates first, quarantine thumbnails and Open, the scan
measurement. Feedback and the local crash note are implemented in the working
tree (ADR 0007). The new icon, screenshots and README clip are pushed to `main`;
the live listing refreshes from those raw files, but the APK is still 0.9.4.

## Build

```sh
export ANDROID_HOME=~/Android/Sdk
./gradlew testDebugUnitTest assembleDebug
./gradlew assembleRelease          # needs the signing properties file
```

JDK 17 toolchain, SDK platform 36. Release signing is read from
`~/.android/chatsweep-signing.properties`; without it the release build is
unsigned, which is what F-Droid expects.

## Release ritual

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

The five store screenshots and the README clip are captured from `demo-media/`
on the debug demo root, so they contain no real media or storage numbers.

## Security

The current audit and its open findings are in [`docs/security.md`](security.md).
Read it before adding a new exported component, a file format, or a quarantine
action.

## Channels

| Channel | State |
|---|---|
| GitHub releases | live, 0.9.4 |
| Orion Store | live since 2026-12-06, issue #4035 closed |
| F-Droid | application due after 2027-03-03 |
| Google Play | not attempted; needs a `MANAGE_EXTERNAL_STORAGE` declaration |

Orion serves the five screenshots from `main/docs/images/`, so replacing those
files updates the live listing without any request. Other metadata — description,
size, fields — is changed from the Orion Store client: open ChatSweep's app
detail, use the three-dot menu, and choose **App Update Request**. That files a
pre-filled issue with an automation payload; the maintainer applies `approved`
and runs the workflow. Do not open a manual "App Update" issue or a second
submission.

Orion mechanics and the submission JSON template live in `../store-submission.md`.

## Open work

Ranked roughly by value:

1. An "Other" row in the X-ray when the known folders do not add up to the
   directory total.
2. Internationalisation: strings are still hardcoded in Kotlin.
3. A timeout and error state for the first-launch scan stall seen once on 0.9.0.
4. Decide deliberately about Google Play, rather than drifting into it.
5. Re-record the README clip with `demo-media/` stock; the current clip uses
   generated gradients.

## Next

### 0.9.5 — features (next)

1. Duplicates first. At deck load, bucket the folder by size and SHA-256 the
   buckets with two or more files, plus any file whose size matches a kept one.
   Exact duplicates sort ahead of the rest within the New pile, oldest first, so
   the extra copies are the ones proposed for trashing. Cache hashes by
   path + size + modified time. No groups screen, no bulk action; ADR 0004 needs
   an amendment that allows an exact-duplicate priority, not a finder.
2. Quarantine thumbnails and an Open action. Open hands the file to the user's
   chosen app, which covers documents; there is no in-app document viewer.
   Virtualise the list before adding thumbnails.
3. Measure how long the deck takes to open before adding a scan cache. If it is
   fast, fix the two real bugs instead: the X-ray does not refresh on return,
   and the deck never checks All Files Access.
4. Feedback and a local crash note: mailto draft plus Copy behind one preview,
   diagnostics with no filenames or paths, class-only crash trace, deleted after
   one prompt.
5. Push the regenerated screenshots and README clip, both captured from
   `demo-media/` on the debug demo root. Then prepare the next submission to
   fix the listing text (it still says "one permission" and does not mention the
   three-day window). Do not edit the closed issue #4035.

### Duplicates, the two kinds

- **Within WhatsApp**: exact byte-identical copies, found by size bucket plus
  SHA-256. Detected before review, surfaced first, named on the card, trashed
  one at a time. This is the 0.9.5 item above.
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
