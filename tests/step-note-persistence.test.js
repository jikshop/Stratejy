const fs = require('fs');
const assert = require('assert');
const vm = require('vm');
const html = fs.readFileSync('web/index.html', 'utf8');

assert.match(html, /<textarea id="stepNote"[^>]*oninput="saveStepNote\(\)"/,
  'step evidence textarea must save as the user types');
assert.match(html, /function showView\(v\)\{if\(v!=='run'\)saveStepNote\(\);/,
  'leaving the run view must save the current step note');
assert.match(html, /function selectStep\(i\)\{saveStepNote\(\);/,
  'switching steps must save the current step note first');
assert.match(html, /function startRun\(id\)\{saveStepNote\(\);/,
  'starting another run must save the current step note first');
assert.match(html, /function setStepState\(i,state\)\{let r=getRun\(\);if\(!r\)return;saveStepNote\(\);/,
  'changing a step state must save its note first');

const match = html.match(/function saveStepNote\(\)\{[^\n]*\}/);
assert.ok(match, 'saveStepNote implementation must exist');
const run = { id: 'run-1', stepNotes: {} };
let stored = null;
let toastMessage = '';
const context = {
  getRun: () => run,
  data: { strategies: [], runs: [run] },
  document: { getElementById: id => id === 'stepNote' ? { value: 'evidence saved during typing' } : null },
  localStorage: { setItem: (key, value) => { assert.strictEqual(key, 'strategy_notebook_v1'); stored = value; } },
  storageLoadError: null,
  selectedStep: 2,
  KEY: 'strategy_notebook_v1',
  JSON,
  console: { error: () => {} },
  toast: message => { toastMessage = message; }
};
vm.runInNewContext(`${match[0]}; result = saveStepNote();`, context);
assert.strictEqual(context.result, true);
assert.strictEqual(run.stepNotes[2], 'evidence saved during typing');
assert.strictEqual(JSON.parse(stored).runs[0].stepNotes[2], 'evidence saved during typing');
assert.strictEqual(toastMessage, '');

const failedContext = {
  ...context,
  localStorage: { setItem: () => { throw new Error('quota'); } },
  selectedStep: 2,
  toast: message => { toastMessage = message; }
};
vm.runInNewContext(`${match[0]}; result = saveStepNote();`, failedContext);
assert.strictEqual(failedContext.result, false, 'storage failure must be reported, not treated as success');
assert.match(toastMessage, /ذخیره یادداشت این مرحله ناموفق بود/);
console.log('PASS: step notes autosave, survive navigation/start actions, and report storage failures');
