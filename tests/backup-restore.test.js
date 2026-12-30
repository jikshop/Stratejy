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
  vm.runInNewContext(`${extractFunction('restoreBackupText')}; ${extractFunction('importData')}; this.run=importData;`,context);
  return {context,event,store,calls};
}
// Android import must use the same native Storage Access Framework family as export.
assert.match(html, /onclick="importBackup\(\)">⇧ بازیابی/);
assert.match(html, /async function importBackup\(\)[\s\S]*native\.openBackup\(\)/);
assert.match(html, /await restoreBackupText\(picked\.content\)/);
assert.match(html, /async function restoreBackupText\(fileText\)/);
assert.equal((html.match(/id="importFile"/g)||[]).length,1,'browser fallback must have one input only');
assert.match(html, /if\(typeof FileReader==='function'\)/, 'browser fallback should use FileReader when available');
assert.match(html, /file\.text\(\)\.then\(resolve,reject\)/, 'Blob.text must remain a browser fallback');
const nativeJava = fs.readFileSync('android-template/app/src/main/java/ir/azmoonyar/daftarchestrategy/RahbordNativePlugin.java', 'utf8');
assert.match(nativeJava, /public void openBackup\(PluginCall call\)/);
assert.match(nativeJava, /Intent\.ACTION_OPEN_DOCUMENT/);
assert.match(nativeJava, /backupOpenDocumentResult/);
assert.match(nativeJava, /readBackupDocument\(call, appContext, source\)/);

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

  // A valid exported backup must be allowed to repair unreadable current storage.
  const damaged=makeContext(JSON.stringify(payload));
  damaged.context.storageLoadError=new Error('stored notebook JSON is malformed');
  await damaged.context.run(damaged.event);
  assert.strictEqual(JSON.parse(damaged.store.get('strategy_notebook_v1')).strategies[0].id,'new','verified backup must recover unreadable current storage');
  assert.ok([...damaged.store.keys()].some(k=>k.startsWith('strategy_notebook_v1_preimport_')),'raw previous value must be snapshotted before recovery');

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

  // The Android-native picker must hand the exact JSON text to the same restore parser.
  const nativeText=JSON.stringify(payload);
  let passedNativeContent=null;
  const nativeContext={
    nativeBridge:()=>({openBackup:async()=>({selected:true,content:nativeText})}),
    restoreBackupText:async text=>{passedNativeContent=text;},
    console:{error(){}},toast:()=>{},document:{getElementById:()=>null}
  };
  vm.runInNewContext(`${extractFunction('importBackup')}; this.run=importBackup;`,nativeContext);
  await nativeContext.run();
  assert.strictEqual(passedNativeContent,nativeText,'native picker must pass the exact exported JSON without conversion');

  const badPayload={...payload,sections:{...payload.sections,notebook:{strategies:[],runs:[]}}};
  badPayload.integrity={algorithm:'SHA-256',digest:'b'.repeat(64)};
  const bad=makeContext(JSON.stringify(badPayload));
  const before=bad.store.get('strategy_notebook_v1');
  await bad.context.run(bad.event);
  assert.strictEqual(bad.store.get('strategy_notebook_v1'),before,'invalid backup must not change current data');
  console.log('PASS: exact v2 JSON handoff from Android SAF picker, browser fallback, restore after restart, verified pre-import snapshot, UI refresh, and invalid-integrity rejection');
})().catch(error=>{console.error(error);process.exitCode=1});
