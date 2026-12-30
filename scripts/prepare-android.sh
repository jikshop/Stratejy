#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

command -v node >/dev/null || { echo "ERROR: Node.js is required" >&2; exit 10; }
command -v npm >/dev/null || { echo "ERROR: npm is required" >&2; exit 11; }
[[ -s web/index.html ]] || { echo "ERROR: source web/index.html is missing" >&2; exit 12; }
[[ -s capacitor.config.json ]] || { echo "ERROR: Capacitor config is missing" >&2; exit 12; }
[[ -x node_modules/.bin/cap ]] || { echo "ERROR: local Capacitor CLI is not installed; run npm install first" >&2; exit 12; }

# Never delete or silently reuse generated output. A clean CI workspace is required.
for path in www android; do
  if [[ -e "$path" || -L "$path" ]]; then
    echo "ERROR: '$path' already exists. Refusing to overwrite user/build data." >&2
    exit 20
  fi
done

STAGE="$(mktemp -d "$ROOT/.rahbord-www-stage.XXXXXX")"
cleanup() { if [[ -n "${STAGE:-}" && -d "$STAGE" ]]; then rm -rf -- "$STAGE"; fi; }
trap cleanup EXIT
cp -a web/. "$STAGE/"
mv -T -- "$STAGE" "$ROOT/www"

./node_modules/.bin/cap add android
./node_modules/.bin/cap sync android

APP="android/app/src/main"
JAVA="$APP/java/ir/azmoonyar/daftarchestrategy"
mkdir -p "$JAVA" "$APP/res"
cp android-template/app/src/main/java/ir/azmoonyar/daftarchestrategy/*.java "$JAVA/"
cp android-template/app/src/main/AndroidManifest.xml "$APP/AndroidManifest.xml"
cp android-template/app/build.gradle android/app/build.gradle
cp -a reference/android-res/. "$APP/res/"
cp -a android-template/app/src/main/res/. "$APP/res/"
mkdir -p "$APP/assets"
cp capacitor.config.json "$APP/assets/capacitor.config.json"

# Verify the generated Capacitor project and release identity before Gradle runs.
[[ -s android/gradlew ]] || { echo "ERROR: Gradle wrapper was not generated" >&2; exit 21; }
[[ -s android/build.gradle ]] || { echo "ERROR: Android root Gradle file is missing" >&2; exit 21; }
[[ -s android/gradle/wrapper/gradle-wrapper.properties ]] || { echo "ERROR: Gradle wrapper properties are missing" >&2; exit 21; }
[[ -s android/app/capacitor.build.gradle ]] || { echo "ERROR: Capacitor Gradle integration file is missing" >&2; exit 21; }
grep -q "com.android.tools.build:gradle:8.7.2" android/build.gradle || { echo "ERROR: Capacitor 7 Android Gradle Plugin version mismatch" >&2; exit 21; }
grep -q 'gradle-8.11.1-all.zip' android/gradle/wrapper/gradle-wrapper.properties || { echo "ERROR: Capacitor 7 Gradle wrapper version mismatch" >&2; exit 21; }
grep -q "apply from: 'capacitor.build.gradle'" android/app/build.gradle || { echo "ERROR: Capacitor Gradle integration is not applied" >&2; exit 21; }
grep -q 'ir.azmoonyar.daftarchestrategy' android/app/build.gradle || { echo "ERROR: application ID mismatch" >&2; exit 22; }
grep -q 'versionCode 13' android/app/build.gradle || { echo "ERROR: versionCode mismatch" >&2; exit 22; }
grep -q 'versionName "1.7.2"' android/app/build.gradle || { echo "ERROR: versionName mismatch" >&2; exit 22; }
grep -q 'androidScheme' capacitor.config.json || { echo "ERROR: HTTPS origin configuration missing" >&2; exit 22; }
[[ -s "$APP/assets/public/index.html" ]] || { echo "ERROR: Capacitor web assets missing" >&2; exit 23; }
[[ -s "$JAVA/RahbordNativePlugin.java" ]] || { echo "ERROR: native plugin missing" >&2; exit 23; }

chmod +x android/gradlew
echo "ANDROID PREPARATION PASSED"
echo "Application ID: ir.azmoonyar.daftarchestrategy"
echo "Version: 1.7.2 (13)"
echo "Web origin: https://localhost"
