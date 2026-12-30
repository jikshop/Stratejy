# دفترچه راهبرد — Clean Room Android

این مخزن، بازسازی مستقل برنامه Android با حفظ شناسه انتشار و قرارداد داده نسخه قبلی است.

## مشخصات انتشار
- Application ID: `ir.azmoonyar.daftarchestrategy`
- Version name/code: `1.7.3` / `14`
- Android min SDK: 23
- Target/compile SDK: 35
- Web origin: `https://localhost`
- Capacitor: 7.6.11

## قابلیت‌های تکمیل‌شده در 1.5.3
- حباب شناور سراسری با کارت عنوان چرخه، مرحله و درصد پیشرفت؛ جابه‌جایی، بازکردن برنامه، جمع‌شدن به حباب و خاموش‌کردن صریح.
- نگهداری وضعیت و سبک حباب هنگام بازسازی سرویس؛ انتقال سطح پوسته، رنگ، حالت روشن/تیره و تراکم به پنجره شناور.
- تمام‌صفحه پایدار با بازاعمال پس از بازگشت فوکوس Activity.
- یادآور آزاد، چرخه یا مرحله؛ یک‌باره، روزانه یا هفتگی؛ همراه با فهرست، ویرایش، لغو و بازیابی پس از راه‌اندازی مجدد.
- پشتیبان نسخه ۲ با حفظ دامنه و الگوی تکرار یادآورها.

## نمایش واکنش‌گرای مسیر راهبرد

مراحل مسیر راهبرد در صفحه‌های عریض و باریک به‌صورت شبکه‌ای واکنش‌گرا نمایش داده می‌شوند؛ هرگاه عرض کافی نباشد، مراحل به ردیف بعد منتقل می‌شوند. عنوان هر مرحله در محدوده خانه خودش می‌شکند و مسیر باعث پیمایش افقی اجباری نمی‌شود. ترتیب مراحل و شماره‌گذاری آن‌ها حفظ شده است.

## اصول حفاظت از داده

1. کلیدهای `strategy_notebook_v1`, `rahbord_theme_v1` و `rahbord_overlay_enabled` تغییر نمی‌کنند.
2. مهاجرت واژگان در زمان شروع برنامه غیرفعال است؛ متن‌ها و نام‌های تاریخی کاربر تغییر داده نمی‌شوند.
3. اگر JSON اصلی خراب یا ساختار ریشه نامعتبر باشد، برنامه آن را خالی‌سازی یا بازنویسی نمی‌کند و ذخیره‌سازی داده‌های راهبرد را متوقف می‌کند.
4. `migration/audit.js` فقط‌خواندنی است و با `npm test` آزموده می‌شود.
5. نسخه قبلی و فایل‌های امضای خصوصی نباید حذف یا جایگزین شوند.
6. پشتیبان نسخه ۲ شامل دفترچه، پوسته، وضعیت پنجره شناور و یادآورهای Android است؛ فایل با SHA-256 کنترل می‌شود و واردسازی پشتیبان‌های قدیمی نیز حفظ شده است.

## پشتیبان‌گیری و بازیابی

خروجی نسخه ۲ یک فایل JSON نسخه‌دار با اثرانگشت SHA-256 است. پیش از بازیابی، ساختار تمام راهبردها و اجراها، تنظیمات پوسته و یادآورها اعتبارسنجی می‌شوند؛ نسخه محلی از کلیدهای فعلی و فراداده یادآورها قبل از تغییر ذخیره و بازخوانی می‌شود. در شکست ذخیره‌سازی، بازگردانی وب و یادآورهای بومی تلاش و نتیجه گزارش می‌شود. فایل‌های تخت قدیمی شامل `strategies` و `runs` همچنان قابل واردسازی‌اند؛ در واردسازی قدیمی تنظیمات و یادآورهای فعلی دست‌نخورده می‌مانند.

## ساخت پروژه Android
پیش‌نیاز: Node.js 22، npm، JDK 21 و Android SDK 35.

```bash
npm install --no-audit --no-fund
npm test
bash scripts/check-project.sh
npm run prepare:android
cd android
./gradlew --no-daemon assembleDebug
```

اسکریپت آماده‌سازی فقط در محیط پاک اجرا می‌شود و اگر `www/` یا `android/` از قبل وجود داشته باشد، بدون حذف یا بازنویسی متوقف می‌شود. سپس پروژه Capacitor را ایجاد و منابع بومی کنترل‌شده را همگام می‌سازد. قالب Gradle نیز فایل تولیدشده `capacitor.build.gradle` را اعمال می‌کند.

## ساخت Release امضاشده
Workflow در `.github/workflows/android-signed-release.yml` فقط با `workflow_dispatch` یا push به شاخه `cleanroom-release` اجرا می‌شود. چهار GitHub Secret زیر لازم‌اند:
- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

پس از امضا، Workflow اثرانگشت SHA-256 گواهی را با گواهی انتشار قبلی (۱.۵.۱) مقایسه می‌کند. در صورت اختلاف، انتشار artifact متوقف می‌شود. Workflow به‌صورت خودکار GitHub Release منتشر نمی‌کند.

برای ارسال امن سورس، ایجاد شاخه مستقل، اجرای دو مرحله‌ای CI (ساخت lockfile واقعی و سپس بیلد با `npm ci`) و دانلود APK نهایی، اسکریپت `scripts/push-cleanroom-branch.sh` در Termux اجرا می‌شود. این اسکریپت اگر شاخه از قبل وجود داشته باشد متوقف می‌شود؛ `main` را تغییر نمی‌دهد، Force Push نمی‌کند، GitHub Release نمی‌سازد و APK را نصب نمی‌کند.

Fingerprint مورد انتظار:
`a2f9a64d3e8ce22d169cfff3db3073ac24938033cadf6873813caf6e0716e43d`

## نکته مهم درباره مجوز پنجره شناور
سرویس از foreground service نوع `specialUse` استفاده می‌کند. این تنظیم فنی به‌تنهایی به معنی تأیید سیاست‌های Google Play نیست؛ توزیع از Play Store نیازمند بررسی سیاست روز و توجیه کاربرد است.

## محدودیت ساخت در محیط فعلی
این محیط، دسترسی مستقیم به GitHub Secrets، حساب کاربر یا Android SDK قابل اتکای انتشار ندارد. بنابراین سورس و CI را آماده می‌کند، اما APK امضاشده فقط پس از اجرای موفق Workflow در مخزن GitHub قابل تأیید است.


**قفل وابستگی‌ها در اولین اجرا:** چون محیط آماده‌سازی آفلاین به npm registry دسترسی نداشت، lockfile ساختگی در سورس قرار نگرفته است. اسکریپت Termux پس از بیلد bootstrap، `package-lock.json` واقعی تولیدشده در CI را به شاخه مستقل commit می‌کند و یک بیلد دوم با `npm ci` اجرا می‌کند. فقط APK بیلد دوم به‌عنوان خروجی نهایی دانلود می‌شود.

## Backup export in 1.5.4

Android backup export uses the system document picker and verifies the saved file by reading it back and checking SHA-256. This device behavior must be confirmed after installation.

## Save action accessibility in 1.5.5

The strategy editor now exposes a persistent save action in its sticky header as well as the existing bottom action, so users can save without scrolling through every field. Both actions use the same validated save routine.


## Kanban workspace in 1.6.1

The Kanban workspace supports multiple boards, editable columns, WIP warnings, cards with priority/due date/labels/checklists/notes, links to existing strategies, drag-and-drop on desktop, touch-friendly move controls, search/filter, and a compact status report. Kanban data is stored inside the existing `strategy_notebook_v1` notebook record, so the current verified persistence gateway and v2 backup integrity envelope cover it without introducing a new storage key. See `docs/KANBAN_FEATURES.md` for implemented scope and limitations.


## Dashboard and Android home-screen widgets in 1.6.1

The in-app dashboard has four configurable widget types: Kanban summary, due/overdue tasks, high-priority tasks, and column distribution. Widgets can be added, removed, reordered, and assigned to a board; their configuration is stored in the existing notebook record and included in backup/restore. The native Android home-screen widget shows the active board's last synchronized counts and up to three important tasks, opens the app when tapped, and refreshes after notebook commits and device/package restart. It uses a durable local snapshot and does not poll in the background.


## Project workspaces in 1.7.0

The independent Project Center provides offline, local workspaces using Trello-inspired boards and cards, Jira-inspired issues (Epic/Story/Task/Bug, story points, sprint and component), Scrum backlog/sprint workflow, and a classic staged-project template. These are local templates and do not connect to Trello Cloud or Jira Cloud. Project spaces and items are stored in the main notebook record and therefore travel with the existing backup/restore format.


## Backup restore fix in 1.7.1

- Restore no longer depends on a volatile same-session backup-export flag. A verified local pre-import snapshot is created before applying a backup.
- Backup files are read with a File API fallback for Android WebView environments.
- Notebook, project workspace, Kanban, theme, native overlay and widget views are refreshed after a successful restore.


## Android restore picker fix in 1.7.3

- The restore control now uses a visible HTML label associated with a native file input.
- The input remains in the accessibility tree and is not `display:none`, avoiding synthetic `input.click()` activation in Android WebView.
- Backup validation, SHA-256 checks, pre-import snapshot and rollback behavior remain in place.
- Version name/code: `1.7.3` / `14`.
- This source change still requires a successful signed CI build and on-device verification.


### Android restore picker hardening in 1.7.3

- The native file input is nested inside and physically overlays the visible restore control; the tap is delivered directly to the input rather than forwarded through a separate label or synthetic click.
- JSON file selection advertises both the JSON MIME type and `.json` extension.
- File content is read through `FileReader` first for Android WebView compatibility, with `Blob.text()` as a fallback.
- Capacitor 7.6.11's built-in `BridgeWebChromeClient` remains responsible for launching the Android document picker and returning the selected content URI; no replacement WebChromeClient is installed.
- Version name/code: `1.7.3` / `14`.
- Source-level tests cannot prove device behavior; a signed build and real-device restore test are still required.
