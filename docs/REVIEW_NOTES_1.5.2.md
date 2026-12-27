# Review notes — 1.5.2

- Added versioned JSON backup envelope (format v2).
- Added SHA-256 integrity verification over canonical JSON.
- Added nested notebook, theme, and reminder validation.
- Added verified pre-restore snapshot of affected web storage keys.
- Added rollback of changed web keys and prior Android reminders if restore fails.
- Added native list/restore methods for Android reminder metadata and alarm rescheduling.
- Kept legacy flat JSON backup import compatibility; missing legacy optional fields are normalized without dropping unknown fields.
- Bumped Android version to 1.5.2 / versionCode 5.
