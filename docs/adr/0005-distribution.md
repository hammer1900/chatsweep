# Distribution: GitHub releases, then IzzyOnDroid, then F-Droid

The app is published, not just personal. Releases go to GitHub first because
every other channel can read them; IzzyOnDroid picks the repo up in days and is
where most new FOSS apps are actually found; F-Droid main is applied for once the
project has about three months of public history, because their inclusion policy
asks for exactly that and rejects brand-new apps by unknown authors. Orion Store
is a catalogue entry pointing at GitHub releases, not a review process.

This is why the repository is public from Gate 2 onward and why the app id and
name are settled before the first release: the three-month clock starts when the
code is visible, and an application id cannot change after people install.

Two consequences worth remembering. F-Droid builds and signs the APK itself, so
their build and a GitHub build have different signatures and cannot update each
other — a user switching channels has to uninstall. And `MANAGE_EXTERNAL_STORAGE`
is fine on F-Droid and IzzyOnDroid, which is exactly why Play is not a channel
(see ADR 0001).

**Naming:** the app is called ChatSweep, id `io.github.hammer1900.chatsweep`.
"WhatsApp" appears only in the description and the UI never implies affiliation,
because the mark belongs to Meta and F-Droid's policy requires trademark
permission. Descriptive use plus a disclaimer is the same footing the existing
WhatsAppCleaner app stands on.
