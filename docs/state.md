# ChatSweep — state

Last verified 2026-12-05. This is the public resumption point; private
measurements and device details stay out of this repository.

## What it is

A WhatsApp media cleaner for Android. It shows where the storage went (X-ray),
lets you review media one file at a time in two piles (New / Revisit) where a
keep is a 90-day lease, and moves trashed files into a quarantine that can be
undone for 24 hours.

0.9.2, GPL-3.0-or-later, one permission (`MANAGE_EXTERNAL_STORAGE`), no network
access.

## Release

| | |
|---|---|
| Version | 0.9.2, `versionCode` 5 |
| Tag | `chatsweep-v0.9.2` |
| APK | 6.2 MB, signed `CN=ChatSweep` |
| Releases | <https://github.com/hammer1900/chatsweep/releases> |
| Tests | 27 JVM unit tests, all green |
| Code | ~2,200 lines, package `com.cleansweep.whatsapp` |

0.9.0 and 0.9.1 were published and retired; one release exists.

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

- `XrayActivity` — Compose X-ray: folder sizes, received / sent / private split.
- `deck/` — one file at a time, oldest first; Views plus a Media3 player.
- `quarantine/` — trashed files, undo for 24 hours, manual purge.
- `settings/` — settings.
- `decisions/` — `DecisionStore`, `DuplicateIndex`, `FileHash`.
- `WhatsAppScanner`, `WhatsAppStorage`, `CacheCleaner`.
- `ui/` — palette and view styling.

Durable decisions are in `docs/adr/`; domain language is in `GLOSSARY.md`.

## Channels

| Channel | State |
|---|---|
| GitHub releases | live, 0.9.2 |
| Orion Store | submission issue #4035, awaiting batch approval |
| F-Droid | application due after 2027-03-03 |
| Google Play | not attempted; needs a `MANAGE_EXTERNAL_STORAGE` declaration |

Orion mechanics and the submission JSON template live in `../store-submission.md`.

## Open work

Ranked roughly by value:

1. A session summary: kept / trashed / bytes moved. Today the app just backs
   out, with no scoreboard.
2. An "Other" row in the X-ray when the known folders do not add up to the
   directory total.
3. Internationalisation: strings are still hardcoded in Kotlin.
4. A timeout and error state for the first-launch scan stall seen once on 0.9.0.
5. Decide deliberately about Google Play, rather than drifting into it.

## Not planned

- Per-chat numbers. The message database is unreachable without root.
- `Android/data` access.
- Shizuku. It runs as `shell` and does not unlock anything this app needs.
