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
    if (quote) { if (escape) escape = false; else if (c === '\\') escape = true; else if (c === quote) quote = null; continue; }
    if (c === '"' || c === "'" || c === '`') { quote = c; continue; }
    if (c === '{') { depth++; opened = true; }
    if (c === '}' && opened && --depth === 0) return html.slice(start, i + 1);
  }
  throw new Error(`could not extract ${name}`);
}
function makeContext(fileText, FileReaderImpl=undefined) {
  const store = new Map([['strategy_notebook_v1', JSON.stringify({strategies:[{id:'old',name:'قدیمی',steps:[['مرحله']]}],runs:[],activeRunId:null})]]);
  const calls = [];
  const context = {
    KEY:'strategy_notebook_v1', THEME_KEY:'rahbord_theme_v1',
    storageLoadError:null, rawRecoveryExported:false, backupExported:false, themeLoadError:null,
    data:{strategies:[{id:'old',name:'قدیمی',steps:[['مرحله']]}],runs:[],activeRunId:null},
    currentRunId:null, selectedStep:0, themeStored:{}, activeProjectSpaceId:null,
    confirm:()=>true, JSON, Date, Error, Array, Object, Number, String, Set,
    console:{error(){}},
    toast:m=>calls.push(['toast',m]),
    validateNotebook:()=>true, normalizeNotebook:x=>x,
    validateTheme:()=>true, validateReminders:()=>true,
    backupDigest:async()=> 'a'.repeat(64),
    readStoredValue:k=>store.has(k)?store.get(k):null,
    writeStoredValue:(k,v)=>{store.set(k,v);return true},
    removeStoredValue:k=>{store.delete(k);return true},
    nativeBridge:()=>null,
    renderHome:()=>calls.push('home'), renderLibrary:()=>calls.push('library'),
    renderKanban:()=>calls.push('kanban'), renderProjectHub:()=>calls.push('projects'),
    loadThemeControls:()=>calls.push('theme'), syncNativeRun:()=>calls.push('native'),
    syncKanbanHomeWidget:()=>calls.push('widget'),
    FileReader:FileReaderImpl,
  };
  const file={text:async()=>fileText};
  const event={target:{files:[file],value:'selected.json'}};
  vm.runInNewContext(`${extractFunction('importData')}; this.run=importData;`,context);
  return {context,event,store,calls};
}
// The real input must be nested in and cover the visible control so Android receives a direct touch on input.
assert.match(html, /<label class="btn subtle file-picker-label">⇧ بازیابی<input type="file" id="importFile" accept="application\/json,\.json" class="file-picker-input"/);
assert.equal((html.match(/id="importFile"/g)||[]).length,1,'exactly one restore input must exist; duplicate IDs can misroute selection');
assert.match(html, /\.file-picker-input\{position:absolute!important;inset:0!important;width:100%!important;height:100%!important;opacity:0!important;display:block!important/);
assert.doesNotMatch(html, /id="importFile"[^>]+class="hidden"/);
assert.doesNotMatch(html, /id="importFile"[^>]+z-index:-1/);
assert.match(html, /if\(typeof FileReader==='function'\)/, 'Android WebView should use the established FileReader path first');
assert.match(html, /file\.text\(\)\.then\(resolve,reject\)/, 'Blob.text must remain a fallback');

(async()=>{
  const notebook={strategies:[{id:'new',name:'بازیابی‌شده',steps:[['مرحله جدید']]}],runs:[],activeRunId:null,projectSpaces:[{id:'p1',name:'فضا',template:'trello',columns:[{id:'c1',name:'کارها'}],items:[]}]};
  const payload={format:'daftarche-rahbord-backup',formatVersion:2,app:{packageId:'ir.azmoonyar.daftarchestrategy'},sections:{notebook,theme:{level:'balanced',mode:'system',accent:'teal',density:'comfortable'},overlayEnabled:false,reminders:[],remindersIncluded:false}};
  payload.integrity={algorithm:'SHA-256',digest:'a'.repeat(64)};
  const ok=makeContext(JSON.stringify(payload));
  await ok.context.run(ok.event);
  assert.strictEqual(JSON.parse(ok.store.get('strategy_notebook_v1')).strategies[0].id,'new','backup must replace stored notebook even after app restart');
  assert.strictEqual(ok.context.data.strategies[0].id,'new','in-memory notebook must be replaced');
  assert.ok([...ok.store.keys()].some(k=>k.startsWith('strategy_notebook_v1_preimport_')),'pre-import recovery snapshot must be retained');
  for(const view of ['home','library','kanban','projects','theme','native','widget'])assert.ok(ok.calls.includes(view),`${view} must refresh after restore`);
  assert.strictEqual(ok.event.target.value,'','file input must reset after restore');

  class FakeFileReader {
    constructor(text) { this.text = text; }
    readAsText(file, encoding) {
      assert.strictEqual(encoding, 'UTF-8');
      this.result = this.text;
      this.onload();
    }
  }
  const readerText=JSON.stringify(payload);
  const ReaderForPayload=class extends FakeFileReader { constructor(){super(readerText);} };
  const readerPath=makeContext(readerText,ReaderForPayload);
  await readerPath.context.run(readerPath.event);
  assert.strictEqual(JSON.parse(readerPath.store.get('strategy_notebook_v1')).strategies[0].id,'new','FileReader path must import selected JSON in Android WebView');

  const badPayload={...payload,sections:{...payload.sections,notebook:{strategies:[],runs:[]}}};
  badPayload.integrity={algorithm:'SHA-256',digest:'b'.repeat(64)};
  const bad=makeContext(JSON.stringify(badPayload));
  const before=bad.store.get('strategy_notebook_v1');
  await bad.context.run(bad.event);
  assert.strictEqual(bad.store.get('strategy_notebook_v1'),before,'invalid backup must not change current data');
  console.log('PASS: restore after restart, FileReader and Blob.text paths, verified pre-import snapshot, UI refresh, file input reset, and invalid-integrity rejection');
})().catch(error=>{console.error(error);process.exitCode=1});
