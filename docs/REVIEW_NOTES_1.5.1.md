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
