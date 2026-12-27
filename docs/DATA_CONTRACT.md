# Daftarche Rahbord — Data Contract

## Compatibility policy

The first clean-room release MUST preserve the existing WebView
origin and storage keys. No destructive migration is permitted.

## Existing storage keys

### strategy_notebook_v1

JSON object:
- strategies: array
- runs: array
- activeRunId: string | null (optional legacy-compatible pointer to the active run)

Strategy fields:
- id
- name
- category
- description
- goal
- criteria
- steps
- created
- updated

Each step contains:
- title
- description
- expected output

Run fields:
- id
- strategyId
- strategySnapshot
- started
- status
- current
- states
- notes
- stepNotes
- history
- finished (when completed)
- evaluation (when completed)

Step states:
- current
- pending
- done
- failed
- review

Run status:
- active
- completed

### rahbord_theme_v1

JSON object:
- level
- mode
- accent
- density

### rahbord_overlay_enabled

Legacy string flag:
- "1" means enabled
- missing key means disabled

### Native Android preferences

`rahbord_reminders` stores one JSON record per reminder under `r_<id>`:
- `at`: next scheduled Unix timestamp in milliseconds
- `title`, `body`
- `repeat`: `none`, `daily`, or `weekly` (legacy records default to `none`)
- `scope`: `custom`, `cycle`, or `step` (legacy records default to `custom`)

`rahbord_overlay` stores the explicit native enablement state. An explicit stop
from the floating card disables this flag, so later progress updates cannot
restart the service without a new user enable action.

`rahbord_overlay_state` stores the last displayed title, step, progress and
visual theme so Android can recreate the foreground overlay after process death.

`rahbord_display` stores the user's immersive/fullscreen preference. On Android
11 and later the system bars are controlled through `WindowInsetsController`;
older supported Android versions use immersive system UI flags.

## Safety rules

1. Never clear localStorage.
2. Never overwrite a key before a verified backup exists.
3. Never discard unknown fields during import or migration.
4. Preserve completed and active runs.
5. Preserve strategy snapshots even if the original strategy was deleted.
6. Invalid JSON must be reported, not silently replaced.
7. Migration must be idempotent.
8. The old application must remain installable and usable until
   upgrade and data verification succeed.
9. Keep the origin https://localhost.
10. Do not use Android backup restoration as the only migration method.
11. On cold start, restore activeRunId; if absent, recover the most recent active run without discarding any run.
12. A normal Start action resumes the existing active run for that strategy; only the explicit Restart action creates another run.
13. All application-owned writes must pass through the verified persistence gateway and read-back check.

## Release gate

A release is blocked until:
- legacy storage is readable after upgrade;
- strategy and run counts match;
- active and completed runs remain intact;
- notes, history, and theme settings match;
- backup export and restore are tested.


## Backup format v2

- Envelope: `format=daftarche-rahbord-backup`, `formatVersion=2`.
- Sections: notebook, validated theme settings, floating-overlay flag, and Android reminder metadata when the native plugin is available.
- Integrity: SHA-256 over canonical JSON with recursively sorted object keys; arrays retain their order.
- Restore validates the complete notebook graph, theme values, reminder IDs/timestamps, recurrence/scope, and digest before replacing data.
- A verified local snapshot of all affected web storage keys and existing reminder metadata is written before restore. Web keys are restored if any later step fails; the native reminder API uses a single preferences commit and attempts to restore prior alarms on scheduling failure.
- Legacy flat JSON backups containing `strategies` and `runs` remain importable. Missing legacy `stepNotes`, `history`, and `notes` receive safe defaults; unknown fields are retained. Legacy restore does not overwrite theme or reminder settings.
- Reminder restore is a replace operation only after explicit user confirmation. Expired reminders are retained as metadata but are not rescheduled.
