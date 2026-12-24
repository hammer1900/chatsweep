# ChatSweep

A cleaner for the media WhatsApp accumulates on an Android phone. It never
deletes media the user has not trashed; it makes the space legible and then gets
out of the way while the user decides. A trashed file stays restorable in
quarantine for three days before it is purged.

## Language

### WhatsApp storage

**Media folder**:
One of WhatsApp's named directories for a kind of media, such as Images, Video,
Documents, Audio, Voice Notes, Video Notes, Animated Gifs, Stickers, Wallpaper,
Profile Photos, Statuses or Links.
_Avoid_: category, bucket, type

**Root**:
Files sitting directly inside a media folder, meaning media received from other
people. The X-ray shows this section as **Received**.
_Avoid_: inbox, downloads, received folder

**Sent**:
Copies of media the user sent. The original usually exists elsewhere, so these
are the cheapest thing to clear.
_Avoid_: outgoing, outgoing folder, own media

**Private**:
Received media that WhatsApp places outside the gallery index. On the reference
device it holds roughly 60% of incoming media, in the same months as Root, so it
is an active inbox and not a junk drawer.
_Avoid_: hidden, locked, view-once, secret

**Gallery index**:
The on-device database that gallery apps read. Media WhatsApp hides from it still
occupies storage.
_Avoid_: MediaStore

**All Files Access**:
The Android grant that permits reading and deleting inside another app's media
directory. Without it the media folders are unreadable.
_Avoid_: storage permission, full access

### The app's own actions

**Reclaimable**:
Bytes that a confirmed action would free but has not freed yet, because the
files are still on the device.
Say what it is scoped to: *this session* in the deck summary, *in quarantine*
on the deck footer. The two are different sums.
_Avoid_: freed, saved, recovered

**Freed**:
Bytes that are actually gone from the device, after a purge or an immediate
delete.
_Avoid_: reclaimed, cleared

**Quarantine**:
This app's own holding folder, where trashed files sit for three days before an
automatic purge, so a mistake can be undone. Files older than three days are
removed the next time the app is opened or returned to.
_Avoid_: trash, bin, holding area, backup

**Purge**:
Permanent removal of files from quarantine. The red button does it now; the
three-day expiry does it at the next open or return to the app.
The button says *Delete for good*; "purge" stays the code and domain word.
_Avoid_: empty trash, clean

**X-ray**:
The screen that ranks media folders by size. It never touches WhatsApp media;
cache folders can be cleared after a confirmation. The **Other** row, which is
not reviewable, is always last.
_Avoid_: dashboard, overview, breakdown

**Deck**:
The one-file-at-a-time review screen where each file is kept or trashed.
_Avoid_: swiper, cards, swipe screen

**Review session**:
One continuous visit to one media folder's deck, optionally scoped to one
section and ordered **Oldest first** or **Largest first**, from opening it to
pressing Done or leaving. It is not persisted: it ends when the app process
does. **Exact copies** is deferred (unscheduled).
_Avoid_: run, batch, pass

**Decision**:
A keep-or-trash verdict on one file, identified by its path, size and modified
time. A trash is permanent until restored or forgotten. A keep is a 90-day
lease: the file returns to Revisit when the lease expires.
_Avoid_: swipe, vote, mark, status

**Reset**:
Clearing every Decision so the deck shows all files again.
_Avoid_: clear cache, start over

**Diagnostics**:
The device and folder-count block shown before feedback is sent. It never
contains filenames, paths, media or per-chat data.
_Avoid_: logs, telemetry, report

**Crash note**:
One local record of the last uncaught crash: class names and stack frames only,
kept in the app's no-backup storage, offered once, then deleted.
_Avoid_: crash report, error log, bug report

**Bulk brake**:
The shortcuts that act on a whole day or a whole folder instead of a single
file. Removed in 0.9.2; the deck is the only way to decide.
_Avoid_: bulk actions, batch, mass delete

**Sacrificial file**:
A file the user nominates as expendable, used to test that deletion leaves
WhatsApp working.
_Avoid_: test file, dummy file
