#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

echo '[1/5] Installing project dependencies'
if [[ -s package-lock.json ]]; then
  npm ci --no-audit --no-fund
else
  echo 'No committed npm lockfile yet; generating the first lockfile in this CI run.'
  npm install --no-audit --no-fund --package-lock=true
fi
[[ -s package-lock.json ]] || { echo 'ERROR: npm did not generate package-lock.json' >&2; exit 12; }
npm ls --depth=0

echo '[2/5] Running automated regression and safety tests'
npm test

echo '[3/5] Checking JavaScript syntax'
npm run test:syntax
python3 scripts/check-web-syntax.py

echo '[4/5] Auditing source snapshot, data safety, XML and project configuration'
bash scripts/check-project.sh

echo '[5/5] Preparing a clean native Android project'
npm run prepare:android

echo
echo 'PREPARATION COMPLETE'
echo 'The generated Android project is ready for Gradle CI.'
echo 'A signed APK is accepted only after package/version and previous-certificate checks pass.'
