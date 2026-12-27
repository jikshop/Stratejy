'use strict';
const fs = require('fs');
const assert = require('assert');

const web = fs.readFileSync('web/index.html', 'utf8');
const sourceWeb = fs.readFileSync('source/web/index.html', 'utf8');
assert.strictEqual(sourceWeb, web, 'source and packaged web entrypoints must stay identical');

const roadmapRule = web.match(/\.roadmap\{[^}]*\}\.nodes\{[^}]*\}\.node-wrap\{[^}]*\}/);
assert.ok(roadmapRule, 'roadmap must use a responsive wrapping layout');
assert.match(roadmapRule[0], /display:grid/);
assert.match(roadmapRule[0], /repeat\(auto-fit/);
assert.match(roadmapRule[0], /min-width:0/);
assert.doesNotMatch(roadmapRule[0], /min-width:max-content/);
assert.doesNotMatch(roadmapRule[0], /overflow-x:auto/);

const nodeRule = web.match(/\.node\{[^}]*\}/);
assert.ok(nodeRule && /width:100%/.test(nodeRule[0]), 'nodes must fit their grid cells');
assert.match(web, /\.connector\{display:none\}/, 'connector bars must not force horizontal overflow');
assert.match(web, /grid-template-columns:repeat\(auto-fit,minmax\(min\(100%,72px\),1fr\)\)/,
  'small screens must reduce the minimum cell width and wrap nodes');
assert.match(web, /document\.getElementById\('nodes'\)\.innerHTML=s\.steps\.map/,
  'all strategy steps must continue to render in original order');
console.log('PASS: roadmap steps wrap into responsive rows without horizontal overflow; source copies are synchronized');
