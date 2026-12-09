# Session flow — December 2026

Proposal, not approved for build. This changes how a review session starts, not
the card layout. It needs a build brief and the two grills required before a
non-trivial change.

## The flow

1. On the X-ray, tap a content type: Video, Images, Documents, Audio, Voice
   notes, Video notes, GIFs, Stickers, Wallpaper or Profile photos.
2. A small chooser: **Oldest first**, **Largest first**, **Exact copies**.
   No per-mode counts. The last choice is remembered.
3. Preparation for the chosen mode only:
   - **Reading** the content type: indeterminate.
   - **Sorting**: instant; no fake phase.
   - **Exact copies**: determinate hash progress, only in this mode.
4. The deck opens ready. The header shows the mode and the position
   (`Video · Largest · 3 / 12`). No mode switch inside; Done or back exits.

The chooser is per content type, not per filesystem folder. Each type maps to
one WhatsApp directory, but the user never picks a path.

## Modes

- **Oldest first** — current behaviour, both piles oldest first.
- **Largest first** — same queue, size descending.
- **Exact copies** — a filtered queue: only files with an exact twin in that
  content type, extra copy first. It is not an ordering layered on the other
  two modes.
- The duplicate badge stays a **passive hint in all modes**. It is a safety
  fact ("identical to a file you kept"), not a sort rule. In Exact copies it is
  the reason the file is in the queue.
- Hash only on demand. If the user backs out of prep and picks another mode,
  reuse the folder read and any hash results; do not re-walk.
- No counts on the chooser. The count appears after prep, or the deck says
  `No exact copies in Video`.

## Scope

Exact copies is **per content type**, because the deck is. A clip that also
sits in Documents because it was sent as a document will not appear in the
Video session. The global kept-hash badge can still flag it at the card.

A cross-type duplicate session is a different queue, mixing types in one deck.
It needs its own decision and is not part of this proposal.

## Preparation and progress

- Reading is I/O-bound; show an indeterminate bar and a file count as it walks.
- Sorting 10,000 files is milliseconds. Do not invent a progress phase for it.
- Hashing is the only long wait. It is determinate, cancelable, and cached by
  path + size + modified time.
- Use the shared loading block; keep Trash/Keep disabled until ready.

## Sent first — not now

A sent file is a copy, but we cannot prove the original exists. It may be in the
gallery, deleted, sent from another device, or re-encoded. WhatsApp re-encodes
ordinary gallery sends, so an exact-hash search finds documents and forwarded
files, not gallery videos (device note 2026-12-07).

"Sent first" would imply safety we cannot prove. Prerequisite: a MediaStore
query outside the WhatsApp tree, size prefilter, SHA-256, then
`Original on this phone: …` or `No exact copy found`, plus Save to phone. Even
then, "no copy found" is not proof. That needs the cross-storage ADR.

## Video ghost

Cause: `PlayerView.setKeepContentOnPlayerReset(true)` keeps the last frame
when the player is reset, and the poster is cleared before the next thumbnail
decodes. Video cards separated by images show the previous video's frame.

Fix: hide `playerView` on every card change and show it only on play; set
`keepContentOnPlayerReset(false)`. Small, belongs in 0.9.6.

## Content-type coverage

Test every reviewable type, not just Video and Images: Documents, Audio, Voice
notes, Video notes, GIFs, Stickers, Wallpaper, Profile photos. Link previews and
Statuses are cache and only need the X-ray clear path.

`AI Media` / `WhatsApp AI Media` exist on the reference device and are not in the
scanner. The planned "Other" row is what makes the X-ray total honest.

## Release split

- **0.9.6 — the look.** Tokens, first-run, deck hierarchy, summary receipt,
  quarantine list-first, plurals, TalkBack, insets, shared states, the ghost fix
  and the All Files Access guard. No new queue, no hashing.
- **0.9.7 — this flow.** Chooser, prep, Oldest/Largest/Exact copies. ADR 0004
  needs an amendment for the filtered duplicate mode.
- **0.9.8 — after the flow.** Quarantine thumbnails and Open, per-section
  Review, cross-type duplicates if wanted.
- **Later.** Sent first, after the local-copy pipeline.

## Open

- Restore semantics and cache clear are still undecided (see the 2026-12 review).
- Does the chooser remember one mode globally, or per content type? Proposal:
  one global last choice.
- Header wording for the mode.
