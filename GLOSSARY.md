# WhatsApp Cleaner

A cleaner for the media WhatsApp accumulates on an Android phone. The point is
not to delete things automatically; it is to make the 13 GB legible and then get
out of the way while the user decides.

## Language

### WhatsApp storage

**Media folder**:
One of WhatsApp's named directories for a kind of media, such as Images, Video,
Documents, Audio, Voice Notes, Video Notes, Animated Gifs, Stickers, Wallpaper,
Profile Photos, Statuses or Links.
_Avoid_: category, bucket, type

**Root**:
Files sitting directly inside a media folder, meaning media received from other
people.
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
_Avoid_: freed, saved, recovered

**Freed**:
Bytes that are actually gone from the device, after a purge or an immediate
delete.
_Avoid_: reclaimed, cleared

**Quarantine**:
This app's own holding folder, where selected files sit for 24 hours before the
purge, so a mistake can be undone.
_Avoid_: trash, bin, holding area, backup

**Purge**:
Permanent removal of files from quarantine.
_Avoid_: empty trash, delete forever, clean

**X-ray**:
The read-only screen that ranks media folders by size. It never deletes.
_Avoid_: dashboard, overview, breakdown

**Deck**:
The one-file-at-a-time review screen where each file is kept or trashed.
_Avoid_: swiper, cards, swipe screen

**Decision**:
A permanent keep-or-trash verdict on one file, identified by its path, size and
modified time. A decided file does not appear in later decks.
_Avoid_: swipe, vote, mark, status

**Reset**:
Clearing every Decision so the deck shows all files again.
_Avoid_: clear cache, start over

**Bulk brake**:
The shortcuts that act on a whole day or a whole folder instead of a single
file, because reviewing 1,500 videos one at a time is not a plan.
_Avoid_: bulk actions, batch, mass delete

**Sacrificial file**:
A file the user nominates as expendable, used to test that deletion leaves
WhatsApp working.
_Avoid_: test file, dummy file
