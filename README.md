# ChatSweep

A storage cleaner for WhatsApp media on Android. It shows where the space went,
then lets you clear it one file, one day, or one folder at a time, without
guessing.

**Status:** Gate 3 of a gated build. The X-ray screen ranks WhatsApp's folders by
size and shows the Root / Sent / Private split. Upstream CleanSweep's media
sweep and duplicate engine are still present but not reachable.

Repo: <https://github.com/hammer1900/chatsweep>. The measurements that shaped
this, and the build plan, live in the notes repository:
`systemlogs/android/whatsapp-cleaner-plan-2026-12-03.md`.

Scope is deliberately narrow: WhatsApp media only, one package, no per-chat
numbers, no Play Store. See `docs/adr/` for the decisions a future reader would
otherwise question.

## Why this exists

WhatsApp is 13 GB on the reference device, and 6.4 GB of it sits in
`Media/WhatsApp Video/Private`, which no gallery app shows. Existing cleaners
either know the folders and offer a grid with "select all", or they review media
one file at a time and skip every dot-directory. None of them do both.

## Building

Needs JDK 17+ and an Android SDK with platform 36.

```sh
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew assembleDebug
```

The upstream project reads two release-signing properties unconditionally; this
fork does not need them for debug builds.

## Credits

Built on [CleanSweep](https://github.com/loopotto/CleanSweep) by LoopOtto, and on
the folder taxonomy in
[WhatsAppCleaner](https://github.com/VishnuSanal/WhatsAppCleaner) by Vishnu
Sanal T. Both are GPL-3.0, so this is too.

Not affiliated with, endorsed by, or associated with WhatsApp or Meta. The name
is descriptive.

## Licence

GPL-3.0-or-later.
