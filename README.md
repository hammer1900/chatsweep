# ChatSweep

A storage cleaner for WhatsApp media on Android. It shows where the space went,
then lets you clear it one file at a time, without guessing.

[![Release](https://img.shields.io/github/v/release/hammer1900/chatsweep?label=release)](https://github.com/hammer1900/chatsweep/releases/latest)
[![License](https://img.shields.io/github/license/hammer1900/chatsweep?label=license)](LICENSE)
[![Platform](https://img.shields.io/badge/Android-11%2B-3DDC84?logo=android&logoColor=white)](#install)

[**Install from Orion Store**](https://orionstore.pages.dev)
· [latest APK](https://github.com/hammer1900/chatsweep/releases/latest)
· Android 11+ · 6.6 MB · signed

![ChatSweep](docs/images/hero.png)

## What it looks like

| X-ray | Deck | Quarantine |
|---|---|---|
| ![X-ray](docs/images/01-xray.png) | ![Deck](docs/images/02-deck-video.png) | ![Quarantine](docs/images/04-quarantine.png) |

**Status:** 0.9.7, signed release on GitHub. Website:
<https://hammer1900.github.io/chatsweep/>. Orion listing is live; F-Droid is
planned after 2027-03-03. Current state, build and release ritual:
[`docs/state.md`](docs/state.md).

## Install

**Orion Store** is the easiest way: install the store from
<https://orionstore.pages.dev>, find ChatSweep, and it updates itself from this
repository's releases. No account, no Play Store.

Or download the signed APK from the
[latest release](https://github.com/hammer1900/chatsweep/releases/latest).
Android 11 or newer; no Play Store, no account.

The release is signed by `CN=ChatSweep`. To check a download:

```sh
apksigner verify --print-certs chatsweep-v0.9.7-release.apk
```

## See it move

[![Deck demo](docs/images/deck-demo.gif)](docs/images/deck-demo.mp4)

Drag left to trash, right to keep, tap to play. Done shows what the visit did.
The clip uses generated demo media, not anyone's files.

## What it does

- **X-ray** — ranks WhatsApp's media folders by size, and shows how each splits
  into received / sent / private. Each non-empty section can start its own
  review, with the whole folder still one tap away. Read-only for media; cache
  folders can be cleared after a confirmation.
- **Deck** — one file at a time, **Oldest first** or **Largest first**. Drag
  left to trash, right to keep (a red or green frame follows the drag), tap to
  play. Two piles: files you have not seen, and files whose keep has expired.
  Done shows what the visit did.
- **Quarantine** — trashed files are moved here, not deleted. Undo puts them
  back; anything older than three days is deleted automatically the next time
  the app starts, or you can purge now.

A keep is a 90-day lease, not a promise. Old keeps come back for re-approval in
the Revisit pile, oldest first, so the archive stays honest without nagging you.

## What it will never do

- Show per-chat numbers. They live in WhatsApp's message database, which is
  behind scoped storage. No root, no lie.
- Touch `Android/data`. Scoped storage blocks it, and that is where the message
  database lives.
- Delete anything without a deliberate action. The red purge and the cache clear
  are the only irreversible actions you start, and both ask first; a trashed
  file ages out after three days.
- Send files or diagnostics anywhere on its own. It has no internet permission;
  feedback is a draft your mail app sends only when you press send.

## Questions

**Does it need root?** No. It uses All Files Access, the same grant a file
manager uses.

**Does it show per-chat or per-group usage?** No. That mapping lives in
WhatsApp's message database, which Android keeps out of reach. Any cleaner that
shows it without root is guessing.

**Is anything uploaded?** No. The app has no `INTERNET` permission. Feedback is
a draft you send yourself.

**Why does it need All Files Access?** WhatsApp writes into
`Android/media/com.whatsapp`, which the media scanner skips. Without the grant
the app can see nothing, and it says so instead of showing an empty list.

**What happens to a keep after 90 days?** It returns to the Revisit pile for a
fresh decision. Nothing is deleted.

**What happens to a trashed file?** It moves to quarantine. You can restore it
for three days; after that it is deleted at the next app start, or you can purge
it now.

## Feedback

Use **Settings → Send feedback** in the app, or open an issue at
[github.com/hammer1900/chatsweep/issues](https://github.com/hammer1900/chatsweep/issues).
The draft is prefilled with app version, Android version, device model and
folder counts — no filenames, paths or media. You see and edit it before sending.

For questions and general feedback, join the [ChatSweep Discord](https://discord.gg/5XrtjVW6fq).

## Building

Needs JDK 17+ and an Android SDK with platform 36.

```sh
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew assembleDebug      # chatsweep-v0.9.7-debug-debug.apk
./gradlew testDebugUnitTest  # 83 unit tests
```

A release build also needs signing material, which is deliberately not in this
repository:

```
~/.android/chatsweep.jks
~/.android/chatsweep-signing.properties   # storeFile, storePassword, keyAlias, keyPassword
```

Without that file the release variant has no signing config, so anyone can build
an unsigned or self-signed copy — which is what F-Droid wants.

## Also

[unhook](https://github.com/hammer1900/unhook) — a quiet record of the habits you
are stepping away from.

## Credits

Built on [CleanSweep](https://github.com/loopotto/CleanSweep) by LoopOtto, and on
the folder taxonomy in
[WhatsAppCleaner](https://github.com/VishnuSanal/WhatsAppCleaner) by Vishnu
Sanal T. Both are GPL-3.0, so this is too.

Not affiliated with, endorsed by, or associated with WhatsApp or Meta. The name
is descriptive.

## Licence

GPL-3.0-or-later.
