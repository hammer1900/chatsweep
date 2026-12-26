# Uptodown submission pack — ChatSweep 0.9.8

Everything the Developers Console asks for, ready to paste. Assembled 2026-12-14;
updated for 0.9.8 on 2026-12-26.
Source of every requirement: Uptodown's own help centre, read that day
("How to publish an app on Uptodown", "app publication criteria"). Re-read it
before filing if this is used much later.

## Read this before filing

Uptodown's criteria name two rejection categories that hit this app directly:

> **Basic single-purpose tools:** calculators, unit or currency converters, BMI
> calculators, QR readers, PDF tools, file compressors, screen recorders **and
> cleaners that don't add anything over the many that already exist.**
>
> **Minimum quality standards** is the most common reason apps are rejected.

They add that belonging to a category is not automatic rejection — the app is
published when it "clearly stands out from what's already available" — and that
changing only the listing after a rejection will not get it published. So the
description below is written to answer "what does this have that the other
WhatsApp cleaners don't", in the first two sentences, rather than to sell.

If it is rejected, that is a data point about the shelf, not a verdict on the
app. Do not resubmit the same build.

## Files to upload

| Field | File |
|---|---|
| App file | `chatsweep-v0.9.8-release.apk` — download from <https://github.com/hammer1900/chatsweep/releases/latest> |
| Icon | `icon-512.png` (512×512 PNG, this folder) |
| Featured image | `featured-1024x500.png` (exactly 1024×500, this folder) |
| Screenshots | `screenshots/01-xray.png` … `04-quarantine.png` (4, this folder) |

The icon and the four screenshots are the assets already used for the GitHub
store listing, captured on the 0.9.8 debug demo tree, so they contain no real
media. The screenshots here are the full-resolution captures (1080×2210) from
the same demo tree.

The featured image was rebuilt from the 0.9.8 hero: it uses the demo-tree
X-ray capture (8.9 MB in 24 files) and contains no real storage reading. It is
1024×500.

## General information

| Field | Value |
|---|---|
| Operating system | Android |
| Name | ChatSweep |
| Directory / category | Utilities → Tools. Pick the closest; do not pick a file-manager or "cleaner" subcategory if one exists |
| Package name | `io.github.hammer1900.chatsweep` (auto-filled from the APK) |
| Official website | `https://hammer1900.github.io/chatsweep/` |
| PEGI | 3 |
| Country restriction | none (worldwide) |
| Nationality | *to fill — your own* |
| Author | hammer1900 |

## Descriptions

**Short description** (66 characters, limit is 70):

```
See where WhatsApp storage goes, then clear it one file at a time.
```

**Full body text** (English; the console wants at least 50 words):

```
WhatsApp keeps more of your storage than you can see. ChatSweep shows where it
went, then gets out of the way while you decide what to keep.

Most cleaners show one total and a bright Delete button. ChatSweep shows the
whole picture first. X-ray ranks every folder WhatsApp writes — video, images,
documents, voice notes, link previews, statuses — by size, and splits each one
into received, sent and private media; you can review one section or the whole
folder. Video is usually three quarters of the total, and the biggest folder is
often one no gallery app will show you.

Then you decide, one file at a time, sorted oldest first or largest first. The
deck shows a single file: drag left to trash, drag right to keep, tap to play;
the first visit shows a one-time gesture hint. Two piles — files you have never
seen, and files whose keep has expired — so nothing turns into a chore. A keep
is a 90-day lease, not a promise: old keeps come back for a second look, oldest
first. PDFs show a page-1 preview and open in a built-in pager; more document
types are planned for future updates. Files you keep are fingerprinted, and an
identical copy brings up a duplicate badge that can trash it in one tap.

Nothing is deleted straight away. Trashed files move to quarantine, grouped by
type with thumbnails, where they can be restored for three days, or purged
immediately if you want the space back now. Tap a quarantined file to open
preview mode with Restore and Close — images, video, audio, text, CSV and PDF
are viewable now; PDFs page through with Prev and Next. More document types are
planned for future updates. The red purge is the only irreversible action you
start, and it asks first.

WHAT IT DOES NOT DO
No per-chat or per-contact numbers: those live in WhatsApp's message database,
which Android keeps out of reach for any app without root. No analytics, no
accounts, no ads, no internet permission — the app cannot send your files
anywhere, because it cannot reach the network.

One permission is asked for: All Files Access. WhatsApp writes into
Android/media/com.whatsapp, which the media scanner skips, so without the grant
there is nothing to show. The app says so instead of showing an empty list.

Requires Android 11 or newer. GPL-3.0-or-later, source on GitHub.

Not affiliated with WhatsApp or Meta.
```

An Italian translation is optional. The app ships `values-it`; the same text
can be reused, but do not machine-translate it into the console without reading
it — Uptodown's team rewrites low-quality descriptions.

## Version

| Field | Value |
|---|---|
| Version | 0.9.8 |
| Development stage | Final Release |
| Min SDK | 30 (Android 11) |
| Max SDK | 36 |
| Languages | English, Italian |
| APK size | 6.6 MB (6,562,324 bytes) |

**Changelog for this version:**

```
0.9.8 — previews, grouping and fixes.

- Quarantine grouped by type with thumbnails; tap to preview image, video,
  audio, text, CSV or PDF before restoring or deleting for good.
- PDFs get a page-1 preview in the deck and quarantine, and open in a
  built-in pager.
- X-ray refreshes on cold start, after changes, or when totals are 10 minutes
  old; rescan is always there.
- One-time deck gesture hint: drag left to trash, drag right to keep, tap to
  play.
- Preview mode in Quarantine: tap a file to preview image, video, audio, text,
  CSV or PDF with Restore and Close. PDFs page through Prev/Next; more
  document types are planned for future updates.
- A video this phone cannot decode says so plainly.
- Settings links to the ChatSweep Discord and GitHub; a one-time nudge offers
  to star the repo.
- Compact dark dialogs, consistent caption spacing, .part and .nomedia fixes;
  Open-with removed.
```

## Licence and distribution

| Field | Value |
|---|---|
| Distribution model | Free |
| IAP / Subscription / Ads | none / none / none |
| License type | GPL 3.0 (their list has "GPL 3.0" — pick that; do not pick "GPL 3.0 or later" as a separate field, the text URL covers it) |
| License text URL | `https://github.com/hammer1900/chatsweep/blob/main/LICENSE` |
| Source code URL | `https://github.com/hammer1900/chatsweep` |
| Notice URL | leave empty |

The app is marked Proprietary by default — the licence fields above are what
override it, so do not skip that dropdown.

## Two checkboxes on the version

- **Disable uploads by Uptodown editors** — leave **off**. This is the whole
  point: their editors then publish new versions from GitHub releases without
  you uploading again. Turn it on only if a bad release needs keeping out.
- **Disable downloading older versions** — leave **off**.

## After it is filed

Record the date, and whether it was accepted, in `docs/state.md`. Do not file
the same build twice. Give it 30 days, then read the app's statistics in the
console and compare with the GitHub release counts — that is the only reason
this experiment was worth running.
