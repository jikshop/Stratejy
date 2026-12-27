const fs = require('fs');
const vm = require('vm');
const assert = require('assert');
const source = fs.readFileSync('migration/audit.js', 'utf8');
function runAudit(values) {
  let writes = 0;
  const storage = {
    getItem(k) { return Object.prototype.hasOwnProperty.call(values, k) ? values[k] : null; },
    setItem() { writes++; throw new Error('write forbidden'); },
    removeItem() { writes++; throw new Error('delete forbidden'); },
    clear() { writes++; throw new Error('clear forbidden'); }
  };
  const context = { localStorage: storage, location: { origin: 'https://localhost' },
    Date, Object, Array, JSON, Set, window: {} };
  vm.runInNewContext(source, context);
  const report = context.window.RahbordMigrationAudit.audit();
  assert.strictEqual(report.readOnly, true);
  assert.strictEqual(writes, 0);
  return report;
}
const valid = runAudit({
  strategy_notebook_v1: JSON.stringify({
    strategies: [{ id: 's1', name: 'نمونه', steps: [['عنوان', 'شرح', 'خروجی']] }],
    runs: [{ id: 'r1', status: 'active', current: 0, states: ['current'], stepNotes: {}, history: [] },
      { id: 'r2', status: 'completed', current: 0, states: ['done'], stepNotes: {}, history: [] }]
  }),
  rahbord_theme_v1: JSON.stringify({ mode: 'dark', accent: 'teal', unknownFutureField: 1 }),
  rahbord_overlay_enabled: '1'
});
assert.strictEqual(valid.entries.strategy_notebook_v1.valid, true);
assert.strictEqual(valid.entries.strategy_notebook_v1.strategies, 1);
assert.strictEqual(valid.entries.strategy_notebook_v1.activeRuns, 1);
assert.strictEqual(valid.entries.strategy_notebook_v1.completedRuns, 1);
assert.strictEqual(valid.entries.rahbord_theme_v1.valid, true);
assert.strictEqual(valid.entries.rahbord_overlay_enabled.enabled, true);
console.log('PASS: valid legacy data');
const badJson = runAudit({ rahbord_theme_v1: '{broken' });
assert.strictEqual(badJson.entries.rahbord_theme_v1.error, 'INVALID_JSON');
console.log('PASS: invalid JSON');
const badSchema = runAudit({ strategy_notebook_v1: JSON.stringify({ strategies: 'x', runs: [] }) });
assert.strictEqual(badSchema.entries.strategy_notebook_v1.valid, false);
assert.ok(badSchema.entries.strategy_notebook_v1.issues.includes('STRATEGIES_NOT_ARRAY'));
console.log('PASS: invalid root schema');
const badNested = runAudit({ strategy_notebook_v1: JSON.stringify({
  strategies: [{ id: 's', name: 'bad', steps: [['only two', 'fields']] }],
  runs: [{ id: 'r', status: 'active', current: -1, states: ['unknown'], stepNotes: null, history: null }]
}) });
assert.strictEqual(badNested.entries.strategy_notebook_v1.valid, false);
assert.ok(badNested.entries.strategy_notebook_v1.issues.length >= 4);
console.log('PASS: nested record validation');
const missing = runAudit({});
assert.strictEqual(missing.entries.strategy_notebook_v1.exists, false);
assert.strictEqual(missing.entries.rahbord_theme_v1.exists, false);
assert.strictEqual(missing.entries.rahbord_overlay_enabled.exists, false);
console.log('PASS: missing keys');
const badFlag = runAudit({ rahbord_overlay_enabled: 'true' });
assert.strictEqual(badFlag.entries.rahbord_overlay_enabled.valid, false);
console.log('PASS: invalid overlay flag');
console.log('PASS: all read-only audit tests; zero storage mutations');
