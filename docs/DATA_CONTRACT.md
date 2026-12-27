# Daftarche Rahbord — Data Contract

## Compatibility policy

The first clean-room release MUST preserve the existing WebView
origin and storage keys. No destructive migration is permitted.

## Existing storage keys

### strategy_notebook_v1

JSON object:
- strategies: array
- runs: array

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

## Release gate

A release is blocked until:
- legacy storage is readable after upgrade;
- strategy and run counts match;
- active and completed runs remain intact;
- notes, history, and theme settings match;
- backup export and restore are tested.
