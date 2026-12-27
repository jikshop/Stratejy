# Clean Room 1.5.0 — Review notes

## Additional data-safety correction

The theme settings reader previously returned defaults on malformed `rahbord_theme_v1`
without retaining an error state. Saving or resetting the theme could therefore
overwrite or remove malformed legacy data.

The current revision:
- detects malformed JSON and invalid root/value schema;
- blocks save and reset while the stored theme is invalid;
- preserves unknown fields when a valid theme is saved;
- includes automated regression tests for malformed JSON, invalid root schema,
  and unknown-field preservation.

## Verification performed

- 59/59 original snapshot files match `SOURCE_MANIFEST.json`.
- Read-only migration audit tests pass.
- Theme-storage regression tests pass.
- Inline JavaScript syntax check passes.
- Android manifest and values XML parse successfully.
- `scripts/check-project.sh` passes.

## Remaining release gates

A real Android Gradle build, device/emulator execution, upgrade test from
signed 1.4.0, data-count/content comparison after upgrade, and signed APK
certificate fingerprint verification remain mandatory. No release approval
is implied by the static checks above.


## Second review corrections

- Removed the duplicate unguarded `resetTheme()` declaration. The theme test now
  evaluates the complete theme block, asserts exactly one reset implementation,
  protects malformed data, and verifies reset only removes the theme key.
- Android preparation now refuses to reuse or delete pre-existing `www/` or
  `android/` output. It stages web assets in a temporary directory and never runs
  `rm -rf www`.
- The app module now follows the official Capacitor 7.6.11 Gradle application style, applies the generated `capacitor.build.gradle`, and checks the matching AGP 8.7.2 / Gradle 8.11.1 pair.
- Restored the non-exported FileProvider and its legacy path resource from the previous Android manifest to avoid dropping an existing integration point.
- Reminder scheduling now commits its metadata before setting the alarm and rolls back metadata if Android rejects scheduling. Reminder restoration handles both device boot and app package replacement;
  granting notification permission also re-registers future saved reminders.
- Added static regression checks for reminder recovery and non-destructive build
  preparation.
- No fabricated npm lockfile was added in the offline analysis environment.
  The first CI run generates a real lockfile and uploads it with the bootstrap
  artifact; the Termux bridge commits that exact file to the isolated branch and
  waits for a second build using `npm ci`. Only the second build is downloaded
  as the final APK.

Reminder delivery remains inexact because it uses `setAndAllowWhileIdle`; Android may defer delivery under power-management policies.

A Termux bridge script is included only to create/push the isolated `cleanroom-release` branch, watch CI, and download the signed artifact. It refuses to overwrite an existing remote branch, never changes `main`, never creates a GitHub Release, and never installs the APK.

These checks do not replace a real Gradle build, emulator/device test, or signed
upgrade test from the installed 1.4.0 application.


## CI correction after first isolated-branch run

The first GitHub Actions run stopped during Android SDK setup because the v3
setup action requested Google's retired `tools` SDK package. The workflow now
uses `android-actions/setup-android@v4` and explicitly installs only
`platform-tools`; Android platform 35 and build-tools 35.0.0 remain installed
by the following SDK manager step. A separate Termux bridge script updates the
already-existing `cleanroom-release` branch with a normal forward commit,
checks `git diff --cached --check`, watches a newly-triggered CI run, and then
continues the lockfile bootstrap and final artifact verification. It never
force-pushes or changes `main`.
