# Fork CleanSweep and keep the upstream remote

CleanSweep already has the expensive parts: a swipe deck that survives large
lists, a Room-backed file cache, and an undo-friendly review flow. This app is
that machine with WhatsApp's folder taxonomy bolted on, so we fork it, add an
`upstream` remote, and merge their fixes rather than re-reading their diffs. The
rest of their code — MediaStore scanning of the whole device, the phash
similarity engine — is disabled rather than deleted where the guidance is
cheap, and removed outright where it is not.

**Consequences:** rebranding touches their namespace and app id; GPL-3.0 is
inherited and cannot be relicensed; a diverged fork will not take clean merges
forever, so the WhatsApp-specific code stays in its own package to keep conflicts
local. Their release `signingConfigs` block dereferences two `gradle.properties`
keys unconditionally and crashes the whole build when they are missing, so the
fork has to guard it before it can be built by anyone else.
