const fs = require('fs');
const assert = require('assert');
const vm = require('vm');
const html = fs.readFileSync('web/index.html', 'utf8');
function extract(name) {
  const re = new RegExp(`function ${name}\\([^\\n]*?\\n?[^]*?`);
  const start = html.indexOf(`function ${name}(`);
  assert.notStrictEqual(start, -1, `${name} must exist`);
  let depth = 0, opened = false, quote = null, escape = false;
  for (let i = html.indexOf('{', start); i < html.length; i++) {
    const c = html[i];
    if (quote) { if (escape) escape = false; else if (c === '\\\\') escape = true; else if (c === quote) quote = null; continue; }
    if (c === '"' || c === "'" || c === '`') { quote = c; continue; }
    if (c === '{') { depth++; opened = true; }
    if (c === '}' && opened && --depth === 0) return html.slice(start, i + 1);
  }
  throw new Error(`could not extract ${name}`);
}
const source = ['writeStoredValue', 'restoreLastCommittedNotebook', 'commitNotebook'].map(extract).join('\n');
let raw = '{"strategies":[{"id":"s1"}],"runs":[],"activeRunId":null}';
let failWrite = false;
const store = { getItem: k => k === 'strategy_notebook_v1' ? raw : null, setItem: (k,v) => { if (failWrite) throw new Error('quota'); raw = v; } };
const ctx = { localStorage: store, KEY: 'strategy_notebook_v1', data: {strategies:[{id:'s1'}],runs:[],activeRunId:null}, lastGoodNotebookRaw: raw, currentRunId: null, storageLoadError: null, toast: () => {}, console: {error:()=>{}}, JSON };
vm.runInNewContext(`${source}; result = commitNotebook();`, ctx);
assert.strictEqual(ctx.result, true, 'verified commit should succeed');
assert.strictEqual(JSON.parse(raw).strategies[0].id, 's1');
ctx.data.strategies.push({id:'unsaved'});
failWrite = true;
vm.runInNewContext(`${source}; result = commitNotebook();`, ctx);
assert.strictEqual(ctx.result, false, 'failed write must not be reported as success');
assert.deepStrictEqual(Array.from(ctx.data.strategies, x => x.id), ['s1'], 'failed write must roll in-memory state back to last committed snapshot');
assert.strictEqual(JSON.parse(raw).strategies.length, 1, 'previous stored record must remain intact');
console.log('PASS: verified writes, quota failure handling, and rollback to last committed state');
