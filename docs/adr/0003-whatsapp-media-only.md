# WhatsApp media only, no general gallery cleaning

The app cleans the media WhatsApp writes and nothing else. CleanSweep's original
job — sweeping the whole device's photos — is removed, not just hidden.

A general cleaner is the obvious product: it can address any folder on the
device, and the reference phone holds more non-WhatsApp media than WhatsApp
media. We are not building it, because the interesting problem is the one no
existing app solves: WhatsApp's media is invisible to the gallery index, split
across Root, Sent and Private, and dominated by a long tail of mid-sized videos
that needs bulk decisions rather than one-at-a-time swiping. A general gallery
sweeper competes with a dozen mature apps and would dilute the only thing this
one does better.

**Consequences:** the deck and scanner are specialised, so adding back a generic
folder browser later is real work, not a flag. A second app is the right answer
if generic cleaning is ever wanted.
