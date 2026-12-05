# Contributing to ChatSweep

ChatSweep is a solo project, but bug reports and small, focused fixes are
welcome.

## Before you file

- Open the issue **here**, using the templates in `.github/ISSUE_TEMPLATE/`.
  Do not file on `LoopOtto/CleanSweep`: that is the upstream project this app
  was forked from, and issues about ChatSweep do not belong there.
- Include the device model, the Android version, and the app version from
  Settings.
- Search existing issues first.

## What is in scope

- WhatsApp media stored on shared storage: Images, Video, Documents, Audio,
  Voice Notes, Video Notes, Animated Gifs, Stickers, Wallpaper, Statuses.
- The X-ray, the deck and its 90-day keeps, the quarantine and its purge.
- Build and packaging problems.

Out of scope, by design: per-chat numbers (the message database is behind scoped
storage), `Android/data`, deleting without confirmation, and anything that
requires root, network access or a new permission.

## Pull requests

Small fixes are welcome, but open an issue first for anything larger so the
approach can be agreed before code is written. Keep a PR to one change.
Contributions are accepted under GPL-3.0-or-later.

Architecture and product decisions are recorded in `docs/adr/`; domain language
is in `GLOSSARY.md`; current state is in `docs/state.md`. Read those before
proposing a redesign.
