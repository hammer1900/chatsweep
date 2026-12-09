# ChatSweep

A storage cleaner for WhatsApp media on Android. It shows where the space went,
then lets you clear it one file at a time, without guessing.

![ChatSweep](docs/images/hero.png)

## What it looks like

| X-ray | Deck | Quarantine |
|---|---|---|
| ![X-ray](docs/images/01-xray.png) | ![Deck](docs/images/02-deck-video.png) | ![Quarantine](docs/images/04-quarantine.png) |

**Status:** 0.9.5, signed release on GitHub. Orion listing is live; F-Droid is
planned after 2027-03-03. Current state, build and release ritual:
[`docs/state.md`](docs/state.md).

## See it move

[![Deck demo](docs/images/deck-demo.gif)](docs/images/deck-demo.mp4)

Drag left to trash, right to keep, tap to play. Done shows what the visit did.
The clip uses generated demo media, not anyone's files.

## What it does

- **X-ray** — ranks WhatsApp's media folders by size, and shows how each splits
  into received / sent / private. Read-only for media; cache folders can be
  cleared after a confirmation.
- **Deck** — one file at a time, oldest first. Drag left to trash, right to keep,
  tap to play. Two piles: files you have not seen, and files whose keep has
  expired. Done shows what the visit did.
- **Quarantine** — trashed files are moved here, not deleted. Undo puts them
  back; anything older than three days is deleted automatically the next time
  the app starts, or you can purge now.

A keep is a 90-day lease, not a promise. Old keeps come back for re-approval in
the Revisit pile, oldest first, so the archive stays honest without nagging you.

## What it will never do

- Show per-chat numbers. They live in WhatsApp's message database, which is
  behind scoped storage. No root, no lie.
- Delete anything without a deliberate action. The red purge is the only
  irreversible action you start; a trashed file ages out after three days.
- Send files or diagnostics anywhere on its own. It has no internet permission;
  feedback is a draft your mail app sends only when you press send.

## Feedback

Use **Settings → Send feedback** in the app, or open an issue at
[github.com/hammer1900/chatsweep/issues](https://github.com/hammer1900/chatsweep/issues).
The draft is prefilled with app version, Android version, device model and
folder counts — no filenames, paths or media. You see and edit it before sending.
- Touch `Android/data`.

## Building

Needs JDK 17+ and an Android SDK with platform 36.

```sh
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew assembleDebug      # chatsweep-v0.9.5-debug.apk
./gradlew testDebugUnitTest  # 65 unit tests
```

A release build also needs signing material, which is deliberately not in this
repository:

```
~/.android/chatsweep.jks
~/.android/chatsweep-signing.properties   # storeFile, storePassword, keyAlias, keyPassword
```

Without that file the release variant has no signing config, so anyone can build
an unsigned or self-signed copy — which is what F-Droid wants.

## Credits

Built on [CleanSweep](https://github.com/loopotto/CleanSweep) by LoopOtto, and on
the folder taxonomy in
[WhatsAppCleaner](https://github.com/VishnuSanal/WhatsAppCleaner) by Vishnu
Sanal T. Both are GPL-3.0, so this is too.

Not affiliated with, endorsed by, or associated with WhatsApp or Meta. The name
is descriptive.

## Licence

GPL-3.0-or-later.
