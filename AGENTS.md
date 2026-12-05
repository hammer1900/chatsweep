# ChatSweep — agent instructions

Cross-app rules (push consent, secrets, public-repo privacy, store process) are
in `../AGENTS.md`. They are not repeated here.

## Identity

- A WhatsApp media cleaner for Android: an X-ray of where the storage went, a
  one-file-at-a-time deck where a keep is a 90-day lease, and a quarantine that
  can be undone for 24 hours.
- Package id: `io.github.hammer1900.chatsweep`. Permanent since 0.9.0.
- Repo: <https://github.com/hammer1900/chatsweep> · GPL-3.0-or-later ·
  minSdk 30, compile/target SDK 36.
- Current version: 0.9.2, tag `chatsweep-v0.9.2`, `versionCode` 5.

## Status

Shipped as a signed 0.9.2 on GitHub releases. Orion submission is pending;
F-Droid becomes available after 2027-03-03. Detail, including the release
ritual and channel states, is in [`docs/state.md`](docs/state.md).

## Build and verify

```sh
export ANDROID_HOME=~/Android/Sdk
./gradlew testDebugUnitTest assembleDebug     # ~3 min from cold
```

Green means 27 JVM unit tests pass. The debug APK is
`app/build/outputs/apk/debug/chatsweep-v0.9.2-debug.apk` and carries an
`applicationIdSuffix` of `.debug`, so it installs alongside the release.

`./gradlew assembleRelease` needs the signing material below. It is slower
(3–9 min) and only needed for a release.

Device-level checks (folder scanning, quarantine purge, the video player) need
the test phone; nothing in the JVM suite covers them.

## Signing

- Keystore: `~/.android/chatsweep.jks`. Secrets:
  `~/.android/chatsweep-signing.properties` (chmod 600, keys `storeFile`,
  `storePassword`, `keyAlias`, `keyPassword`).
- The build reads the properties file only if it exists; without it the release
  variant is unsigned. That is what F-Droid wants. Do not invent a key to make
  a release build "work".
- Never generate, replace or export the release key without asking. Losing it
  means the app can never be updated, only uninstalled and reinstalled.

## Release

1. Bump `versionCode` and `versionName` together in `app/build.gradle.kts`.
2. Tag and push one tag by name; never `git push --tags`:

   ```sh
   git tag -a chatsweep-vX.Y.Z -m "ChatSweep X.Y.Z"
   git push origin chatsweep-vX.Y.Z
   ```

3. Create the release with the APK attached:

   ```sh
   gh release create chatsweep-vX.Y.Z app/build/outputs/apk/release/*.apk \
     --repo hammer1900/chatsweep --title "ChatSweep X.Y.Z" --notes-file <notes>
   ```

The `chatsweep-` prefix exists only because the fork imported CleanSweep's
`v0.9.x` tags. A future app without that history uses plain `vX.Y.Z`. A pushed
tag or release is immutable.

`origin` is the GitHub repo. `upstream` is LoopOtto/CleanSweep and is a
reference only; do not merge its tree back.

## Store channels

- **GitHub releases:** live, 0.9.2.
- **Orion:** issue #4035, awaiting batch approval. `releaseKeyword` is `"apk"`.
  Process and JSON template: `../store-submission.md`.
- **F-Droid:** application due after 2027-03-03 (three-month activity clock
  started 2026-12-03).
- **Google Play:** not attempted. Needs a `MANAGE_EXTERNAL_STORAGE` declaration.

## Code map

`com.cleansweep.whatsapp` (package name kept for diff continuity with upstream):

- `XrayActivity.kt` — Compose X-ray.
- `deck/` — deck review, Views + Media3 player.
- `quarantine/` — quarantine list and purge.
- `settings/` — settings.
- `decisions/` — `DecisionStore`, `DuplicateIndex`, `FileHash`.
- `WhatsAppScanner.kt`, `WhatsAppStorage.kt`, `CacheCleaner.kt`.
- `ui/` — palette and view styling.

ADRs are in `docs/adr/`; domain language is in `GLOSSARY.md`.

## Known traps

- Per-chat and per-contact numbers are impossible: the message database is in
  `/data/data/com.whatsapp`, behind scoped storage. Do not promise them.
- `Android/data` is off limits.
- All Files Access is a single global toggle; when it is off the scanner finds
  nothing, and the app must say so rather than show an empty X-ray.
- The phone's window background is `#1B1B1F`; short screens need the
  `ChatSweep.Window` theme or a lighter band shows below the content.
- The 0.9.0 first-launch scan stalled once at "Scanning…" with 0% CPU and never
  reproduced. If it happens again, add a timeout and an error state instead of
  retrying blind.

## Do not

- Add network access, analytics, ads, or a new permission without asking. The
  app declares exactly one permission (`MANAGE_EXTERNAL_STORAGE`).
- Delete media without a confirmation, or make the purge anything other than
  the one red, irreversible action.
- Publish screenshots containing real personal media. Store assets use
  generated demo content only.
