# ChatSweep privacy

- **No collection.** No analytics, no ads, no accounts, no crash-reporting
  service, no network code. The shipped app has no `INTERNET` permission.
- **Feedback is yours to send.** Settings → Send feedback builds a text block
  and opens a draft in your mail app. Nothing is sent until you press send
  there. The block has app version, Android version, device model, All Files
  Access state, folder counts and rounded sizes. No filenames, paths, media or
  per-chat data.
- **Crash notes stay local.** If ChatSweep crashes, one note with class names
  and stack frames only is kept in the app's no-backup storage. The next launch
  offers to send, copy or dismiss it; any of those deletes it. It is never
  backed up or transferred to another device.
- **Clipboard.** Copy puts the same text on the clipboard. On Android 12 and
  below other apps can read the clipboard; on 13+ the crash copy is marked
  sensitive.
- **Opening a file hands it to the app you choose.** Quarantine's Open
  action grants a read-only link to that one file to the app you pick; the link
  is revoked when the file is restored or purged. ChatSweep itself makes no
  network request.
- **Discord and GitHub links open outside ChatSweep.** Settings can open the
  ChatSweep Discord invite and the GitHub repository in your browser or their
  app. Those services have their own privacy policies.
- **Uninstall or clear data deletes the quarantine**, because it lives in the
  app's storage. The files were already removed from WhatsApp.

Contact: open an issue at
<https://github.com/hammer1900/chatsweep/issues>.
