# Dashboard widgets 1.6.1

## In-app dashboard
- Four addable widget types: board summary, due/overdue tasks, high-priority tasks, and column distribution.
- Widgets can be removed, reordered, and assigned to a board; an unset board follows the active board.
- Widget configuration is stored in the main notebook record and included in existing backup/restore.

## Android home-screen widget
- Native AppWidgetProvider displays the last synchronized active-board snapshot, counts, and up to three important tasks.
- The widget is refreshed when the app commits notebook data and when Android creates/updates the widget.
- Tapping the widget opens the app.
- No background polling or additional runtime permission is required. The widget intentionally shows the last known snapshot when the app is not running.

## Verification boundaries
- Source-level tests validate manifest registration, widget layout, bridge method, dashboard widget actions, and data binding.
- A real Android SDK build and launcher/device placement test are still required in CI/on a device.
