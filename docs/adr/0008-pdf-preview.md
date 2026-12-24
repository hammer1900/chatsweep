# 0008 — In-app PDF preview with the platform renderer

## Context

The 0.9.8 plan deferred in-app PDF rendering to 0.9.9 with an ADR, and Open-with
was briefly shipped in Quarantine. On 2026-12-24 the owner rejected Open-with
("nothing leaves the app") and asked for a quick preview of every quarantined
file, then explicitly asked to include the PDF feature in 0.9.8.

## Decision

ChatSweep renders PDFs itself with the Android framework `PdfRenderer`; no
third-party parser, no new dependency, no permission, no network, and no
FileProvider/Open-with hand-off.

- **Scope:** PDF only. `txt`/`csv` preview as text; other office formats
  (docx/xlsx/pptx and friends) keep the type tile with no content preview.
  Gallery media already plays in-app (images, video, audio).
- **User-driven:** a PDF is parsed only when its review card is shown or the
  user taps it in Quarantine. Scanning never parses documents.
- **Bounded:** one page at a time, rendered off the main thread at most 1080 px
  wide and 4000 px tall into an ARGB_8888 bitmap; every `Page`, `PdfRenderer`
  and file descriptor is closed in `finally`. Corrupt or password-protected
  PDFs fall back to the type tile / "Can't preview this PDF." message.
- **Surfaces:** the deck card shows page 1; tapping a PDF card opens a pager
  (Prev/Next); Quarantine rows show a page-1 thumbnail and tapping opens the
  pager in the preview dialog, with Restore / Close.

## Consequences

- `libpdfium` runs in-process, so a malformed PDF can crash the process; it is
  parsed only after the user opens it, and the app's no-network/no-Open-with
  boundary stays intact. This risk is accepted for PDFs; no office parsers are
  bundled.
- The old line "Not building: an in-app document viewer or PDF renderer" in
  `docs/state.md` is superseded for PDF preview; office files remain type-tile
  only.
