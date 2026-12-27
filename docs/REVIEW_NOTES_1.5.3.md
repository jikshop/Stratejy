# Review notes — 1.5.3

- Added one-time, daily, and weekly reminders with durable metadata and reboot restoration.
- Added cycle/stage/custom reminder scope, native cancellation, editing by stable ID, and active reminder listing.
- Reminder backups now preserve recurrence; legacy reminders default to one-shot.
- Overlay service enablement is persisted natively so an explicit stop is not restarted by a later progress update; selected accent/level/mode are passed to the overlay.
- Immersive mode uses WindowInsetsController on Android 11+ and reapplies after Activity focus returns.
- GitHub Actions were moved to Node 24-compatible majors: checkout v7, setup-node v7, setup-java v6, upload-artifact v6, and setup-gradle v6.
- Android runtime delivery and visual behavior still require device testing; CI compilation is the first native compile verification.


## CI compile correction (1.5.3 rebuild)

The first 1.5.3 CI attempt failed in `RahbordReminderReceiver.scheduleNext` because a `Calendar` local and an `Intent` local shared the name `next` in the same method scope. The broadcast intent is now named `nextIntent` in the Android build source and both maintained Java source mirrors. The reminder scheduling behavior and alarm arguments are unchanged. A regression assertion now guards against reintroducing the duplicate `Intent next` declaration. This correction is source-level; Android compilation and signed APK generation must be confirmed by the next CI run.
