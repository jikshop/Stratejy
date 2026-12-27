# دفترچه راهبرد — ساخت APK امضاشده با Termux و GitHub Actions

نسخه پایه برنامه: **1.4.0**  
شناسه ثابت اندروید: `ir.azmoonyar.daftarchestrategy`  
نام برنامه: `دفترچه راهبرد`

این مخزن سورس برنامه و فایل‌های لازم برای ساخت APK را نگه می‌دارد. ساخت Release روی GitHub Actions انجام می‌شود؛ Termux برای استخراج، Git، ساخت کلید امضا و push استفاده می‌شود. نصب Android SDK روی گوشی لازم نیست.

## مرحله صفر — موارد مهم پیش از شروع

- یک حساب GitHub لازم است.
- این راهنما فرض می‌کند فایل ZIP را در پوشه Download گوشی ذخیره کرده‌اید.
- کلید امضای برنامه (keystore) بسیار مهم است. آن را در مخزن Git، فایل ZIP عمومی یا چت ارسال نکنید.
- از فایل `daftarche-release.jks` دو نسخه پشتیبان رمزگذاری‌شده و امن تهیه کنید. از دست رفتن کلید می‌تواند امکان به‌روزرسانی نصب فعلی را از بین ببرد.
- هر نسخه بعدی باید همان `appId` و همان keystore را حفظ کند. `versionCode` در هر اجرای GitHub Actions افزایش می‌یابد.

## مرحله ۱ — آماده‌سازی Termux

Termux را از منبع معتبر آن نصب و باز کنید. سپس اجرا کنید:

```bash
termux-setup-storage
pkg update -y && pkg upgrade -y
pkg install git gh unzip openjdk-21 -y
```

اگر نصب `openjdk-21` در مخزن شما در دسترس نبود، فهرست بسته‌های Java را با `pkg search openjdk` بررسی کنید و نسخه موجود را نصب کنید.

بررسی ابزارها:

```bash
git --version
gh --version
unzip -v | head -n 2
keytool -help | head -n 2
```

## مرحله ۲ — استخراج بسته

نام فایل ZIP را مطابق نام واقعی دانلودشده تنظیم کنید:

```bash
mkdir -p ~/projects
cd ~/projects
unzip ~/storage/downloads/daftarche_strategy_android_termux_release_v1_3_0.zip
cd daftarche_strategy_android
```

بررسی ساختار و فایل‌های مهم:

```bash
ls -la
ls -la www
cat capacitor.config.json
cat package.json
```

مقادیر مورد انتظار:

- `appId`: `ir.azmoonyar.daftarchestrategy`
- `webDir`: `www`
- فایل اصلی: `www/index.html`
- Workflow: `.github/workflows/android-release.yml`

## مرحله ۳ — ورود امن به GitHub

```bash
gh auth login
```

گزینه‌های پیشنهادی: `GitHub.com`، سپس `HTTPS` و ورود از طریق مرورگر. رمز عبور یا توکن را در گفتگو ارسال نکنید.

پس از ورود:

```bash
gh auth status
```

## مرحله ۴ — ساخت مخزن و push اولیه

اگر هنوز مخزن را نساخته‌اید، این دستورات را از پوشه اصلی پروژه اجرا کنید:

```bash
git init
git branch -M main
git add .
git status
git commit -m "Prepare Android APK release v1.4.0"
gh repo create daftarche-strategy --public --source=. --remote=origin --push
```

اگر مخزن از قبل وجود دارد، به‌جای دستور `gh repo create` آدرس همان مخزن را با `git remote add origin https://github.com/USERNAME/daftarche-strategy.git` ثبت کنید و سپس `git push -u origin main` بزنید. اگر `origin` از قبل وجود دارد، آن را دوباره اضافه نکنید.

**توجه حریم خصوصی:** مخزن Public یعنی سورس برنامه برای عموم قابل مشاهده است. هیچ keystore یا رمز امضایی نباید داخل آن باشد. فایل‌های `*.jks` و `*.keystore` در `.gitignore` قرار دارند، اما قبل از push همچنان خروجی `git status` را بررسی کنید.

## مرحله ۵ — ساخت کلید اختصاصی امضای APK در Termux

این کار را فقط یک بار انجام دهید. از پوشه‌ای خارج از پروژه استفاده کنید:

```bash
mkdir -p ~/private-signing
chmod 700 ~/private-signing
cd ~/private-signing
keytool -genkeypair -v -keystore daftarche-release.jks -storetype JKS -alias daftarche -keyalg RSA -keysize 2048 -validity 10000
```

برای رمزها، مقادیر قوی و یکتا انتخاب کنید. رمزها را در فایل متنی، مخزن یا چت قرار ندهید. اگر keytool پرسید رمز کلید با رمز keystore یکسان باشد، می‌توانید همان رمز را انتخاب کنید تا در تنظیمات GitHub ساده‌تر شود.

مشخصات گواهی را بررسی کنید:

```bash
keytool -list -v -keystore daftarche-release.jks -alias daftarche
```

پشتیبان امن تهیه کنید. فایل keystore را در پوشه پروژه کپی نکنید.

## مرحله ۶ — ثبت چهار GitHub Secret

در صفحه مخزن به مسیر زیر بروید:

`Settings → Secrets and variables → Actions → New repository secret`

این چهار Secret را دقیقاً با همین نام بسازید:

| نام Secret | مقدار |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | محتوای Base64 فایل keystore |
| `ANDROID_KEY_ALIAS` | `daftarche` |
| `ANDROID_KEYSTORE_PASSWORD` | رمز keystore |
| `ANDROID_KEY_PASSWORD` | رمز کلید خصوصی |

برای تولید مقدار Base64 در Termux:

```bash
base64 ~/private-signing/daftarche-release.jks | tr -d '\n'
```

خروجی طولانی را فقط در فیلد Secret اول GitHub وارد کنید. این مقدار را در مخزن یا چت منتشر نکنید. مقادیر سه Secret دیگر را نیز مستقیماً در GitHub ثبت کنید.

## مرحله ۷ — ساخت Release امضاشده

پس از ثبت هر چهار Secret، در Termux:

```bash
cd ~/projects/daftarche_strategy_android
git tag v1.4.0
git push origin v1.4.0
```

این push، workflow را اجرا می‌کند. در GitHub به تب `Actions` بروید و اجرای `Android Signed Release APK` را باز کنید.

Workflow این کارها را انجام می‌دهد:

1. نصب Node.js و Java در runner ابری GitHub.
2. نصب وابستگی‌های Capacitor و ساخت پروژه Android.
3. تنظیم `versionCode` یکتا و `versionName` مطابق tag.
4. همگام‌سازی فایل‌های برنامه و ساخت APK نوع Release.
5. امضای APK با keystore خصوصی شما.
6. بررسی امضای APK با `apksigner`.
7. بارگذاری APK در GitHub Actions و پیوست آن به Release.

پس از موفقیت، به `Releases` بروید و فایل `daftarche-strategy-v1.4.0.apk` را دریافت کنید.

## مرحله ۸ — نصب و آزمون روی گوشی

1. APK را از Release دریافت کنید.
2. اجازه نصب برنامه از منبعی که فایل را دریافت کرده‌اید فعال کنید.
3. APK را نصب و برنامه را اجرا کنید.
4. یک استراتژی آزمایشی بسازید، برنامه را ببندید و دوباره باز کنید؛ ماندگاری داده را بررسی کنید.
5. حالت پرواز را فعال کنید و امکانات اصلی را آزمایش کنید.
6. از داده‌های آزمایشی خروجی JSON بگیرید و بازیابی آن را نیز امتحان کنید.

ذخیره‌سازی این نسخه محلی است. حذف برنامه یا پاک‌کردن داده‌های آن ممکن است اطلاعات را حذف کند؛ پشتیبان JSON بگیرید.

## انتشار نسخه بعدی

پس از اعمال تغییرات و push کد به `main`، شماره نسخه را افزایش دهید؛ سپس tag جدید بسازید. نمونه: `v1.3.1`. از همان چهار Secret و همان keystore استفاده کنید. workflow، `versionCode` جدید را از شماره اجرای GitHub تعیین می‌کند.

## عیب‌یابی کوتاه

- **workflow اجرا نشد:** بررسی کنید tag با `v` شروع شود و push کامل شده باشد.
- **خطای Missing secret:** هر چهار نام Secret را با حروف دقیق بررسی کنید.
- **خطای keystore/password:** alias و رمزها را با `keytool -list -v` بررسی کنید.
- **نصب نسخه جدید روی قدیمی ناموفق است:** شناسه برنامه و کلید امضا باید ثابت بمانند؛ `versionCode` نسخه جدید باید بزرگ‌تر باشد.
- **APK نصب نمی‌شود:** مطمئن شوید فایل از مرحله Release و نه artifact نامعتبر یا APK unsigned دریافت شده باشد.

## منابع رسمی

- Capacitor Android: https://capacitorjs.com/docs/android
- Capacitor workflow: https://capacitorjs.com/docs/basics/workflow
- GitHub Actions secrets: https://docs.github.com/en/actions/how-tos/write-workflows/choose-what-workflows-do/use-secrets
- امضای APK: https://github.com/r0adkll/sign-android-release
- Termux: https://termux.dev/


## نسخه 1.4.0 – به‌روزرسانی از Termux

این نسخه نام نمایشی برنامه را به «دفترچه راهبرد» تغییر می‌دهد و قابلیت همراه شناور داخل برنامه، حالت تمام‌صفحه، سه سطح پوسته و زمان‌بندی یادآوری را اضافه می‌کند. برای ساخت نسخه جدید، فایل‌های این بسته را روی پروژه قبلی استخراج کنید، تغییرات را commit و push کنید و تگ `v1.4.0` را منتشر کنید. کلید امضای قبلی و چهار GitHub Secret را حفظ کنید.

**توجه:** شناور این نسخه داخل خود برنامه است و روی سایر برنامه‌های اندروید نمایش داده نمی‌شود. اعلان زمان‌بندی‌شده در APK با افزونه Local Notifications اجرا می‌شود؛ دریافت اعلان به مجوز اعلان سیستم و تنظیمات باتری دستگاه وابسته است.
