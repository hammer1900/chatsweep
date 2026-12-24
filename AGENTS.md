# ChatSweep — agent instructions

Cross-app rules (push consent, secrets, public-repo privacy, store process) are
in `../AGENTS.md`. They are not repeated here.

Test phone access — the phone is on Wi-Fi (not USB), `adb devices` starts
empty, and the SDK adb must be pinned — read [`../phone-access.md`](../phone-access.md)
before saying there is no device.

## Identity

- A WhatsApp media cleaner for Android: an X-ray of where the storage went, a
  one-file-at-a-time deck where a keep is a 90-day lease, and a quarantine that
  can be undone for three days before it purges itself.
- Package id: `io.github.hammer1900.chatsweep`. Permanent since 0.9.0.
- Repo: <https://github.com/hammer1900/chatsweep> · GPL-3.0-or-later ·
  minSdk 30, compile/target SDK 36.
- Current version: 0.9.8, tag `chatsweep-v0.9.8`, `versionCode` 11.

## Status

Shipped as a signed 0.9.8 on GitHub releases. The Orion listing went live on
2026-12-06 (issue #4035 closed). IzzyOnDroid is ruled out by its AI-code policy;
F-Droid is parked until after 2027-03-03 (ADR 0005). Detail, including the
release ritual and channel states, is in [`docs/state.md`](docs/state.md).

## Grill policy

- Per `../AGENTS.md` (user instruction 2026-12-10): no local grill agents.
  Two web-only grillers — Qwen
  (domain/UX/scope) and DeepSeek (build/Android-mechanics). Prompts are
  dropped in chat, self-contained (they have no repo access: same context
  block, per-agent job card); the user couriers prompts and pastes answers
  back. Run only when the user explicitly asks.
- The local skill's moves live in the prompt template, not in agents: ask the
  whole frontier in one round, recommendations in ❓/➡️ form worded so "yes"
  accepts, facts verified locally against the repo (never taken from the web
  on faith), decisions left to the user. The rounds loop runs here: prompt →
  pasted answers → local reconcile (keep what's solid, push back with
  evidence) → decisions recorded in `docs/state.md` (+ glossary/ADRs as
  touched) → next round. All local work and all building stays here.

## Build and verify

- Core flow: scan → X-ray → review deck (keep/trash) → session summary →
  quarantine restore/purge.
- Expected permissions: `android.permission.MANAGE_EXTERNAL_STORAGE`,
  `android.permission.ACCESS_NETWORK_STATE`, `android.permission.WAKE_LOCK`; no
  `INTERNET` (last release 0.9.7).

```sh
export ANDROID_HOME=~/Android/Sdk
./gradlew testDebugUnitTest assembleDebug     # ~3 min from cold
```

Green means 93 JVM unit tests pass. The debug APK is
`app/build/outputs/apk/debug/chatsweep-v0.9.8-debug-debug.apk` and carries an
`applicationIdSuffix` of `.debug`, so it installs alongside the release.

A signed `assembleRelease` needs the signing material below; without it the
release variant is unsigned and installs nowhere. It is slower (3–9 min) and
only needed for a release.

Device-level checks (folder scanning, quarantine purge, the video player) need
the test phone (reach it per [`../phone-access.md`](../phone-access.md)); nothing
in the JVM suite covers them.

- **Phone pass hygiene — TECNO KJ6 colour-correction shortcut (owner,
  2026-12-18).** First thing on every phone touch: record the current
  accessibility shortcut state, then turn off TECNO's colour-correction
  floating shortcut (the pencil icon, an Accessibility floating button targeting
  `com.android.server.accessibility/Daltonizer`). It sits over top-right app
  controls and can turn the whole screen grayscale, so never test or screenshot
  with it on. Save the original values, then:
  `settings get secure accessibility_button_targets` (expect
  `com.android.server.accessibility/Daltonizer`) and
  `settings get secure accessibility_button_mode` (expect `1`); clear the target
  with `settings delete secure accessibility_button_targets`. Confirm
  `accessibility_display_daltonizer_enabled=0` and that the SystemUI
  `NAVIGATION_BAR_PANEL` overlay window is gone. When the phone work is done,
  restore the shortcut exactly as it was:
  `settings put secure accessibility_button_targets com.android.server.accessibility/Daltonizer`
  (and the saved mode, normally `1`). Leave the phone as found.
- **Agent stay-awake over adb — no Coffee/tile app needed (verified
  2026-12-22, TECNO KJ6 Android 13).** For long agent-driven phone sessions
  (builds/installs, UI flows, screenshot passes): leave the phone **unlocked**,
  face up and untouched, record the current timeout
  (`settings get system screen_off_timeout`, normally `30000`), then raise it:
  `settings put system screen_off_timeout 3600000` (1 h in ms). Verified live:
  unlocked + untouched stayed `mWakefulness=Awake` at every 15 s sample for
  3 minutes. **Locked is different:** secure-locked and woken by shell, HiOS
  ignores the timeout and forces sleep in ~5 s (`Dozing` ~6 s, `Asleep` ~8 s,
  proximity/face-down ruled out), and `svc power stayon` does nothing while
  unplugged (`mIsPowered=false`) — adb cannot dismiss a secure lockscreen, so
  if the phone locks mid-session the owner must unlock it. While plugged in,
  `svc power stayon usb` is the tethered alternative. At session end, restore
  the recorded timeout (and `svc power stayon false` if it was changed); if a
  previous session died leaving `3600000` behind, restore `30000` instead and
  say so. Never leave the raised timeout behind.

The debug build exports the deck and accepts `--es root <dir>` (release ignores
both), so it can review a throwaway tree instead of real media:

```sh
adb shell am start -n <pkg>.debug/com.cleansweep.whatsapp.deck.DeckActivity \
  --es root /sdcard/Movies/ChatSweepTest --es folder VIDEO
```

The tree must mirror WhatsApp's layout, e.g. `WhatsApp Video/Sent/`.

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

- Follow the tiered QA policy and release order in [`../AGENTS.md`](../AGENTS.md).
- Before the signed build, delete `app/build/outputs/apk/release/` so a stale
  unsigned build cannot be uploaded. `apksigner verify --print-certs` must
  print `CN=ChatSweep`.
- Bump `versionCode` and `versionName` together in `app/build.gradle.kts`; tag
  `chatsweep-vX.Y.Z` and push one tag by name (never `git push --tags`); attach
  the signed release APK (`app/build/outputs/apk/release/*.apk`) to the GitHub
  release.

The `chatsweep-` prefix exists only because the fork imported CleanSweep's
`v0.9.x` tags. A future app without that history uses plain `vX.Y.Z`. A pushed
tag or release is immutable.

`origin` is the GitHub repo. `upstream` is LoopOtto/CleanSweep and is a
reference only; do not merge its tree back.

## Store channels

- **GitHub releases:** live, 0.9.8.
- **Orion:** live since 2026-12-06, issue #4035 closed. `releaseKeyword` is
  `"apk"`; the listing auto-tracks the latest GitHub release
  (`downloadUrl: "#"`, `version`/`latestVersion` `"Latest"`), so a GitHub
  release needs no Orion action. Metadata updates use the client's App Update
  Request (app detail → three dots), not a new submission, and only when the
  owner explicitly asks. Process and JSON template: `../store-submission.md`.
- **IzzyOnDroid:** ruled out; its policy excludes AI-generated code. See ADR
  0005.
- **F-Droid:** parked; earliest 2027-03-03 (three-month activity clock started
  2026-12-03). Recipe is written at filing, not before.
- **Google Play:** not attempted. Needs a `MANAGE_EXTERNAL_STORAGE` declaration.

## Code map

`com.cleansweep.whatsapp` (package name kept for diff continuity with upstream):

- `ChatSweepApp.kt` — application start; runs the quarantine sweep.
- `XrayActivity.kt` — Compose X-ray.
- `deck/` — deck review, Views + Media3 player, `SessionTally` for the summary.
- `quarantine/` — quarantine list, restore, three-day expiry.
- `settings/` — settings.
- `decisions/` — `DecisionStore`, `DuplicateIndex`, `FileHash`.
- `diagnostics/` — feedback draft, redaction, crash note.
- `WhatsAppScanner.kt`, `WhatsAppStorage.kt`, `CacheCleaner.kt`.
- `ui/` — palette and view styling.

ADRs are in `docs/adr/`; domain language is in `GLOSSARY.md`.

## Known traps

- **Any screenshot is cropped to the app window before it is kept.** The status
  bar leaks the carrier, SIM, Wi-Fi name, battery and clock; never keep, show
  or paste the top strip. On the 1080-wide phone:
  `adb exec-out screencap -p > raw.png && convert raw.png -gravity North -chop 0x140 shot.png`.
  Check it by eye; a remaining strip means crop more. Store screenshots follow
  the same rule.
- **Never screenshot the real record.** Replace real media/messages with a
  generated demo tree, capture that, then restore the real file byte for byte
  and compare the checksum. Captures stay generated demo data only.
- Per-chat and per-contact numbers are impossible: the message database is in
  `/data/data/com.whatsapp`, behind scoped storage. Do not promise them.
- `Android/data` is off limits.
- All Files Access is a single global toggle; when it is off the scanner finds
  nothing, and the app must say so rather than show an empty X-ray.
- The phone's window background is `#1B1B1F`; short screens need the
  `ChatSweep.Window` theme or a lighter band shows below the content.
- The Gradle `namespace` is `com.cleansweep`, while the Kotlin packages are
  `com.cleansweep.whatsapp`. Manifest components must therefore be fully
  qualified; a relative `.Name` resolves against the wrong package and crashes
  at launch, which no JVM test or `assembleDebug` catches.
- The 0.9.0 first-launch scan stalled once at "Scanning…" with 0% CPU and never
  reproduced. If it happens again, add a timeout and an error state instead of
  retrying blind.
- The signed and unsigned release outputs share
  `chatsweep-v<version>-release.apk`. Delete `app/build/outputs/apk/release/`
  before the signed build and verify `apksigner` prints `CN=ChatSweep`; a stale
  unsigned APK installs nowhere.
- `gradle-wrapper.properties` pins a Gradle milestone. F-Droid's policy
  disallows some pre-release toolchains; use a stable 8.14.x (8.14.7 tested)
  before the F-Droid build.

## Do not

- Add network access, analytics, ads, or a new permission without asking. The
  app asks for exactly one permission of its own
  (`MANAGE_EXTERNAL_STORAGE`); Media3 merges `ACCESS_NETWORK_STATE` and
  `WAKE_LOCK` into the manifest, so never claim the merged manifest has one.
- Delete media without a confirmation, except the quarantine expiry: a trashed
  file becomes permanent after three days, announced in the UI. The red purge is
  the only irreversible action the user starts.
- Publish screenshots containing real personal media. Store assets use generated
  demo content or the licensed stock in `demo-media/`, with provenance in
  `demo-media/CREDITS.md`. Never personal media.
