const fs = require('fs');
const assert = require('assert');
const vm = require('vm');
const html = fs.readFileSync('web/index.html', 'utf8');
function extractFunction(name) {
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
assert.ok(html.includes("currentRunId=(data.activeRunId&&data.runs.some(r=>r.id===data.activeRunId&&r.status==='active')?data.activeRunId:data.runs.find(r=>r.status==='active')?.id)||null"), 'cold start must restore the active run');
assert.ok(html.includes('data.activeRunId=r.id'), 'active run id must be part of the saved notebook record');
assert.ok(html.includes("let existing=!forceNew&&data.runs.find(x=>x.strategyId===id&&x.status==='active')"), 'normal Start must resume an existing active run');
assert.ok(html.includes('startRun(r.strategyId,true)'), 'explicit restart must be the only path forcing a new run');
assert.ok(html.includes('if(data.activeRunId===r.id)data.activeRunId=null'), 'completed run must clear the active pointer');
assert.ok(html.includes('function commitNotebook()') && html.includes('writeStoredValue(KEY,raw)'), 'notebook writes must use central commit');

const source = extractFunction('startRun');
const strategy = {id:'strategy-1',name:'Test',steps:[['one'],['two'],['three']]};
const active = {id:'run-existing',strategyId:'strategy-1',status:'active',current:2,states:['done','done','current'],stepNotes:{1:'saved evidence'}};
const context = {data:{strategies:[strategy],runs:[active]},currentRunId:null,selectedStep:0,saveStepNote:()=>true,getStrategy:()=>strategy,uid:()=> 'run-new',persist:()=>true,showView:v=>{context.view=v},JSON,Math};
vm.runInNewContext(`${source}; startRun('strategy-1');`, context);
assert.strictEqual(context.data.runs.length,1,'normal Start must not create a duplicate active run');
assert.strictEqual(context.currentRunId,'run-existing','normal Start must resume the existing run');
assert.strictEqual(context.selectedStep,2,'resumed run must restore its selected stage');
assert.strictEqual(context.data.activeRunId,'run-existing');
vm.runInNewContext(`${source}; startRun('strategy-1',true);`, context);
assert.strictEqual(context.data.runs.length,2,'explicit restart must preserve old run and create a new one');
assert.strictEqual(context.currentRunId,'run-new');
assert.strictEqual(context.data.runs[0].stepNotes && Object.keys(context.data.runs[0].stepNotes).length,0);
console.log('PASS: active run restoration, resume semantics, explicit restart, and verified commit guards');
