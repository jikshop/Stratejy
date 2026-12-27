# Clean Room 1.5.1 — Step-note persistence repair

## Confirmed defect
The step evidence textarea had no input autosave handler. Its value was copied into `run.stepNotes` only when a step-status button was pressed. Moving to another step, leaving the run view, or starting another run could therefore discard the text still present only in the textarea.

## Repair
- Save the active step note on every input event.
- Save before changing steps, leaving the run view, changing step status, finishing a run, or starting another run.
- Save on page hide / document visibility loss as an additional safeguard.
- Catch and report localStorage write failures instead of silently treating them as success.
- Bump Android version to 1.5.1 / versionCode 4 so it can upgrade the installed 1.5.0 / code 3 app.
- Change the service-worker cache name to invalidate the previous web shell.

## Validation scope
The regression test verifies autosave wiring, persistence before navigation/start actions, and explicit reporting of storage write failures. Device-level verification is still required after installation.

## Persistence repair follow-up

The uploaded Fixed7 snapshot was reviewed and the following defects were confirmed in `web/index.html`:

- `currentRunId` was initialized to `null` on every cold start and was not restored from persisted notebook data.
- `startRun(id)` always inserted a new active run, even when the same strategy already had an active run.
- Notebook and run write paths duplicated direct LocalStorage writes and did not consistently verify read-back or roll in-memory state back after a failed commit.

The follow-up repair keeps the legacy origin and storage keys, adds an optional `activeRunId` field to the existing notebook record, restores an active run on cold start, makes normal Start resume the existing active run for the same strategy, and reserves new-run creation for the explicit Restart action. A central guarded storage gateway now handles application reads, verified writes and verified removals. Failed notebook commits restore the last verified snapshot in memory and attempt to preserve/re-verify the prior stored value.

Regression coverage now includes step-note persistence, active-run resume/restart behavior, verified write/read-back, quota failure and rollback. These are automated source-level tests; they do not replace a signed APK upgrade test on the user's device. The app remains at versionName 1.5.1 / versionCode 4 for the unreleased candidate. No APK has been built, signed, downloaded or installed by this follow-up review.
