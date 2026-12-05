# No duplicate finder

CleanSweep ships a pHash similarity engine and exact-hash duplicate detection.
The fork removes both.

On the reference device, all 10,979 WhatsApp media files produce 270 same-size
groups worth 0.33 GB out of 13 GB, and same-size does not prove identity. Exact
hashes do find real duplicates — forwarded media is usually byte-identical — but
there are not enough of them to justify the largest subsystem in the codebase,
and its UI (group by cluster, keep oldest/newest) is a different product from
"review this folder and drop what you don't want".

**Consequences:** no "keep newest in group" actions. Bulk space is reclaimed by
the day/folder shortcuts and the deck, not by clustering. If a future device
turns out to be duplicate-heavy, this ADR is the thing to revisit, and upstream
still has the code.

## Amendment — the per-card badge stays

"Removes both" describes the borrowed engine, not the product. 0.9.2 has a much
narrower aid: `DuplicateIndex` records the SHA-256 of files the user kept, and
the deck badges a candidate that matches one of them. It never scans the device,
never groups, and never acts on its own; the comparison set is files the user
already approved.

What remains forbidden is the finder: clustering, similarity, a groups screen,
"keep newest", or any bulk action. The badge is a decision aid, not a scan.

The "day/folder shortcuts" consequence above is stale; those were removed in
0.9.2. If duplicates turn out to matter, measure on the reference device first;
until then the badge is the only duplicate surface.

