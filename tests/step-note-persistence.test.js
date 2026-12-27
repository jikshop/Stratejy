const fs = require('fs');
const assert = require('assert');
const vm = require('vm');
const html = fs.readFileSync('web/index.html', 'utf8');

assert.match(html, /<textarea id="stepNote"[^>]*oninput="saveStepNote\(\)"/, 'step note must autosave');
assert.match(html, /function showView\(v\)\{if\(v!=='run'&&!saveStepNote\(\)\)return;/, 'navigation must stop if the pending note cannot be saved');
assert.match(html, /function selectStep\(i\)\{if\(!saveStepNote\(\)\)return;/, 'step changes must stop if the pending note cannot be saved');
assert.match(html, /function setStepState\(i,state\)\{let r=getRun\(\);if\(!r\|\|!saveStepNote\(\)\)return;/, 'status changes must stop if the pending note cannot be saved');

const match = html.match(/function saveStepNote\(\)\{[^\n]*\}/);
assert.ok(match, 'saveStepNote implementation must exist');
const run = { id: 'run-1', stepNotes: {} };
let committed = false;
let fail = false;
let toastMessage = '';
const context = {
  getRun: () => run,
  document: { getElementById: id => id === 'stepNote' ? { value: 'evidence saved during typing' } : null },
  storageLoadError: null,
  selectedStep: 2,
  commitNotebook: () => { if (fail) { toastMessage = 'commit failed'; return false; } committed = true; return true; },
  toast: message => { toastMessage = message; }
};
vm.runInNewContext(`${match[0]}; result = saveStepNote();`, context);
assert.strictEqual(context.result, true);
assert.strictEqual(run.stepNotes[2], 'evidence saved during typing');
assert.strictEqual(committed, true);
fail = true;
vm.runInNewContext(`${match[0]}; result = saveStepNote();`, context);
assert.strictEqual(context.result, false, 'storage failure must be propagated');
console.log('PASS: step notes autosave through the central verified persistence gateway');
