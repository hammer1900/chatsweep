# ChatSweep

A storage cleaner for WhatsApp media on Android. It shows where the space went,
then lets you clear it one file at a time, without guessing.

![ChatSweep](docs/images/hero.png)

## What it looks like

| X-ray | Deck | Quarantine |
|---|---|---|
| ![X-ray](docs/images/01-xray.png) | ![Deck](docs/images/02-deck-video.png) | ![Quarantine](docs/images/04-quarantine.png) |

**Status:** 0.9.0, feature-complete and about to be released. Not yet on any
store. The measurements that shaped it, and the build plan, live in the notes
repository: `systemlogs/android/whatsapp-cleaner-plan-2026-12-03.md`.

## What it does

- **X-ray** — ranks WhatsApp's media folders by size, and shows how each splits
  into received / sent / private. Read-only.
- **Deck** — one file at a time, oldest first. Drag left to trash, right to keep,
  tap to play. Two piles: files you have not seen, and files whose keep has
  expired.
- **Quarantine** — trashed files are moved here, not deleted. Undo puts them
  back; anything left for 24 hours is purged, or you can purge immediately.

A keep is a 90-day lease, not a promise. Old keeps come back for re-approval in
the Revisit pile, 40 at a time, so the archive stays honest without nagging you.

## What it will never do

- Show per-chat numbers. They live in WhatsApp's message database, which is
  behind scoped storage. No root, no lie.
- Delete anything without a confirmation. The purge button is the only
  irreversible action in the app, and it is red.
- Touch `Android/data`.

## Building

Needs JDK 17+ and an Android SDK with platform 36.

```sh
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew assembleDebug      # chatsweep-v0.9.0-debug.apk
./gradlew testDebugUnitTest  # 23 unit tests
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
