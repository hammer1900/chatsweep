# 0007 — Feedback by mail, crash note with class-only traces

## Context

Most users cannot or will not open a GitHub issue. ChatSweep has no backend, no
`INTERNET` permission and no analytics, so there is no server to receive reports.
Crash visibility was also zero: a crash left nothing the user could send.

## Decision

**Feedback is a draft, not a submission.** Settings → Send feedback builds a
plain-text diagnostics block, shows it in a preview dialog, and offers Send by
email (an `ACTION_SENDTO` mailto to the project address), Copy, or Close. The
app never sends anything; the user's mail app does, after they press send.

The block contains version name and code, Android release and SDK, manufacturer
and model, All Files Access state, whether the WhatsApp media folder was found,
per-folder file counts and rounded sizes, and the quarantine total. It contains
no filenames, paths, media, per-chat data or free-space measurement. Sizes are
rounded above 1 KB and counts above 1,000, because the block is pasted into
public review boxes.

**The crash note is local and class-only.** An uncaught-exception handler writes
one file to `filesDir/no_backup/last-crash.txt`: timestamp, the same device
facts, and a stack trace reduced to class names and frames. Exception messages
are dropped, not redacted — the app's own messages contain media filenames. The
file is prompted once on the next X-ray launch with Send / Copy / Dismiss, and
deleted after any of them. It is overwritten by the next crash. `no_backup` is
excluded from both backup rule sets.

`ApplicationExitInfo` was considered and rejected: the public SDK exposes
`getDescription()` and a trace stream but no throwable, so it cannot provide a
readable stack trace without parsing the proto trace.

## Consequences

- No new permission, no network code, no analytics. The manifest is unchanged
  except for nothing at all: `startActivity` is wrapped in a try/catch instead
  of using `resolveActivity`, so no `<queries>` is needed.
- The support address ships in the APK and cannot be changed for installed
  users. It is also in the README and, later, the store listing.
- Clipboard content is readable by other apps on Android 12 and below. The user
  initiates the copy; the crash copy is marked sensitive on Android 13+.
- The crash note does not catch hangs or ANRs. The 0.9.0 scan stall still needs
  its timeout and error state.
- The address is public and scraped. A project-specific address is better than a
  personal one if it is ever replaced.
