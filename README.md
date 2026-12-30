# AmateurWire for Android

A thin Android app around the AmateurWire web app (Capacitor 7):

- **Server picker** (`www/index.html`): the hub and chat.kg4bhr.org built in, plus any server the user adds.
  The back button returns to the list; optionally reopens the last server on start.
- **Background audio**: while the user is in a room, a foreground service ("AmateurWire is connected") keeps
  the call going with the screen off or another app open, with Leave in the notification.

Builds run on GitHub Actions (no Android SDK needed locally): every push builds a debug APK, downloadable from
the workflow run. Signed release builds (APK + Play Store AAB) need the upload key in the repo's secrets - see
`docs/SIGNING.md`.
