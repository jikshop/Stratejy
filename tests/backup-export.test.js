const fs = require('fs');
const vm = require('vm');
const assert = require('assert');
const html = fs.readFileSync('web/index.html', 'utf8');

function extractFunction(name) {
  const start = html.indexOf(`async function ${name}(`);
  assert.notStrictEqual(start, -1, `${name} must exist`);
  let depth = 0, opened = false, quote = null, escape = false;
  for (let i = html.indexOf('{', start); i < html.length; i++) {
    const c = html[i];
    if (quote) {
      if (escape) escape = false;
      else if (c === '\\') escape = true;
      else if (c === quote) quote = null;
      continue;
    }
    if (c === '"' || c === "'" || c === '`') { quote = c; continue; }
    if (c === '{') { depth++; opened = true; }
    if (c === '}' && opened && --depth === 0) return html.slice(start, i + 1);
  }
  throw new Error(`could not extract ${name}`);
}

async function scenario(nativeResult, nativeAvailable = true) {
  let exported = false;
  let downloadCalls = 0;
  let savedArgs = null;
  const messages = [];
  const native = nativeAvailable ? {
    async listReminders() { return { reminders: [] }; },
    async saveBackup(args) {
      savedArgs = args;
      if (nativeResult instanceof Error) throw nativeResult;
      return nativeResult;
    }
  } : null;
  const context = {
    storageLoadError: null, themeLoadError: null,
    data: { strategies: [], runs: [], activeRunId: null },
    backupExported: false,
    validateNotebook() { return true; },
    readTheme() { return { level: 'balanced', mode: 'system', accent: 'teal', density: 'comfortable' }; },
    validateTheme() {}, validateReminders() {},
    nativeBridge() { return native; },
    readStoredValue() { return null; },
    async backupDigest() { return 'a'.repeat(64); },
    downloadBackupText() { downloadCalls++; },
    toast(message) { messages.push(message); },
    console: { error() {} }, JSON, Date, Error, Array, Object, Number, String
  };
  vm.runInNewContext(`${extractFunction('exportData')}; this.run=exportData;`, context);
  await context.run();
  exported = context.backupExported;
  return { exported, downloadCalls, savedArgs, messages };
}

(async () => {
  const ok = await scenario({ saved: true, verified: true, bytes: 123, sha256: 'b'.repeat(64) });
  assert.strictEqual(ok.exported, true, 'verified native write should satisfy export prerequisite');
  assert.strictEqual(ok.downloadCalls, 0, 'Android path must not use WebView Blob download');
  assert.ok(ok.savedArgs && ok.savedArgs.filename.endsWith('.json'));
  const payload = JSON.parse(ok.savedArgs.content);
  assert.strictEqual(payload.format, 'daftarche-rahbord-backup');
  assert.strictEqual(payload.formatVersion, 2);
  assert.strictEqual(payload.integrity.algorithm, 'SHA-256');

  const unverified = await scenario({ saved: true, verified: false });
  assert.strictEqual(unverified.exported, false, 'unverified native write must not be marked exported');
  assert.ok(unverified.messages.some(x => x.includes('ناموفق')));

  const failed = await scenario(new Error('provider write failed'));
  assert.strictEqual(failed.exported, false, 'rejected native write must not be marked exported');

  const browser = await scenario(null, false);
  assert.strictEqual(browser.exported, true, 'browser fallback preserves browser export flow');
  assert.strictEqual(browser.downloadCalls, 1);
  assert.ok(browser.messages.some(x => x.includes('درخواست دانلود')));

  console.log('PASS: native backup export waits for verified file write; rejects cancellation/failure; browser fallback remains separate');
})().catch(error => { console.error(error); process.exitCode = 1; });
