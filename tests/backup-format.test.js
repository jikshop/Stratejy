const fs = require('fs');
const vm = require('vm');
const assert = require('assert');
const html = fs.readFileSync('web/index.html', 'utf8');
function extract(name) {
  const prefix = name === 'backupDigest' ? 'async function ' : 'function ';
  const start = html.indexOf(`${prefix}${name}(`);
  assert.notStrictEqual(start, -1, `${name} must exist`);
  let depth = 0, opened = false, quote = null, escape = false;
  for (let i = html.indexOf('{', start); i < html.length; i++) {
    const c = html[i];
    if (quote) { if (escape) escape = false; else if (c === '\\') escape = true; else if (c === quote) quote = null; continue; }
    if (c === '"' || c === "'" || c === '`') { quote = c; continue; }
    if (c === '{') { depth++; opened = true; }
    if (c === '}' && opened && --depth === 0) return html.slice(start, i + 1);
  }
  throw new Error(`could not extract ${name}`);
}
const names = ['canonicalBackupValue','backupDigest','validateNotebook','normalizeNotebook','validateTheme','validateReminders'];
const { webcrypto } = require('crypto');
const { TextEncoder } = require('util');
const ctx = { Set, JSON, Object, Array, Number, String, Error, globalThis: { crypto: webcrypto, TextEncoder }, crypto: webcrypto, TextEncoder, Uint8Array };
vm.runInNewContext(names.map(extract).join('\n') + '\nthis.api={' + names.join(',') + '};', ctx);
const api = ctx.api;
assert.ok(html.includes("format:'daftarche-rahbord-backup',formatVersion:2"));
assert.ok(html.includes('if(!writeStoredValue(backupKey'));
assert.ok(html.includes('await native.restoreReminders({reminders})'));
assert.ok(html.includes('const expected=parsed.integrity.digest'));
assert.ok(html.includes('const written=[]'));
assert.ok(html.includes('for(const key of written.reverse())'), 'failed restore must roll back changed storage keys');
const notebook = {
  strategies: [{ id: 's1', name: 'راهبرد', steps: [['مرحله اول', '', ''], ['مرحله دوم', '', '']] }],
  runs: [{ id: 'r1', strategyId: 's1', strategySnapshot: { id: 's1', name: 'راهبرد', steps: [['مرحله اول','',''],['مرحله دوم','','']] }, status: 'active', current: 0, states: ['done','current'], notes: '', stepNotes: {0:'شاهد'}, history: [] }],
  activeRunId: 'r1', futureUnknownField: { preserved: true }
};
assert.strictEqual(api.validateNotebook(notebook), true);
const legacy = { strategies: notebook.strategies, runs: [{ ...notebook.runs[0], stepNotes: undefined, history: undefined }], futureField: { keep: true } };
const normalized = api.normalizeNotebook(legacy);
assert.deepStrictEqual(JSON.parse(JSON.stringify(normalized.runs[0].stepNotes)), {});
assert.deepStrictEqual(JSON.parse(JSON.stringify(normalized.runs[0].history)), []);
assert.strictEqual(normalized.activeRunId, 'r1');
assert.deepStrictEqual(JSON.parse(JSON.stringify(normalized.futureField)), { keep: true });
assert.throws(() => api.validateNotebook({ ...notebook, strategies: [{ ...notebook.strategies[0] }, { ...notebook.strategies[0] }] }), /شناسه/);
assert.throws(() => api.validateNotebook({ ...notebook, runs: [{ ...notebook.runs[0], states: ['done'] }] }), /ارتباط اجرا/);
assert.strictEqual(api.validateTheme({ level: 'balanced', mode: 'system', accent: 'teal', density: 'comfortable', futureThemeFlag: 1 }), true);
assert.throws(() => api.validateTheme({ mode: 'neon' }), /پوسته/);
assert.strictEqual(api.validateReminders([{ id: 12, at: Date.now() + 60000, title: 'عنوان', body: 'متن' }]), true);
assert.strictEqual(api.validateReminders([{ id: 13, at: Date.now() + 60000, title: 'چرخه', body: 'متن', repeat: 'weekly', scope: 'cycle' }]), true);
assert.throws(() => api.validateReminders([{ id: 14, at: Date.now() + 60000, title: 'عنوان', body: 'متن', repeat: 'monthly' }]), /یادآور/);
assert.throws(() => api.validateReminders([{ id: 15, at: Date.now() + 60000, title: 'عنوان', body: 'متن', scope: 'unknown' }]), /یادآور/);
assert.throws(() => api.validateReminders([{ id: -1, at: 0, title: '', body: '' }]), /یادآور/);
const canonicalA = api.canonicalBackupValue({ z: 1, a: { y: 2, b: 3 } });
const canonicalB = api.canonicalBackupValue({ a: { b: 3, y: 2 }, z: 1 });
assert.strictEqual(JSON.stringify(canonicalA), JSON.stringify(canonicalB));
(async () => { const digestA = await api.backupDigest({ z: 1, a: 2 }); const digestB = await api.backupDigest({ a: 2, z: 1 }); assert.strictEqual(digestA, digestB); assert.match(digestA, /^[a-f0-9]{64}$/); console.log('PASS: v2 backup schema, legacy normalization, nested validation, reminder validation, and canonical SHA-256 integrity'); })().catch(e => { console.error(e); process.exitCode = 1; });
