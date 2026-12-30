'use strict';
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.resolve(__dirname, '..');
const files = ['web/index.html', 'source/web/index.html'];
for (const relative of files) {
  const html = fs.readFileSync(path.join(root, relative), 'utf8');
  assert.match(html, /class="modal-head-actions"/, `${relative}: editor header actions exist`);
  assert.match(html, /onclick="saveStrategy\(\)"/, `${relative}: header save action invokes shared save routine`);
  assert.match(html, /aria-label="ذخیره راهبرد"/, `${relative}: save action has accessible label`);
  assert.match(html, /class="actions"[\s\S]*?onclick="saveStrategy\(\)"/, `${relative}: bottom save action remains available`);
  assert.match(html, /function saveStrategy\(\)/, `${relative}: shared save routine exists`);
}
const pkg = JSON.parse(fs.readFileSync(path.join(root, 'package.json'), 'utf8'));
assert.equal(pkg.version, '1.7.4');
const gradle = fs.readFileSync(path.join(root, 'android-template/app/build.gradle'), 'utf8');
assert.match(gradle, /versionCode 15/);
assert.match(gradle, /versionName "1\.7\.4"/);
console.log('Save action accessibility tests passed.');
