# ChatSweep — cheat sheet

**Two uses:** talk about the app like someone who built it, and tell me exactly what to change. Everything here is the short version.

---

## 1. What it is, in developer words

ChatSweep is a **native Android app** written in **Kotlin**. It shows where WhatsApp's media is using storage, then lets you trash files one at a time into a three-day quarantine. It is a fork of **CleanSweep** (GPL-3.0); this version is heavily rebuilt.

| Piece | What it is | The one-liner |
|---|---|---|
| Language | **Kotlin** | Google's modern language for Android; compiles to the same JVM bytecode as Java. |
| Platform | **Native Android** | Uses Android's own SDK. Not a website wrapped in an app, not React Native or Flutter. |
| OS support | Android 11+ | **minSdk 30** (oldest phone supported), **compile/target SDK 36**. |
| UI | **Jetpack Compose + Android Views** | Two official ways to build screens: Compose is the modern Kotlin UI; Views are the classic widgets. The X-ray uses Compose; the other screens use Views. Material 3 styling. |
| Video | **Media3 / ExoPlayer** | Google's video player library, used for the deck's video and audio cards. |
| Background work | **Coroutines / threads** | File scanning runs off the main thread so the UI never freezes. |
| Data | **Local files only** | No database, no server, no accounts, no cloud. Decisions live in plain TSV files; trashed files live in an app folder. |
| Build | **Gradle** (Kotlin DSL) | Compiles Kotlin and packages a signed `.apk` (~6.6 MB). |
| Tests | **JUnit** | 83 JVM unit tests. Phone-only behaviour is checked on a device. |
| Structure | **5 Activities, plain Kotlin classes** | One Activity per screen; no big architecture framework, no dependency-injection library. |
| Permission | **All Files Access** | `MANAGE_EXTERNAL_STORAGE`, the same grant a file manager uses. It is the only permission the app asks for. **No `INTERNET` permission.** |
| Distribution | **Signed APK** | GitHub Releases and Orion Store. Version 0.9.7 (published), package `io.github.hammer1900.chatsweep`, GPL-3.0-or-later. |

**No backend. No AI in the app. No analytics, ads or tracking.**

### Questions you will probably get

- **"Native or cross-platform?"** Native Android, Kotlin.
- **"What's the backend?"** None. It never talks to the internet; that is enforced by having no internet permission.
- **"Why All Files Access?"** WhatsApp writes into `Android/media/com.whatsapp`, which Android's media database deliberately skips. A normal photo permission cannot see it. The grant also lets files be moved directly. `Android/data` stays off limits.
- **"How does deleting work?"** Nothing is deleted straight away. Trash moves the file to the app's quarantine; it can be restored for three days, then it is removed at next launch, or immediately with a confirmed purge. A keep is a 90-day lease: the file stays put and comes back for review later. The only irreversible actions are the red purge and clearing cache, and both ask first.
- **"What about duplicates?"** Kept files are fingerprinted with **SHA-256**. If an identical copy appears, the card shows a badge offering to trash this copy.
- **"How do you build and test?"** `./gradlew testDebugUnitTest assembleDebug`; release needs a signing key kept outside the repo. JVM tests cover the logic; a phone or emulator covers scanning, playback, quarantine purge and the real UI.
- **"How is it distributed?"** Signed APK on GitHub Releases; live in Orion Store; F-Droid list planned. Open source under GPL-3.0.
- **"Any AI?"** Not in the product. No model, no network calls, no SDKs beyond AndroidX/Jetpack.

### Words you might hear

| Word | Plain meaning |
|---|---|
| **Activity** | One screen in Android (e.g. the Deck screen). |
| **View** | A classic UI widget (button, text, image, seek bar). |
| **Jetpack Compose** | The modern way to write UI in Kotlin code. |
| **APK** | The installable Android app file. |
| **SDK / API level** | The Android version and developer toolkit you build against. Android 11 = API 30. |
| **Permission** | A user grant the app must have to use a feature. |
| **ExoPlayer** | Media3's video/audio player. |
| **Gradle** | The build system that compiles and packages the app. |
| **Coroutine** | Kotlin's lightweight way to run background work. |
| **TalkBack** | Android's screen reader. **Edge-to-edge** = drawing behind the status/navigation bars. |
| **Emulator** | A virtual phone on a computer for testing. |

### The app in one breath

The flow: **X-ray** (ranks WhatsApp's folders by size) → **Deck** (one file at a time: drag left to trash, right to keep, tap to play) → **Session summary** (what this visit did). Around it: **Quarantine** (restore or purge trashed files), **Settings**, and **How it works**.

---

## 2. How to tell me exactly what you mean

Android calls a screen an **Activity**. A **dialog** is the box that pops over a screen. A **row** is one line in a list. A **button** is something you tap; a **text button** is a coloured word you tap. A **banner** is a full-width strip. A **dock** (or action bar) is the fixed group of buttons at the bottom.

### Screen names

| Say this | What it is | Where |
|---|---|---|
| **X-ray** (home screen) | App's start screen; ranked folder list | Launcher icon opens it |
| **Deck** | One-file-at-a-time review screen | Tap **Review …** on a folder |
| **Session summary** | Full-screen dialog over the Deck; stats for the visit | **Done** or **See session summary** |
| **Quarantine** | Lists trashed files | **quarantine** link on X-ray |
| **Settings** | Stats, help, feedback | **settings** link on X-ray |
| **How it works** | First-run / onboarding screen; four steps | Once on first launch; **How it works** in Settings |

### X-ray screen — elements

| On screen | Developer name | Say it like |
|---|---|---|
| "X-ray" + subtitle | Title / header and subtitle | "the X-ray header" |
| "45.2 MB in 1,240 files" | Summary line (monospace) | "the total line" |
| `settings` `quarantine` `rescan` | Link row / text buttons | "the settings link" |
| Each folder block | **Folder row** (name, size, size bar, caption) | "the Video folder row" |
| The mint bar under a folder | **Size bar** / progress bar (share of total) | "the bar under Video" |
| "79.0% · 1,429 files" | Row caption | "the caption under the bar" |
| Tap a folder row | **Expand / collapse** it | "expanded the Video row" |
| The shaded box that opens | **Expanded panel** | "the panel under Video" |
| Received / Sent / Private rows | Actionable section rows (bytes + Review) | "the split rows" |
| **Review all Video** | Primary button / call to action (opens the order chooser) | "the Review all Video button" |
| Order this session dialog | **Chooser** (Oldest first / Largest first, remembered) | "the order popup" |
| **Clear 12.4 MB** (cache rows) | Clear button → confirm dialog | "the clear cache button" |
| "All Files Access" box + **Open settings** | Permission state block + action | "the permission block" |
| "No WhatsApp media" / "Could not read" / Loading | Empty, error and loading states | "the empty state" |
| Strip after a crash | **Crash banner** (Send details / Copy / Dismiss) | "the crash banner" |
| Opens after **Clear** | **Alert dialog** (confirm dialog) with Delete / Cancel | "the clear cache dialog" |
| `settings`, `quarantine`, `rescan` | Text buttons / links | — |
| The note at the bottom | Footer note | "the footnote" |

### Deck screen — elements

| On screen | Developer name | Say it like |
|---|---|---|
| "Video · received · oldest" | Header text (folder · section · order) | "the deck header" |
| **Done** (top right) | Top-bar button | "the Done button" |
| **New 1423** / **Revisit 0** | **Pile tabs** (unseen files vs expired keeps) | "the New tab" |
| "Identical to X · trash this copy" | **Duplicate banner** (a button) | "the duplicate banner" |
| Big media area | **Card** (poster image, video surface or placeholder) | "the card" |
| Red / green frame around media | **Drag glow** (opacity follows drag) | "the glow" |
| Big "4.8 MB" | **Size label** in the caption block | "the big size number" |
| "5 Jan 2024 · 1 / 1423" | Meta label (date · position) | "the date line" |
| Thin line under the header | **Position bar** (above New / Revisit) | "the position bar" |
| Seek bar + `0:03 / 0:12` | **Scrubber row**: seek bar and time label, above the dock | "the seek bar" |
| Trash / Undo / Keep | **Action dock**: Trash (danger outline), Undo (with count), Keep (primary) | "the Trash button", "the Keep button" |
| "12.0 MB reclaimable in quarantine" | Deck footer text | "the footer" |
| Drag left / right / tap card | Swipe gesture (left = trash, right = keep); tap = play/pause | "swipe left" |
| "Nothing left in Video" + **Back to X-ray** | Empty state | "the empty state" |
| **Open quarantine** / **Back to X-ray** | Summary buttons | — |

### Session summary — elements

| On screen | Developer name | Say it like |
|---|---|---|
| "This visit · Video · oldest" | Kicker / overline text (folder · section · order) | "the small line on top" |
| "Session done" | Title | "the summary title" |
| Big mint "12.0 MB" | **Hero number** + "reclaimable this session" caption | "the hero number" |
| Mint/grey strip | **Split bar** (trashed vs kept bytes) | "the split bar" |
| DECIDED / KEPT / TRASHED rows | **Receipt rows** (label left, value right) | "the receipt rows" |
| Explainer paragraph | Body text | "the quarantine note" |
| **Open quarantine**, **Back to X-ray** | Action buttons | "the summary buttons" |

### Quarantine screen — elements

| On screen | Developer name | Say it like |
|---|---|---|
| "Quarantine" | Screen title | "the Quarantine title" |
| "1 file · 4.8 MB reclaimable · purged 3 days…" | Summary line | "the quarantine summary line" |
| "Gone from WhatsApp, still on the phone…" | Explainer paragraph | "the explainer" |
| **Restore everything** | Neutral button (all files) | "the Restore everything button" |
| One trashed file | **Quarantine row**: filename, meta line (days left · size · trashed date), **Restore** button | "a quarantine row" |
| "Empty. Nothing is waiting…" | Empty state text | "the empty quarantine state" |
| Red **Delete 1 file for good** + caption | **Purge dock** (bottom fixed area) | "the red purge button", "the purge caption" |
| Popup "Delete 1 file for good?" | **Confirm dialog** (Delete / Cancel) | "the purge confirm dialog" |
| Green line like "Freed 4.8 MB." | **Notice text** / inline status message | "the notice", "the Freed line" |

### Settings screen — elements

| On screen | Developer name | Say it like |
|---|---|---|
| "Settings" | Screen title | "the Settings title" |
| "7 kept · 22 trashed · 29 decisions remembered" | Stats line | "the decisions stats line" |
| "A keep is a lease…" | Explainer paragraph | "the keep explainer" |
| **How it works** / **Send feedback** | Neutral buttons | "the How it works button" |
| **Forget all decisions** | Danger-outline button | "the Forget all decisions button" |
| "Nothing is sent until you press send…" | Helper text under Send feedback (no address shown) | "the feedback helper text" |
| "Forgotten. Every file is back…" | Notice text | "the notice" |
| "ChatSweep 0.9.7 · GPL-3.0…" | Version footer | "the version line" |
| Popup "Forget 29 decisions?" | **Confirm dialog** (Forget / Cancel) | "the forget dialog" |
| Popup "Send feedback?" | **Feedback preview dialog**: scrollable monospace body + **Send by email** / **Copy** / **Close** | "the feedback preview dialog" |

### How it works screen — elements

| On screen | Developer name | Say it like |
|---|---|---|
| "How it works" + subtitle | Title and subtitle | "the How it works title" |
| 1 · Look / 2 · Review / 3 · Trash / 4 · Delete for good | **Step rows** (numbered title + body) | "the first step" |
| "No internet permission. No accounts." + note | Privacy lines | "the privacy note" |
| **Start** | Primary button at bottom | "the Start button" |

### Quick translations

| If you say | I hear |
|---|---|
| "the folder list / home screen" | X-ray screen |
| "the bar under Video" | the size bar in the Video folder row |
| "the box that opens under Video" | the expanded folder panel |
| "the Review Video button" | the primary button inside that panel |
| "the swipe screen / the card screen" | Deck screen |
| "the three buttons at the bottom" | the action dock (Trash / Undo / Keep) |
| "the big number on the card" | the size label in the caption block |
| "the thin line under the header" | the position bar |
| "the New / Revisit thing" | the pile tabs |
| "the red / green frame" | the drag glow |
| "the Done screen / the scoreboard" | the Session summary |
| "the red button on quarantine" | the purge button in the purge dock |
| "the green line after an action" | the notice text |
| "the box that pops up" | a dialog (usually a confirm dialog) |
| "the email popup" | the feedback preview dialog |
| "the first screen on a new install" | the How it works onboarding screen |

---

## 3. Ground rules worth knowing

- **Five Activities only:** X-ray, Deck, Quarantine, Settings, How it works. Summary, dialogs and notices are overlays, not separate screens.
- **X-ray is read-only for media.** Cache folders can be cleared after a confirm.
- **Domain words to use** (full list in `GLOSSARY.md`): *x-ray*, *deck*, *quarantine*, *keep* (90-day lease), *revisit*, *New*, *reclaimable*, *freed*, *purge* ("Delete for good" on screen), *All Files Access*, *decision*, *crash note*, *diagnostics*.
- **Never promise** per-chat numbers, `Android/data` access, uploads, or an internet-backed feature. The app is offline by design.
- **Store screenshots are the four demo-root shots** in `docs/images/` (X-ray, deck video, deck images, quarantine). Settings is kept out on purpose.
