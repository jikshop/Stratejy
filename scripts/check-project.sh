#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
for script in scripts/*.sh; do bash -n "$script"; done
python3 - <<'PY'
import json, hashlib
from pathlib import Path
root=Path('.')
manifest=json.loads((root/'SOURCE_MANIFEST.json').read_text())
errors=[]
for item in manifest:
    p=root/item['path']
    if not p.is_file(): errors.append(f'MISSING {item["path"]}'); continue
    b=p.read_bytes()
    if len(b)!=item['size']: errors.append(f'SIZE {item["path"]}')
    elif hashlib.sha256(b).hexdigest()!=item['sha256']: errors.append(f'HASH {item["path"]}')
print(f'Snapshot files: {len(manifest)}; errors: {len(errors)}')
for e in errors: print(e)
if errors: raise SystemExit(1)
PY
npm test
python3 scripts/check-web-syntax.py
python3 - <<'PY'
import xml.etree.ElementTree as ET
from pathlib import Path
for p in [*Path('android-template/app/src/main').rglob('*.xml'), *Path('reference/android-res').rglob('*.xml')]:
    ET.parse(p); print('XML PASS:',p)
PY
if grep -Eq 'localStorage\.(setItem|removeItem|clear)' migration/audit.js; then
  echo 'ERROR: migration audit contains a storage mutation'; exit 2
fi
if grep -q 'migrateStoredWording();' web/index.html; then
  echo 'ERROR: destructive wording migration still runs'; exit 3
fi
python3 - <<'PY'
from pathlib import Path
manifest=Path('android-template/app/src/main/AndroidManifest.xml').read_text()
boot=Path('android-template/app/src/main/java/ir/azmoonyar/daftarchestrategy/RahbordBootReceiver.java').read_text()
plugin=Path('android-template/app/src/main/java/ir/azmoonyar/daftarchestrategy/RahbordNativePlugin.java').read_text()
gradle=Path('android-template/app/build.gradle').read_text()
checks={
 'package replacement receiver action': 'android.intent.action.MY_PACKAGE_REPLACED' in manifest,
 'boot receiver action': 'android.intent.action.BOOT_COMPLETED' in manifest,
 'reminder restore helper': 'restorePendingReminders' in boot,
 'permission grant restores reminders': 'RahbordBootReceiver.restorePendingReminders(getContext(), false)' in plugin,
 'Capacitor Gradle integration': "apply from: 'capacitor.build.gradle'" in gradle,
 'stable application ID': "applicationId 'ir.azmoonyar.daftarchestrategy'" in gradle,
 'upgrade version code': 'versionCode 11' in gradle,
}
for name,ok in checks.items():
    print(('PASS' if ok else 'FAIL') + ': ' + name)
if not all(checks.values()): raise SystemExit(4)
PY
echo 'PROJECT AUDIT PASSED'
