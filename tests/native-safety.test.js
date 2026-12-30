const fs = require('fs');
const assert = require('assert');
const os = require('os');
const path = require('path');
const cp = require('child_process');
const base = 'android-template/app/src/main';
const manifest = fs.readFileSync(`${base}/AndroidManifest.xml`, 'utf8');
const boot = fs.readFileSync(`${base}/java/ir/azmoonyar/daftarchestrategy/RahbordBootReceiver.java`, 'utf8');
const plugin = fs.readFileSync(`${base}/java/ir/azmoonyar/daftarchestrategy/RahbordNativePlugin.java`, 'utf8');
const receiver = fs.readFileSync(`${base}/java/ir/azmoonyar/daftarchestrategy/RahbordReminderReceiver.java`, 'utf8');
const prepare = fs.readFileSync('scripts/prepare-android.sh', 'utf8');
const gradle = fs.readFileSync('android-template/app/build.gradle', 'utf8');
const workflow = fs.readFileSync('.github/workflows/android-signed-release.yml', 'utf8');
const buildScript = fs.readFileSync('scripts/build-all.sh', 'utf8');
const mainActivity = fs.readFileSync(`${base}/java/ir/azmoonyar/daftarchestrategy/MainActivity.java`, 'utf8');
const pushScript = fs.readFileSync('scripts/push-cleanroom-branch.sh', 'utf8');
const updateScript = fs.readFileSync('scripts/update-cleanroom-branch.sh', 'utf8');

assert.ok(manifest.includes('android.intent.action.BOOT_COMPLETED'));
assert.ok(manifest.includes('android.intent.action.MY_PACKAGE_REPLACED'));
assert.ok(manifest.includes('androidx.core.content.FileProvider'));
assert.ok(manifest.includes('@xml/file_paths'));
assert.ok(boot.includes('Intent.ACTION_MY_PACKAGE_REPLACED'));
assert.ok(boot.includes('restorePendingReminders(context, true)'));
assert.ok(mainActivity.indexOf('registerPlugin(RahbordNativePlugin.class)') < mainActivity.indexOf('super.onCreate(savedInstanceState)'));
const overlayService = fs.readFileSync(`${base}/java/ir/azmoonyar/daftarchestrategy/RahbordOverlayService.java`, 'utf8');
assert.ok(overlayService.includes('rahbord_overlay_state') && overlayService.includes('START_STICKY'), 'overlay progress and theme must survive service recreation');
assert.ok(overlayService.includes('disablePersistentOverlay()'), 'overlay failure and explicit stop must clear enabled state');
assert.ok(overlayService.includes('Math.min(anchorX, metrics.widthPixels - panelWidth - dp(8))'), 'floating panel must stay within display bounds and follow its bubble');
assert.ok(overlayService.includes('accentColor()') && overlayService.includes('themeDensity'), 'floating UI must follow saved theme preferences');
assert.ok(mainActivity.includes('onWindowFocusChanged') && mainActivity.includes('WindowInsetsController'), 'immersive mode must be reapplied after focus changes on modern Android');
assert.ok(mainActivity.includes('rahbord_display') && mainActivity.includes('post(this::applyImmersiveMode)'), 'fullscreen preference must survive activity recreation');
assert.ok(plugin.includes('.commit()'), 'reminder metadata must be persisted synchronously before alarm registration');
assert.ok(plugin.includes('catch (RuntimeException e)'), 'alarm registration failures must be reported and rolled back');
assert.ok(plugin.includes('RahbordBootReceiver.restorePendingReminders(getContext(), false)'));
assert.ok(plugin.includes('public void listReminders(PluginCall call)'), 'Android backup must export stored reminder metadata');
assert.ok(plugin.includes('public void saveBackup(PluginCall call)'), 'Android backup export must use a native document picker');
assert.ok(plugin.includes('Intent.ACTION_CREATE_DOCUMENT'), 'backup must be written through Android Storage Access Framework');
assert.ok(plugin.includes('backupDocumentResult') && plugin.includes('backupSha256'), 'native backup save must read back and verify exact bytes');
assert.ok(plugin.includes('BACKUP_IO.execute') && plugin.includes('rahbord-backup-io'), 'backup file I/O must run off the Android UI thread');
assert.ok(plugin.includes('DocumentsContract.deleteDocument'), 'failed or unverifiable partial backup files should be removed when provider permits');

assert.ok(plugin.includes('call.reject("ذخیره یا راستی‌آزمایی فایل پشتیبان ناموفق بود؛ موفقیت ثبت نشد."'), 'failed file writes must never be reported as successful');

assert.ok(plugin.includes('public void cancelReminder(PluginCall call)'), 'native reminder cancellation must exist');
assert.ok(plugin.includes('RahbordBootReceiver.restorePendingReminders(getContext(), false)'), 'future reminders must be repaired when the list is opened');
assert.ok(plugin.includes('getData().optString("repeat", "none")'), 'daily/weekly recurrence must be validated');
assert.ok(plugin.includes('getData().optString("scope", "custom")'), 'cycle/step reminder scope must be retained');
assert.ok(plugin.includes('public void restoreReminders(PluginCall call)'), 'Android backup must restore reminder metadata');
assert.ok(plugin.includes('boolean restored = rollback.commit()'), 'reminder restore must attempt transactional rollback on alarm failure');
assert.ok(receiver.includes('manager.notify(id, builder.build());'));
const web = fs.readFileSync('web/index.html', 'utf8');
assert.ok(web.includes("typeof native.saveBackup==='function'") && web.includes('!saved?.verified'), 'Android backup success must wait for native write verification');
assert.ok(web.includes('id="reminderRepeat"') && web.includes('value="daily"') && web.includes('value="weekly"'));
assert.ok(web.includes('function loadReminderList()') && web.includes('function editReminder(id)') && web.includes('function deleteReminder(id)'));
assert.ok(web.includes('id="reminderScope"') && web.includes('value="cycle"') && web.includes('value="step"'));
assert.ok(web.includes('loadReminderList();'), 'reminder list must load on app startup');
assert.ok(receiver.includes('saved.put("scope", scope)'), 'recurring reminders must retain cycle/step scope');
assert.ok(receiver.includes('scheduleNext(context, id, title, body, repeat, scope, scheduledAt)'), 'recurring reminders must reschedule after successful delivery');
assert.ok(receiver.includes('Calendar.DATE'), 'daily/weekly recurrence must use calendar days to respect local time changes');
assert.ok(receiver.includes('Intent nextIntent = new Intent(context, RahbordReminderReceiver.class);'), 'recurring reminder broadcast intent must use a distinct variable name from the Calendar');
assert.ok(!/Intent\s+next\s*=\s*new Intent\(context, RahbordReminderReceiver\.class\)/.test(receiver), 'reminder receiver must not redeclare the Calendar variable as an Intent');
assert.ok(receiver.includes('removeSavedReminder(context, id);'));
assert.ok(!/if\s*\([^)]*POST_NOTIFICATIONS[^)]*\)\s*\{[\s\S]{0,220}?removeSavedReminder/.test(receiver),
  'notification permission denial must not immediately delete saved reminder metadata');
assert.ok(prepare.includes('if [[ -e "$path" || -L "$path" ]]'));
assert.ok(!/rm\s+-rf\s+www\b/.test(prepare), 'preparation must never delete generated www');
assert.ok(prepare.indexOf('for path in www android') < prepare.indexOf('STAGE="$(mktemp -d'),
  'existing outputs must be rejected before staging or mutation');
assert.ok(gradle.includes("apply from: 'capacitor.build.gradle'"));
assert.ok(gradle.includes("apply plugin: 'com.android.application'"));
assert.ok(gradle.includes("implementation project(':capacitor-cordova-android-plugins')"));
assert.ok(gradle.includes('JavaVersion.VERSION_21'));
// Validate the Android toolchain versions at the point where the generated
// project is actually checked. Historical reference snapshots are not build
// inputs and may be absent from a branch checkout without affecting the build.
assert.ok(prepare.includes('com.android.tools.build:gradle:8.7.2'),
  'generated Android project must use Android Gradle Plugin 8.7.2');
assert.ok(prepare.includes('gradle-8.11.1-all.zip'),
  'generated Android project must use Gradle wrapper 8.11.1');
assert.ok(!gradle.includes('plugins {'), 'use the Capacitor 7.6.11 Gradle plugin application style');
assert.ok(workflow.includes('uses: android-actions/setup-android@v4'));
assert.ok(workflow.includes('uses: actions/checkout@v7'));
assert.ok(workflow.includes('uses: actions/setup-node@v7'));
assert.ok(workflow.includes('uses: actions/setup-java@v6'));
assert.ok(workflow.includes('uses: actions/upload-artifact@v6'));
assert.ok(workflow.includes('uses: gradle/actions/setup-gradle@v6'));
assert.ok(workflow.includes('packages: platform-tools'));
assert.ok(!workflow.includes('sdkmanager tools') && !workflow.includes('packages: tools'), 'deprecated Android SDK tools package must not be requested');
assert.ok(workflow.includes('apksigner" verify --verbose --print-certs'));
assert.ok(workflow.includes('a2f9a64d3e8ce22d169cfff3db3073ac24938033cadf6873813caf6e0716e43d'));
assert.ok(workflow.includes('KEYSTORE="$RUNNER_TEMP/rahbord-release.jks"'));
assert.ok(workflow.includes("trap 'rm -f -- \"$KEYSTORE\" \"$ALIGNED\"' EXIT"));
assert.ok(!workflow.includes('softprops/action-gh-release'), 'cleanroom workflow must not publish a GitHub Release');
assert.ok(pushScript.includes('git switch -c "$BRANCH" origin/main'));
assert.ok(pushScript.includes('git push -u origin "$BRANCH"'));
assert.ok(pushScript.includes('git ls-remote --heads origin'));
assert.ok(!/git push[^\n]*--force/.test(pushScript), 'branch bridge must never force-push');
assert.ok(pushScript.includes('gh run watch') && pushScript.includes('gh run download'));
assert.ok(pushScript.includes('package-lock.generated.json'));
assert.ok(updateScript.includes('git switch -c "$BRANCH" --track "origin/$BRANCH"'));
assert.ok(updateScript.includes('git push origin "$BRANCH"'));
assert.ok(updateScript.includes('git diff --cached --check'));
assert.ok(updateScript.includes("lock.packages[''].version = pkg.version"), 'existing lockfile root metadata must match the new package version without dependency re-resolution');
assert.ok(!/git push[^\n]*--force/.test(updateScript), 'update bridge must never force-push');
assert.ok(updateScript.includes('PREVIOUS_RUN_ID'));
assert.ok(updateScript.includes('package-lock.generated.json'));
assert.ok(!/^\s*npm\s+(ci|install)\b/m.test(pushScript), 'Termux bridge must not perform npm installation');
assert.ok(buildScript.includes('npm ci --no-audit --no-fund'));
assert.ok(buildScript.includes('npm install --no-audit --no-fund --package-lock=true'));
assert.ok(buildScript.includes('package-lock.json'));
assert.ok(workflow.includes('package-lock.generated.json'));
assert.ok(workflow.includes('sha256sum "daftarche-rahbord-v${APP_VERSION}.apk"'));
assert.ok(workflow.includes("versionCode='14'") && workflow.includes("versionName='${APP_VERSION}'"));
assert.ok(pushScript.includes('sha256sum -c SHA256SUMS.txt'));
assert.ok(pushScript.includes('Certificate SHA-256: $ACTUAL_CERT'));
assert.ok(pushScript.includes('a2f9a64d3e8ce22d169cfff3db3073ac24938033cadf6873813caf6e0716e43d'));
assert.ok(pushScript.includes('NOT INSTALLED'), 'bridge must download but never install the APK');

// Execute the preparation script in an isolated fixture with pre-existing
// outputs and a harmless fake Capacitor CLI; it must stop before touching them.
{
  const fixture = fs.mkdtempSync(path.join(os.tmpdir(), 'rahbord-prepare-'));
  try {
    fs.mkdirSync(path.join(fixture, 'scripts'), { recursive: true });
    fs.mkdirSync(path.join(fixture, 'web'), { recursive: true });
    fs.mkdirSync(path.join(fixture, 'node_modules/.bin'), { recursive: true });
    fs.writeFileSync(path.join(fixture, 'scripts/prepare-android.sh'), prepare);
    fs.writeFileSync(path.join(fixture, 'web/index.html'), '<html></html>');
    fs.writeFileSync(path.join(fixture, 'capacitor.config.json'), '{}');
    const fakeCap = path.join(fixture, 'node_modules/.bin/cap');
    fs.writeFileSync(fakeCap, '#!/bin/sh\nexit 99\n');
    fs.chmodSync(fakeCap, 0o755);
    for (const dir of ['www', 'android']) {
      fs.mkdirSync(path.join(fixture, dir));
      fs.writeFileSync(path.join(fixture, dir, 'sentinel.txt'), `preserve-${dir}`);
    }
    const result = cp.spawnSync('bash', ['scripts/prepare-android.sh'], {
      cwd: fixture, encoding: 'utf8'
    });
    assert.strictEqual(result.status, 20, `expected safe refusal, got ${result.status}: ${result.stderr}`);
    assert.strictEqual(fs.readFileSync(path.join(fixture, 'www/sentinel.txt'), 'utf8'), 'preserve-www');
    assert.strictEqual(fs.readFileSync(path.join(fixture, 'android/sentinel.txt'), 'utf8'), 'preserve-android');
    assert.ok(!fs.existsSync(path.join(fixture, '.rahbord-www-stage')));
  } finally {
    fs.rmSync(fixture, { recursive: true, force: true });
  }
}

// Exercise the successful copy/validation path with a fake CLI. This verifies
// script control flow only; it is deliberately not reported as an Android build.
{
  const fixture = fs.mkdtempSync(path.join(os.tmpdir(), 'rahbord-prepare-ok-'));
  try {
    fs.mkdirSync(path.join(fixture, 'scripts'), { recursive: true });
    fs.copyFileSync('scripts/prepare-android.sh', path.join(fixture, 'scripts/prepare-android.sh'));
    fs.cpSync('web', path.join(fixture, 'web'), { recursive: true });
    fs.copyFileSync('capacitor.config.json', path.join(fixture, 'capacitor.config.json'));
    fs.mkdirSync(path.join(fixture, 'android-template/app'), { recursive: true });
    fs.copyFileSync('android-template/app/build.gradle', path.join(fixture, 'android-template/app/build.gradle'));
    fs.cpSync('android-template/app/src/main', path.join(fixture, 'android-template/app/src/main'), { recursive: true });
    fs.cpSync('reference/android-res', path.join(fixture, 'reference/android-res'), { recursive: true });
    fs.mkdirSync(path.join(fixture, 'node_modules/.bin'), { recursive: true });
    const fakeCap = path.join(fixture, 'node_modules/.bin/cap');
    fs.writeFileSync(fakeCap, [
      '#!/usr/bin/env bash', 'set -e',
      'if [[ "$1" == add && "$2" == android ]]; then',
      '  mkdir -p android/app/src/main/assets/public',
      "  printf '#!/bin/sh\\n' > android/gradlew",
      "  printf \"buildscript { dependencies { classpath 'com.android.tools.build:gradle:8.7.2' } }\\n\" > android/build.gradle",
      '  mkdir -p android/gradle/wrapper',
      "  printf 'distributionUrl=https\\\\:\\\\/\\\\/services.gradle.org/distributions/gradle-8.11.1-all.zip\\n' > android/gradle/wrapper/gradle-wrapper.properties",
      "  printf '// generated\\n' > android/app/capacitor.build.gradle",
      "  printf '<html></html>\\n' > android/app/src/main/assets/public/index.html",
      'elif [[ "$1" == sync && "$2" == android ]]; then',
      '  test -d android/app/src/main/assets/public',
      'else exit 90; fi', ''
    ].join('\n'));
    fs.chmodSync(fakeCap, 0o755);
    const result = cp.spawnSync('bash', ['scripts/prepare-android.sh'], { cwd: fixture, encoding: 'utf8' });
    assert.strictEqual(result.status, 0, `expected successful preparation: ${result.stdout} ${result.stderr}`);
    assert.ok(fs.existsSync(path.join(fixture, 'www/index.html')));
    assert.ok(fs.existsSync(path.join(fixture, 'android/app/src/main/java/ir/azmoonyar/daftarchestrategy/RahbordNativePlugin.java')));
    assert.ok(fs.existsSync(path.join(fixture, 'android/app/src/main/assets/public/index.html')));
    assert.strictEqual(fs.readdirSync(fixture).some(name => name.startsWith('.rahbord-www-stage.')), false);
  } finally {
    fs.rmSync(fixture, { recursive: true, force: true });
  }
}
console.log('PASS: prepare script refuses existing outputs without deleting data');
console.log('PASS: prepare script completes clean staging flow with a fake Capacitor CLI');
console.log('PASS: reminder recovery, permission retention, safe preparation and Capacitor Gradle wiring');
