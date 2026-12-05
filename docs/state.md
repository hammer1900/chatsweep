# ChatSweep — state

Last verified 2026-12-05. This is the public resumption point; private
measurements and device details stay out of this repository.

## What it is

A WhatsApp media cleaner for Android. It shows where the storage went (X-ray),
lets you review media one file at a time in two piles (New / Revisit) where a
keep is a 90-day lease, and moves trashed files into a quarantine that can be
undone for three days before an automatic purge.

0.9.3, GPL-3.0-or-later, one permission (`MANAGE_EXTERNAL_STORAGE`), no network
access.

## Release

| | |
|---|---|
| Version | 0.9.3, `versionCode` 6 |
| Tag | `chatsweep-v0.9.3` |
| APK | 6.2 MB, signed `CN=ChatSweep` |
| Releases | <https://github.com/hammer1900/chatsweep/releases> |
| Tests | 39 JVM unit tests |
| Code | ~2,600 lines, package `com.cleansweep.whatsapp` |

0.9.0 and 0.9.1 were published and retired; 0.9.2 and 0.9.3 remain.

The package name and internal namespace still say `cleansweep` on purpose: 0.9.x
already shipped under them, and changing the application id would orphan
installs. Display name, README and store listings say ChatSweep.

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

## Structure

- `ChatSweepApp` — process start; runs the quarantine expiry sweep.
- `XrayActivity` — Compose X-ray: folder sizes, received / sent / private split.
- `deck/` — one file at a time, oldest first; Views plus a Media3 player;
  `SessionTally` feeds the Done summary.
- `quarantine/` — trashed files, restore, automatic purge after three days.
- `settings/` — settings.
- `decisions/` — `DecisionStore`, `DuplicateIndex`, `FileHash`.
- `WhatsAppScanner`, `WhatsAppStorage`, `CacheCleaner`.
- `ui/` — palette and view styling.

Durable decisions are in `docs/adr/`; domain language is in `GLOSSARY.md`.

## Channels

| Channel | State |
|---|---|
| GitHub releases | live, 0.9.3 |
| Orion Store | submission issue #4035, awaiting batch approval |
| F-Droid | application due after 2027-03-03 |
| Google Play | not attempted; needs a `MANAGE_EXTERNAL_STORAGE` declaration |

Orion mechanics and the submission JSON template live in `../store-submission.md`.

## Open work

Ranked roughly by value:

1. An "Other" row in the X-ray when the known folders do not add up to the
   directory total.
2. Internationalisation: strings are still hardcoded in Kotlin.
3. A timeout and error state for the first-launch scan stall seen once on 0.9.0.
4. Decide deliberately about Google Play, rather than drifting into it.
5. Regenerate the store screenshots; the Quarantine shot still shows "24 h".

## Next

0.9.4 candidates, in order:

1. Undo for keeps, with duplicate-index revocation by path.
2. Quarantine thumbnails and an Open action; virtualise that list first.
3. Measure the deck open before adding a scan cache; regardless, the deck
   needs the All Files Access check the X-ray already has.

Deferred: a document viewer, and cross-storage matching against the phone's own
gallery.

## Not planned

- Per-chat numbers. The message database is unreachable without root.
- `Android/data` access.
- Shizuku. It runs as `shell` and does not unlock anything this app needs.
