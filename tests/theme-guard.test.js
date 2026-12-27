const fs = require('fs');
const vm = require('vm');
const assert = require('assert');
const html = fs.readFileSync('web/index.html', 'utf8');
const start = html.indexOf('const THEME_KEY=');
const end = html.indexOf('async function toggleFullscreen', start);
assert.ok(start >= 0 && end > start, 'complete theme block must exist');
const block = html.slice(start, end);
const resetDefinitions = block.match(/function\s+resetTheme\s*\(/g) || [];
assert.strictEqual(resetDefinitions.length, 1, 'there must be exactly one resetTheme definition');

function environment(initial) {
  const values = { ...initial };
  const calls = [];
  const messages = [];
  const elements = {
    themeLevel: { value: 'balanced' },
    themeMode: { value: 'system' },
    themeAccent: { value: 'teal' },
    themeDensity: { value: 'comfortable' },
    aiPromptFrame: { contentDocument: null }
  };
  const localStorage = {
    getItem(k) { return Object.prototype.hasOwnProperty.call(values, k) ? values[k] : null; },
    setItem(k, v) { calls.push(['set', k, v]); values[k] = v; },
    removeItem(k) { calls.push(['remove', k]); delete values[k]; }
  };
  const context = {
    localStorage,
    readStoredValue(key) { return localStorage.getItem(key); },
    writeStoredValue(key, value) { localStorage.setItem(key, value); return localStorage.getItem(key) === value; },
    removeStoredValue(key) { localStorage.removeItem(key); return localStorage.getItem(key) === null; },
    console: { error() {} },
    toast(message) { messages.push(message); },
    document: {
      getElementById(id) { return elements[id] || { value: '' }; },
      body: { dataset: {} }
    },
    matchMedia() { return { matches: false }; }
  };
  vm.createContext(context);
  vm.runInContext(block, context);
  return { context, values, calls, messages, elements };
}

for (const raw of ['{broken', '[]']) {
  const e = environment({ rahbord_theme_v1: raw, keep_me: 'untouched' });
  e.context.readTheme();
  e.context.saveTheme();
  e.context.resetTheme();
  assert.strictEqual(e.calls.length, 0, 'invalid theme must never be overwritten or removed');
  assert.strictEqual(e.values.rahbord_theme_v1, raw);
  assert.strictEqual(e.values.keep_me, 'untouched');
}
console.log('PASS: malformed theme JSON/schema cannot be saved or reset');

{
  const e = environment({ rahbord_theme_v1: JSON.stringify({ mode: 'light', futureField: 'preserve-me' }) });
  e.context.readTheme();
  e.context.saveTheme();
  const saved = JSON.parse(e.values.rahbord_theme_v1);
  assert.strictEqual(saved.futureField, 'preserve-me');
  assert.strictEqual(saved.mode, 'system');
}
console.log('PASS: valid theme save preserves unknown fields');

{
  const e = environment({ rahbord_theme_v1: JSON.stringify({ mode: 'dark' }), strategy_notebook_v1: 'keep' });
  e.context.readTheme();
  e.context.resetTheme();
  assert.deepStrictEqual(e.calls.map(x => x.slice(0, 2)), [['remove', 'rahbord_theme_v1']]);
  assert.strictEqual(e.values.strategy_notebook_v1, 'keep');
  assert.strictEqual(e.context.readTheme().mode, 'system');
}
console.log('PASS: valid theme reset removes only theme key');
