# All Files Access only, no Play Store build

We access media through `Android/media/com.whatsapp`, which needs
`MANAGE_EXTERNAL_STORAGE`; the alternative is a SAF tree picker, which works but
reads tens of seconds per large folder and cannot do cheap bulk operations. We
therefore ship a single build with All Files Access, installed as an APK from
GitHub or F-Droid, and give up Google Play entirely, since Play restricts that
permission to file managers and antivirus.

`Android/data/com.whatsapp` stays out of reach either way, so the message
database and therefore per-chat attribution are permanently out of scope. Any
screen suggesting otherwise would be a lie.

**Considered options:** a Play build on SAF, rejected because a 9.5 GB video
folder takes tens of seconds per read and the app's whole value is speed; a
dual-backend build, rejected as two code paths to test for a distribution channel
that would cripple the product anyway.
