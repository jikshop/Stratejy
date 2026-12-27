# برنامه آزمون

## خودکار در مخزن

- بررسی SHA-256 تمام فایل‌های Snapshot
- آزمون ممیزی read-only با داده معتبر، JSON خراب، schema خراب، nested records، کلیدهای غایب و flag نامعتبر
- بررسی عدم وجود عملیات نوشتن/حذف در audit
- آزمون کامل بلوک پوسته، یکتایی resetTheme و عدم حذف داده خراب
- آزمون ایستای بازیابی یادآوری پس از reboot/update و اعطای مجوز اعلان
- آزمون یادآور یک‌باره، روزانه و هفتگی؛ فهرست، ویرایش و لغو با حفظ شناسه
- آزمون نگهداری دامنه یادآوری (چرخه/مرحله) در خروجی، بازیابی و تکرار بعدی
- آزمون توقف صریح سرویس شناور و جلوگیری از راه‌اندازی مجدد ناخواسته
- آزمون انتقال پوسته انتخاب‌شده به حباب/کارت شناور
- آزمون بازاعمال تمام‌صفحه پس از بازگشت فوکوس Activity
- آزمون ایستای توقف ساخت در صورت وجود www یا android و عدم حذف خروجی
- آزمون درگاه مرکزی ذخیره‌سازی، read-back، شکست quota و بازگشت به آخرین snapshot معتبر
- آزمون بازیابی اجرای فعال پس از cold start، resume با Start و ایجاد اجرای تازه فقط با Restart صریح
- آزمون نحوی JavaScriptهای inline رابط
- parse تمام XMLهای Manifest و resources
- بررسی شناسه برنامه، نسخه و کلیدهای legacy در فایل‌های ساخت

## آزمون‌های لازم در GitHub Actions

- بیلد bootstrap برای تولید lockfile واقعی در CI، ثبت lockfile در شاخه مستقل، سپس بیلد دوم با `npm ci`
- اجرای Gradle Release
- امضای APK با keystore انتشار قبلی
- اعتبارسنجی apksigner و SHA-256 گواهی
- اعتبارسنجی package name، versionCode و versionName

## آزمون دستی اجباری پیش از توزیع

1. نصب نسخه 1.5.1 امضاشده و ایجاد راهبرد، اجرای فعال، اجرای تکمیل‌شده و یادداشت‌ها.
2. در یک اجرای فعال، برای چند مرحله یادداشت/شواهد و وضعیت ثبت کنید؛ برنامه را کامل ببندید و دوباره باز کنید؛ از کارت همان راهبرد «شروع اجرا» را بزنید و بررسی کنید همان اجرای قبلی، مرحله جاری، وضعیت‌ها و متن‌ها بازگردند.
3. «شروع اجرا» را چند بار برای همان راهبرد بزنید و اطمینان حاصل کنید اجرای تکراری ساخته نمی‌شود؛ فقط «شروع مجدد» با تأیید کاربر اجرای تازه ایجاد کند.
4. با شبیه‌سازی شکست ذخیره‌سازی/فضای ناکافی، بررسی کنید پیام موفقیت کاذب نمایش داده نشود و آخرین داده تأییدشده حفظ شود.
5. خروجی JSON از نسخه قبلی و ثبت تعداد راهبردها/اجراها و چند مقدار نمونه.
6. نصب APK جدید روی همان برنامه، بدون uninstall و بدون پاک‌کردن داده.
7. مقایسه کلیدها، تعداد رکوردها، یادداشت‌ها، تاریخچه، snapshot و پوسته.
8. آزمون import/export و بازیابی پس از خروجی خام.
9. آزمون یادآور، reboot، عدم مجوز اعلان، و سیاست حذف یادآور منقضی.
10. آزمون پنجره شناور، drag در مرز صفحه، update در شروع تازه، collapse به حباب، خاموش‌کردن و عدم شروع مجدد ناخواسته.
11. آزمون یادآورهای یک‌باره/روزانه/هفتگی، فهرست، ویرایش، لغو، دامنه چرخه/مرحله و بازیابی تکرار پس از reboot.
12. آزمون تغییر پوسته در برنامه و شناور و بازگشت تمام‌صفحه پس از جابه‌جایی بین برنامه‌ها.
13. آزمون Android 13+ مجوز اعلان و Android 14+ foreground special-use.

هیچ انتشار عمومی قبل از موفقیت آزمون‌های دستی بالا تأیید نمی‌شود.


## Backup v2 regression tests

- Verify canonical SHA-256 generation is stable regardless of object key insertion order.
- Validate notebook root and nested strategy/run relationships, unique IDs, step states, note indices, and active-run pointer.
- Normalize optional fields in legacy backups without discarding unknown fields.
- Validate theme values, reminder IDs/timestamps, recurrence and scope before mutation.
- Verify that import creates and read-back verifies a pre-restore snapshot before changing any web storage key.
- Verify Android reminder export/import through the native plugin, including rollback of previous reminder metadata and alarms on scheduling failure.
- Manual device testing remains required for Android alarm delivery, external file handling, low-storage conditions, and restore after process death.
