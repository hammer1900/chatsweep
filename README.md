# WhatsApp Cleaner

A storage cleaner for WhatsApp media on Android. It shows where the space went,
then lets you clear it one file, one day, or one folder at a time, without
guessing.

**Status: planning.** No code yet. The measurements that shaped this, and the
gated build plan, live in the notes repository:
`systemlogs/android/whatsapp-cleaner-plan-2026-12-03.md`.

Scope is deliberately narrow: WhatsApp media only, one package, no per-chat
numbers, no Play Store. See `docs/adr/` for the decisions a future reader would
otherwise question.

## Licence

GPL-3.0-or-later. It is built on CleanSweep and WhatsAppCleaner, both GPL-3.0,
so this inherits the same terms and must ship with source.
