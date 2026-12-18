# Brief — per-section Review: jump straight to the biggest section

Written 2026-12-14 from a user comment and a screenshot of the reference
phone's X-ray. **Status: draft, not grilled, not approved. To be discussed with
the user before the grill runs.** Nothing is built. Grillers read this context
inlined in their prompt; neither has repo access.

## What the user showed

Screenshot: Images expanded, 1.95 GB total —

- Received 754 MB
- Sent 55 MB
- Private 1.14 GB
- one **Review Images** button

> "Private has the highest size now. I cannot just jump to the Private section
> and clean it out first. I can only start the session and delete the stuff I
> don't like and hopefully I will delete the stuff from Private... right now
> it's hope, not what the user could confidently do."

And earlier, on why this must not assume one user's mix: "For me Sent might be
the highest; for someone Private might be the highest."

So the ask is **not** just reordering the three rows. It is a way to start a
review session scoped to one section (`Received`, `Sent`, `Private`), from the
expanded folder in the X-ray. The mixed folder session stays.

This was parked earlier as "per-section Review": design review §8
(`docs/design/2026-12-review.md:117-126`, "mock: Review on the Received and
Sent rows inside an expanded folder... belongs in 0.9.8 or later") and
`docs/state.md` 0.9.8 item 2. The user now asks for it explicitly.

## What exists in code

- Expanded folder rows: three plain `SectionLine`s in fixed order — Received,
  Sent, Private (`XrayActivity.kt:495-497`); `SectionLine` prints label + bytes
  only (`:539-545`).
- One `Review <folder>` button (`XrayActivity.kt:500-502`) starts `DeckActivity`
  with `EXTRA_FOLDER` only (`:379-385`).
- `DeckActivity` reads only the folder (`DeckActivity.kt:185,1552`) and builds
  its New/Revisit queues from `WhatsAppScanner(mediaRoot).files(folder)`
  (`:608-635`). `MediaFile` already carries a `section: Section`
  (`WhatsAppScanner.kt:22-27`), so no scanner change is needed to filter.
- Section classification is by subfolder name: `Sent/`, `Private/`, otherwise
  `Section.ROOT` (`WhatsAppStorage.kt:91-97`).
- Decisions and duplicate index are keyed per file path, independent of which
  session opened the file (`DecisionStore.key` is `path|size|mtime`).
- Nested-per-chat folders (Voice notes, Video notes) put files under
  `<folder>/<chatId>/file`, whose first path segment is a chat id, so
  `sectionWithin` classifies them as `Section.ROOT` — their Sent/Private rows
  are 0 B today. Worth confirming on the reference phone.
- The 0.9.7 session flow (content type → Oldest / Largest / Exact copies) is a
  separate, unapproved proposal (`docs/design/2026-12-session-flow.md`); this
  brief does not depend on it.

## Goal

From an expanded folder, the user can open a deck session for one section (its
pending New/Revisit files only) in one deliberate action, and still review the
whole folder if they want.

## Non-goals

- No change to how sections are classified, counted or labelled internally.
- No new decision store, lease rule, or duplicate rule. A file kept or trashed
  in one session stays decided in every other.
- No change to the mixed-mix deck session or its Done summary.
- Not the 0.9.7 flow; if that flow later replaces the entry point, it can take
  the section as a filter.

## Proposed decisions (need the user's yes; grill attacks them)

1. **S1 — Every non-empty section row is the entry point.** Each of Received /
   Sent / Private gets a Review action scoped to folder + section (affordance
   shape is open question 1). The existing whole-folder `Review <folder>` stays
   below them. A section with 0 B / no files has no action, or is hidden (open
   question 3).
2. **S2 — Sort sections by size, largest first.** The user's point is that
   "highest" differs per phone and is what you usually want to attack; the
   X-ray already ranks folders by size, so ranking the three rows the same way
   is consistent, and Private at the top beats Private at the bottom. If the
   grill rejects moving labels, the fallback is fixed order with per-row
   actions (the action still removes the "hope").
3. **S3 — Filter at the deck, not the scanner.** Add an optional
   `EXTRA_SECTION` to `DeckActivity`; `loadQueues` filters
   `scanner.files(folder)` by `it.section == section`. Empty/absent means all
   sections, exactly today's behaviour.
4. **S4 — The session says what it is scoped to.** Header, empty state and Done
   summary name the section (e.g. `Images · private`, `This visit · Images ·
   private`). Dismissing Done returns to the X-ray as today; no new navigation.
5. **S5 — One decision space.** No separate per-section piles or leases; a file
   is pending or decided globally, so reviewing Private and then reviewing all
   Images never shows the same pending file twice.

## Work items

### X-ray entry (`XrayActivity.kt`)

- Give each section row its bytes, its share of the folder (optional; see open
  question 2), and a Review action/affordance.
- Sort sections by bytes when S2 is accepted; hide or disable empty ones.
- Pass `EXTRA_SECTION` (name of `Section`, e.g. `PRIVATE`) alongside
  `EXTRA_FOLDER` (and `root` override in debug) when launching the deck.
- Copy check: the three labels currently print "Received" for `Section.ROOT`,
  while `GLOSSARY.md` defines **Root** and says to avoid "received folder". Pick
  one wording before wiring buttons (open question 4).

### Deck filter (`deck/DeckActivity.kt`)

- Add `val section: Section?` parsed from the intent; default null.
- In `loadQueues`, filter the scanner list by section before splitting into
  New/Revisit.
- Header / meta / empty state / Done summary include the section when set;
  `sessionLabel` used by the summary dialog titled "This visit · …".
- `endSession()` and the empty button keep their current destinations.
- Duplicate hint logic is unchanged; its rule still never suggests trashing a
  received copy to keep a sent one (`:782-785`), now also visible when a
  Private/Received section session sees a Sent twin.

### Tests

- JVM unit test for the section filter (or a small pure helper) covering:
  all sections (null) returns the same list as before; `PRIVATE` returns only
  private files; nested-per-chat folders classify as ROOT and a `SENT` request
  returns empty; empty section returns empty list.
- Device pass needed: jump from each section to the deck, finish it, return,
  confirm the X-ray still lists the section counts (counts are bytes on disk,
  not pending counts — see open question 5).

## Accept

- From the screenshot's state, tapping Private's action opens a deck showing
  only Private images; the next cards are Private; the header/summary say
  `Images · private`.
- Tapping `Review Images` still shows all three sections mixed, oldest first.
- A file trashed in the Private session is not shown again in a full Images
  session, and undo/quarantine work as before.
- A 0 B section has no live action (or is hidden), and Voice notes (ROOT only)
  shows no dead Sent/Private buttons.
- Works from the debug root as well as real storage; `--es root` still reaches
  the deck with the section filter.

## Open questions for the grind

1. **Affordance.** A small Review button on each section row (as the 2026-12
   mock suggested), the whole row tappable, or the section rows inside a
   segmented bar? The whole-folder Review button also stays — how to keep the
   two levels from reading as duplicates?
2. **Sort order and share.** Sort by bytes (S2) or keep fixed order? Is a share
   bar/percentage needed on each section row, or are bytes enough once every row
   is actionable?
3. **Zero sections.** Hide `Sent 0 B` rows or show them without an action? Note
   nested-per-chat folders will otherwise show three rows for one pile.
4. **"Received" vs "Root".** Screen label vs glossary. If the buttons say
   "Review Private / Review Received", the word lands in the deck header too.
5. **Does the X-ray row still describe the disk, not the session?** After a
   Private session the section's bytes drop on the next refresh (open work #4);
   should a section row show "pending files" at all, or stay bytes-only as
   today?
6. **Interaction with the 0.9.7 flow.** If the content-type-first flow ships
   later, does the section become a step after the mode, or do these X-ray
   shortcuts remain as a second door into the same deck?
7. **Done summary scope.** Should the summary hero say "reclaimable this
   session" and name the section only, or also show the section's remaining
   size? Keep it out unless the grill argues otherwise.

## Files and docs

- `app/src/main/java/com/cleansweep/whatsapp/XrayActivity.kt`
- `app/src/main/java/com/cleansweep/whatsapp/deck/DeckActivity.kt`
- a JVM test under `app/src/test/java/com/cleansweep/whatsapp/`
- `docs/state.md` — close item 7 and 0.9.8 item 2 when built; if the glossary
  wording changes, `GLOSSARY.md` too.
- No ADR: no new permission, storage boundary, or promise.

## Appendix — rejected / deferred

- **Reordering the three lines only.** Makes Private visible at the top but you
  still land in a mixed session and hope to meet Private files — the exact
  problem the user named.
- **A section filter chip inside the deck.** One more state in the deck and the
  user has to start the mixed session first to find it; the X-ray already lists
  the sections and their sizes, so the jump belongs there.
- **Separate decision stores per section.** Files move between sessions; one
  decision space avoids re-review and duplicate leases.
- **Scanner change.** Not needed: `MediaFile.section` is already populated.
