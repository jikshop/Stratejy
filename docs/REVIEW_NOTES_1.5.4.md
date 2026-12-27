# Review notes — 1.5.4

## Backup export redesign
- Android backup export now uses the Storage Access Framework `ACTION_CREATE_DOCUMENT` flow instead of relying on a WebView Blob download.
- The user explicitly chooses the destination and filename in the Android system document picker.
- Native code writes UTF-8 JSON bytes to the selected content URI, closes the stream, reopens the document, and compares byte length plus SHA-256 before resolving success.
- Cancellation, unavailable content URI, write failure, read-back failure, or digest mismatch are reported as failures; the UI does not set its backup-export prerequisite flag on failure.
- Browser/PWA mode retains the browser download path, but its UI message no longer claims verified disk persistence.
- Backup format v2 and restore validation remain compatible; existing app data is not migrated or rewritten by backup export.
- Device-level Storage Access Framework behavior and restore round-trip must still be verified on a physical Android device after signed CI build.
