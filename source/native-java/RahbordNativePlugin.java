package ir.azmoonyar.daftarchestrategy;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.activity.result.ActivityResult;

import com.getcapacitor.JSObject;
import com.getcapacitor.JSArray;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

@CapacitorPlugin(
    name = "RahbordNative",
    permissions = {
        @Permission(
            alias = "notifications",
            strings = { Manifest.permission.POST_NOTIFICATIONS }
        )
    }
)
public class RahbordNativePlugin extends Plugin {
    private static final java.util.concurrent.ExecutorService BACKUP_IO =
            java.util.concurrent.Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "rahbord-backup-io");
                thread.setDaemon(true);
                return thread;
            });


    // ---------- Import the exact JSON backup through Android Storage Access Framework ----------

    @PluginMethod
    public void openBackup(PluginCall call) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[] {
                "application/json", "text/json", "text/plain"
        });
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(call, intent, "backupOpenDocumentResult");
        } catch (Exception error) {
            call.reject("باز کردن انتخاب‌گر فایل پشتیبان ناموفق بود.", error);
        }
    }

    @ActivityCallback
    private void backupOpenDocumentResult(PluginCall call, ActivityResult result) {
        if (call == null) return;
        if (result == null || result.getResultCode() != android.app.Activity.RESULT_OK
                || result.getData() == null || result.getData().getData() == null) {
            JSObject cancelled = new JSObject();
            cancelled.put("selected", false);
            call.resolve(cancelled);
            return;
        }

        Uri source = result.getData().getData();
        Context appContext = getContext().getApplicationContext();
        try {
            BACKUP_IO.execute(() -> readBackupDocument(call, appContext, source));
        } catch (RuntimeException rejected) {
            call.reject("صف خواندن فایل پشتیبان در دسترس نیست.", rejected);
        }
    }

    private void readBackupDocument(PluginCall call, Context context, Uri source) {
        try (java.io.InputStream input = context.getContentResolver().openInputStream(source);
             java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream()) {
            if (input == null) throw new java.io.IOException("فایل انتخاب‌شده قابل خواندن نیست.");
            byte[] chunk = new byte[8192];
            int count;
            while ((count = input.read(chunk)) != -1) {
                buffer.write(chunk, 0, count);
                if (buffer.size() > 25 * 1024 * 1024) {
                    throw new java.io.IOException("حجم فایل پشتیبان از حد مجاز ۲۵ مگابایت بیشتر است.");
                }
            }
            byte[] bytes = buffer.toByteArray();
            if (bytes.length == 0) throw new java.io.IOException("فایل پشتیبان خالی است.");
            String content = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
            JSObject response = new JSObject();
            response.put("selected", true);
            response.put("content", content);
            response.put("bytes", bytes.length);
            response.put("sha256", backupSha256(bytes));
            call.resolve(response);
        } catch (Exception error) {
            call.reject("خواندن فایل پشتیبان از حافظه اندروید ناموفق بود.", error);
        }
    }

    // ---------- Verified backup export through Android Storage Access Framework ----------

    @PluginMethod
    public void saveBackup(PluginCall call) {
        String content = call.getString("content");
        String requestedName = call.getString("filename", "rahbord-notebook-backup.json");
        if (content == null || content.isEmpty()) {
            call.reject("محتوای فایل پشتیبان خالی است؛ فایلی ذخیره نشد.");
            return;
        }
        if (content.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 25 * 1024 * 1024) {
            call.reject("حجم فایل پشتیبان از حد مجاز ۲۵ مگابایت بیشتر است.");
            return;
        }
        String safeName = requestedName == null ? "rahbord-notebook-backup.json"
                : requestedName.replaceAll("[\\\\/:*?\"<>|]", "_");
        if (!safeName.toLowerCase(java.util.Locale.ROOT).endsWith(".json")) {
            safeName += ".json";
        }
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, safeName);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        try {
            startActivityForResult(call, intent, "backupDocumentResult");
        } catch (Exception error) {
            call.reject("باز کردن پنجره انتخاب محل ذخیره پشتیبان ناموفق بود.", error);
        }
    }

    @ActivityCallback
    private void backupDocumentResult(PluginCall call, ActivityResult result) {
        if (call == null) return;
        if (result == null || result.getResultCode() != android.app.Activity.RESULT_OK
                || result.getData() == null || result.getData().getData() == null) {
            call.reject("ذخیره فایل پشتیبان لغو شد؛ هیچ موفقیتی ثبت نشد.");
            return;
        }
        Uri destination = result.getData().getData();
        String content = call.getString("content");
        if (content == null || content.isEmpty()) {
            call.reject("محتوای پشتیبان پس از انتخاب مقصد در دسترس نیست.");
            return;
        }
        Context appContext = getContext().getApplicationContext();
        try {
            BACKUP_IO.execute(() -> writeAndVerifyBackup(call, appContext, destination, content));
        } catch (RuntimeException rejected) {
            call.reject("صف ذخیره‌سازی پشتیبان در دسترس نیست؛ فایل ذخیره نشد.", rejected);
        }
    }

    private void writeAndVerifyBackup(
            PluginCall call, Context context, Uri destination, String content) {
        byte[] expected = content.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        try {
            java.io.OutputStream output = context.getContentResolver()
                    .openOutputStream(destination, "w");
            if (output == null) throw new java.io.IOException("مقصد نوشتن را نپذیرفت.");
            try (java.io.OutputStream stream = output) {
                stream.write(expected);
                stream.flush();
            }

            byte[] actual;
            try (java.io.InputStream input = context.getContentResolver()
                    .openInputStream(destination);
                 java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream()) {
                if (input == null) throw new java.io.IOException("خواندن مجدد فایل ذخیره‌شده ممکن نیست.");
                byte[] chunk = new byte[8192];
                int count;
                while ((count = input.read(chunk)) != -1) {
                    buffer.write(chunk, 0, count);
                    if (buffer.size() > 25 * 1024 * 1024) {
                        throw new java.io.IOException("فایل ذخیره‌شده از حد مجاز بیشتر است.");
                    }
                }
                actual = buffer.toByteArray();
            }
            String expectedHash = backupSha256(expected);
            String actualHash = backupSha256(actual);
            if (actual.length != expected.length || !expectedHash.equals(actualHash)) {
                throw new java.io.IOException("محتوای فایل پس از ذخیره با داده اصلی یکسان نیست.");
            }
            JSObject response = new JSObject();
            response.put("saved", true);
            response.put("verified", true);
            response.put("bytes", actual.length);
            response.put("sha256", actualHash);
            call.resolve(response);
        } catch (Exception error) {
            try {
                android.provider.DocumentsContract.deleteDocument(
                        context.getContentResolver(), destination);
            } catch (Exception cleanupError) {
                error.addSuppressed(cleanupError);
            }
            call.reject("ذخیره یا راستی‌آزمایی فایل پشتیبان ناموفق بود؛ موفقیت ثبت نشد.", error);
        }
    }

    private String backupSha256(byte[] bytes) throws java.security.NoSuchAlgorithmException {
        byte[] digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte value : digest) hex.append(String.format(java.util.Locale.ROOT, "%02x", value & 0xff));
        return hex.toString();
    }


    // ---------- Overlay permission ----------

    @PluginMethod
    public void requestOverlayPermission(PluginCall call) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M
                || Settings.canDrawOverlays(getContext())) {
            resolveOverlay(call, true);
            return;
        }

        try {
            Intent intent = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getContext().getPackageName())
            );

            startActivityForResult(
                call,
                intent,
                "overlayPermissionResult"
            );
        } catch (Exception e) {
            call.reject("باز کردن تنظیمات مجوز پنجره شناور ناموفق بود.", e);
        }
    }

    @ActivityCallback
    private void overlayPermissionResult(
            PluginCall call,
            ActivityResult result
    ) {
        if (call == null) return;

        boolean granted =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.M
            || Settings.canDrawOverlays(getContext());

        resolveOverlay(call, granted);
    }

    private void resolveOverlay(PluginCall call, boolean granted) {
        JSObject result = new JSObject();
        result.put("granted", granted);
        call.resolve(result);
    }

    // ---------- Overlay service ----------

    @PluginMethod
    public void startOverlay(PluginCall call) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && !Settings.canDrawOverlays(getContext())) {
            call.reject("اجازه نمایش روی برنامه‌های دیگر فعال نیست.");
            return;
        }
        getContext().getSharedPreferences("rahbord_overlay", Context.MODE_PRIVATE)
                .edit().putBoolean("enabled", true).apply();

        Intent intent = createOverlayIntent(call, RahbordOverlayService.ACTION_SHOW);
        try {
            startOverlayService(intent);
            call.resolve();
        } catch (RuntimeException error) {
            getContext().getSharedPreferences("rahbord_overlay", Context.MODE_PRIVATE)
                    .edit().putBoolean("enabled", false).apply();
            call.reject("راه‌اندازی سرویس پنجره شناور توسط Android رد شد.", error);
        }
    }

    @PluginMethod
    public void updateOverlay(PluginCall call) {
        if (!getContext().getSharedPreferences("rahbord_overlay", Context.MODE_PRIVATE)
                .getBoolean("enabled", false)) {
            call.resolve();
            return;
        }
        Intent intent = createOverlayIntent(call, RahbordOverlayService.ACTION_UPDATE);
        try {
            startOverlayService(intent);
            call.resolve();
        } catch (RuntimeException error) {
            call.reject("به‌روزرسانی پنجره شناور ناموفق بود.", error);
        }
    }

    private Intent createOverlayIntent(PluginCall call, String action) {
        Intent intent = new Intent(getContext(), RahbordOverlayService.class);
        intent.setAction(action);
        intent.putExtra("title", call.getData().optString("title", "چرخه فعال"));
        intent.putExtra("step", call.getData().optString("step", "مرحله جاری"));
        intent.putExtra("progress", call.getData().optInt("progress", 0));
        intent.putExtra("accent", call.getData().optString("accent", "teal"));
        intent.putExtra("themeLevel", call.getData().optString("level", "balanced"));
        intent.putExtra("themeMode", call.getData().optString("mode", "system"));
        intent.putExtra("themeDensity", call.getData().optString("density", "comfortable"));
        return intent;
    }

    private void startOverlayService(Intent intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getContext().startForegroundService(intent);
        } else {
            getContext().startService(intent);
        }
    }

    @PluginMethod
    public void stopOverlay(PluginCall call) {
        getContext().getSharedPreferences("rahbord_overlay", Context.MODE_PRIVATE)
                .edit().putBoolean("enabled", false).apply();
        getContext().stopService(
            new Intent(getContext(), RahbordOverlayService.class)
        );
        call.resolve();
    }

    // ---------- Android home-screen Kanban widget ----------

    @PluginMethod
    public void updateKanbanWidget(PluginCall call) {
        String snapshot = call.getString("snapshot");
        if (snapshot == null || snapshot.length() > 12000) {
            call.reject("خلاصه ویجت کانبان معتبر نیست.");
            return;
        }
        try {
            org.json.JSONObject parsed = new org.json.JSONObject(snapshot);
            if (!parsed.has("board") || !parsed.has("total") || !parsed.has("tasks")) {
                call.reject("ساختار خلاصه ویجت کامل نیست.");
                return;
            }
            boolean saved = getContext().getSharedPreferences("rahbord_kanban_widget", Context.MODE_PRIVATE)
                    .edit().putString("snapshot", snapshot).commit();
            if (!saved) {
                call.reject("ذخیره خلاصه ویجت در حافظه اندروید ناموفق بود.");
                return;
            }
            android.appwidget.AppWidgetManager manager =
                    android.appwidget.AppWidgetManager.getInstance(getContext());
            android.content.ComponentName provider = new android.content.ComponentName(
                    getContext(), RahbordKanbanWidgetProvider.class);
            int[] ids = manager.getAppWidgetIds(provider);
            RahbordKanbanWidgetProvider.updateAll(getContext());
            JSObject result = new JSObject();
            result.put("updated", true);
            result.put("widgets", ids == null ? 0 : ids.length);
            call.resolve(result);
        } catch (org.json.JSONException error) {
            call.reject("خلاصه ویجت قابل‌خواندن نیست.", error);
        }
    }

    // ---------- Fullscreen ----------

    @PluginMethod
    public void setFullscreen(PluginCall call) {
        boolean enabled = call.getData().optBoolean("enabled", false);
        android.app.Activity activity = getActivity();
        if (activity == null) {
            call.reject("صفحه برنامه در دسترس نیست.");
            return;
        }
        activity.runOnUiThread(() -> {
            if (activity instanceof MainActivity) {
                ((MainActivity) activity).setImmersiveMode(enabled);
                return;
            }
            android.view.Window window = activity.getWindow();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.view.WindowInsetsController controller = window.getInsetsController();
                if (controller == null) return;
                int bars = android.view.WindowInsets.Type.statusBars()
                        | android.view.WindowInsets.Type.navigationBars();
                if (enabled) {
                    controller.setSystemBarsBehavior(
                            android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    controller.hide(bars);
                } else {
                    controller.show(bars);
                }
            } else {
                android.view.View decor = window.getDecorView();
                if (enabled) {
                    decor.setSystemUiVisibility(
                            android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                            | android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
                } else {
                    decor.setSystemUiVisibility(android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
                }
            }
        });
        call.resolve();
    }

    // ---------- Reminder ----------

    @PluginMethod
    public void scheduleReminder(PluginCall call) {
        long at = call.getData().optLong("at", 0L);
        if (at <= System.currentTimeMillis()) {
            call.reject("زمان یادآوری باید در آینده باشد.");
            return;
        }

        int id = call.getData().optInt("id", (int) (at / 1000));
        if (id < 0) id = id & 0x7fffffff;

        Context context = getContext();
        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            call.reject("سرویس زمان‌بندی یادآوری در دسترس نیست.");
            return;
        }

        String title = call.getData().optString(
                "title", "یادآوری دفترچه راهبرد");
        String body = call.getData().optString(
                "body", "زمان پیگیری چرخه فرا رسیده است.");
        String repeat = call.getData().optString("repeat", "none");
        String scope = call.getData().optString("scope", "custom");
        if (!"custom".equals(scope) && !"cycle".equals(scope) && !"step".equals(scope)) { call.reject("دامنه یادآوری معتبر نیست."); return; }
        if (!"none".equals(repeat) && !"daily".equals(repeat) && !"weekly".equals(repeat)) {
            call.reject("الگوی تکرار یادآوری معتبر نیست.");
            return;
        }

        Intent intent = new Intent(context, RahbordReminderReceiver.class);
        intent.putExtra("title", title);
        intent.putExtra("body", body);
        intent.putExtra("id", id);
        intent.putExtra("repeat", repeat);
        intent.putExtra("scope", scope);
        intent.putExtra("at", at);

        String key = "r_" + id;
        android.content.SharedPreferences preferences = context.getSharedPreferences(
                "rahbord_reminders", Context.MODE_PRIVATE);
        Object previousValue = preferences.getAll().get(key);
        if (previousValue != null && !(previousValue instanceof String)) {
            call.reject("ساختار یادآوری قبلی ناشناخته است؛ برای جلوگیری از حذف داده، ثبت متوقف شد.");
            return;
        }
        String previous = (String) previousValue;

        try {
            org.json.JSONObject saved = new org.json.JSONObject();
            saved.put("at", at);
            saved.put("title", title);
            saved.put("body", body);
            saved.put("repeat", repeat);
            saved.put("scope", scope);

            boolean stored = preferences.edit()
                    .putString(key, saved.toString())
                    .commit();
            if (!stored) {
                call.reject("ذخیره پایدار اطلاعات یادآوری ناموفق بود.");
                return;
            }
        } catch (org.json.JSONException e) {
            call.reject("ذخیره اطلاعات یادآوری ناموفق بود.", e);
            return;
        }

        try {
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    context, id, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, at, pendingIntent);
        } catch (RuntimeException e) {
            android.content.SharedPreferences.Editor rollback = preferences.edit();
            if (previous == null) rollback.remove(key);
            else rollback.putString(key, previous);
            boolean restored = rollback.commit();
            try {
                if (previous != null) scheduleRestoredReminder(context, alarmManager, id,
                        new org.json.JSONObject(previous));
                else cancelRestoredReminder(context, alarmManager, id);
            } catch (Exception rollbackError) {
                e.addSuppressed(rollbackError);
            }
            call.reject(restored ? "ثبت زمان‌بندی یادآوری توسط Android ناموفق بود؛ یادآوری قبلی بازیابی شد." : "ثبت زمان‌بندی و بازگردانی داده قبلی کامل نشد.", e);
            return;
        }

        JSObject result = new JSObject();
        result.put("id", id);
        result.put("scheduled", true);
        call.resolve(result);
    }

    @PluginMethod
    public void cancelReminder(PluginCall call) {
        int id = call.getInt("id", -1);
        if (id < 0) {
            call.reject("شناسه یادآوری معتبر نیست.");
            return;
        }
        Context context = getContext();
        Intent intent = new Intent(context, RahbordReminderReceiver.class);
        PendingIntent pending = PendingIntent.getBroadcast(context, id, intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (pending != null) {
            if (manager != null) manager.cancel(pending);
            pending.cancel();
        }
        boolean removed = context.getSharedPreferences("rahbord_reminders", Context.MODE_PRIVATE)
                .edit().remove("r_" + id).commit();
        if (!removed) {
            RahbordBootReceiver.restorePendingReminders(context, false);
            call.reject("حذف پایدار یادآوری ناموفق بود؛ برای بازگردانی زمان‌بندی قبلی تلاش شد.");
            return;
        }
        JSObject result = new JSObject();
        result.put("cancelled", true);
        call.resolve(result);
    }

    // ---------- Notification permission ----------

    @PluginMethod
    public void listReminders(PluginCall call) {
        // Rebuild missing future alarms when the user opens the reminder list,
        // including after force-stop or an OEM process cleanup.
        RahbordBootReceiver.restorePendingReminders(getContext(), false);
        JSArray reminders = new JSArray();
        java.util.Map<String, ?> all = getContext().getSharedPreferences(
                "rahbord_reminders", Context.MODE_PRIVATE).getAll();
        for (java.util.Map.Entry<String, ?> entry : all.entrySet()) {
            String key = entry.getKey();
            if (key == null || !key.startsWith("r_")) continue;
            if (!(entry.getValue() instanceof String)) {
                call.reject("ساختار یکی از یادآورهای ذخیره‌شده ناشناخته است؛ پشتیبان‌گیری متوقف شد.");
                return;
            }
            try {
                int id = Integer.parseInt(key.substring(2));
                org.json.JSONObject saved = new org.json.JSONObject((String) entry.getValue());
                JSObject item = new JSObject();
                item.put("id", id);
                item.put("at", saved.optLong("at", 0L));
                item.put("title", saved.optString("title", "یادآوری دفترچه راهبرد"));
                item.put("body", saved.optString("body", "زمان پیگیری چرخه فرا رسیده است."));
                item.put("repeat", saved.optString("repeat", "none"));
                item.put("scope", saved.optString("scope", "custom"));
                reminders.put(item);
            } catch (Exception error) {
                call.reject("یکی از یادآورهای ذخیره‌شده قابل خواندن نیست؛ برای جلوگیری از حذف داده، پشتیبان‌گیری متوقف شد.", error);
                return;
            }
        }
        JSObject result = new JSObject();
        result.put("reminders", reminders);
        call.resolve(result);
    }

    @PluginMethod
    public void restoreReminders(PluginCall call) {
        org.json.JSONArray incoming = call.getArray("reminders");
        if (incoming == null) {
            call.reject("فهرست یادآورها معتبر نیست.");
            return;
        }
        Context context = getContext();
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            call.reject("سرویس زمان‌بندی یادآوری در دسترس نیست؛ اطلاعات تغییر نکرد.");
            return;
        }
        java.util.Map<Integer, String> replacement = new java.util.LinkedHashMap<>();
        try {
            for (int i = 0; i < incoming.length(); i++) {
                org.json.JSONObject item = incoming.getJSONObject(i);
                int id = item.getInt("id");
                long at = item.getLong("at");
                if (id < 0 || at <= 0 || replacement.containsKey(id)) throw new IllegalArgumentException("شناسه یا زمان یادآوری نامعتبر است.");
                org.json.JSONObject saved = new org.json.JSONObject();
                saved.put("at", at);
                saved.put("title", item.getString("title"));
                saved.put("body", item.getString("body"));
                String repeat = item.optString("repeat", "none");
                if (!"none".equals(repeat) && !"daily".equals(repeat) && !"weekly".equals(repeat)) throw new IllegalArgumentException("الگوی تکرار نامعتبر است.");
                saved.put("repeat", repeat);
                String scope = item.optString("scope", "custom");
                if (!"custom".equals(scope) && !"cycle".equals(scope) && !"step".equals(scope)) throw new IllegalArgumentException("دامنه یادآوری نامعتبر است.");
                saved.put("scope", scope);
                replacement.put(id, saved.toString());
            }
        } catch (Exception invalid) {
            call.reject("ساختار یکی از یادآورها معتبر نیست؛ اطلاعات تغییر نکرد.", invalid);
            return;
        }

        android.content.SharedPreferences prefs = context.getSharedPreferences("rahbord_reminders", Context.MODE_PRIVATE);
        java.util.Map<String, ?> all = prefs.getAll();
        java.util.Map<String, String> previous = new java.util.LinkedHashMap<>();
        for (java.util.Map.Entry<String, ?> entry : all.entrySet()) {
            if (entry.getKey() != null && entry.getKey().startsWith("r_") && entry.getValue() instanceof String) {
                previous.put(entry.getKey(), (String) entry.getValue());
            }
        }

        // Persist the complete replacement in one synchronous preferences commit.
        android.content.SharedPreferences.Editor editor = prefs.edit();
        for (String key : previous.keySet()) editor.remove(key);
        for (java.util.Map.Entry<Integer, String> entry : replacement.entrySet()) editor.putString("r_" + entry.getKey(), entry.getValue());
        if (!editor.commit()) {
            call.reject("ذخیره مجموعه یادآورها ناموفق بود؛ داده قبلی حفظ شد.");
            return;
        }

        try {
            for (java.util.Map.Entry<Integer, String> entry : replacement.entrySet()) {
                org.json.JSONObject saved = new org.json.JSONObject(entry.getValue());
                long at = saved.optLong("at", 0L);
                if (at <= System.currentTimeMillis()) continue;
                scheduleRestoredReminder(context, alarmManager, entry.getKey(), saved);
            }
        } catch (Exception scheduleError) {
            android.content.SharedPreferences.Editor rollback = prefs.edit();
            for (Integer id : replacement.keySet()) rollback.remove("r_" + id);
            for (java.util.Map.Entry<String, String> entry : previous.entrySet()) rollback.putString(entry.getKey(), entry.getValue());
            boolean restored = rollback.commit();
            for (java.util.Map.Entry<String, String> entry : previous.entrySet()) {
                try { int id = Integer.parseInt(entry.getKey().substring(2)); scheduleRestoredReminder(context, alarmManager, id, new org.json.JSONObject(entry.getValue())); } catch (Exception ignored) {}
            }
            for (Integer id : replacement.keySet()) if (!previous.containsKey("r_" + id)) cancelRestoredReminder(context, alarmManager, id);
            call.reject(restored ? "زمان‌بندی یادآورها ناموفق بود؛ داده قبلی بازگردانده شد." : "زمان‌بندی و بازگردانی یادآورها کامل نشد؛ وضعیت نیازمند بررسی است.", scheduleError);
            return;
        }

        for (String oldKey : previous.keySet()) {
            try {
                int oldId = Integer.parseInt(oldKey.substring(2));
                if (!replacement.containsKey(oldId)) cancelRestoredReminder(context, alarmManager, oldId);
            } catch (Exception ignored) {}
        }
        JSObject result = new JSObject();
        result.put("restored", replacement.size());
        call.resolve(result);
    }

    private void scheduleRestoredReminder(Context context, AlarmManager alarmManager, int id, org.json.JSONObject saved) {
        Intent intent = new Intent(context, RahbordReminderReceiver.class);
        intent.putExtra("title", saved.optString("title", "یادآوری دفترچه راهبرد"));
        intent.putExtra("body", saved.optString("body", "زمان پیگیری چرخه فرا رسیده است."));
        intent.putExtra("id", id);
        intent.putExtra("repeat", saved.optString("repeat", "none"));
        intent.putExtra("scope", saved.optString("scope", "custom"));
        intent.putExtra("at", saved.optLong("at", 0L));
        PendingIntent pending = PendingIntent.getBroadcast(context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long at = saved.optLong("at", 0L);
        if (at > System.currentTimeMillis()) alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);
    }

    private void cancelRestoredReminder(Context context, AlarmManager alarmManager, int id) {
        Intent intent = new Intent(context, RahbordReminderReceiver.class);
        PendingIntent pending = PendingIntent.getBroadcast(context, id, intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pending != null) { alarmManager.cancel(pending); pending.cancel(); }
    }

    @PluginMethod
    public void requestNotificationPermission(PluginCall call) {
        if (Build.VERSION.SDK_INT < 33) {
            RahbordBootReceiver.restorePendingReminders(getContext(), false);
            resolveNotification(call, true);
            return;
        }

        if (getPermissionState("notifications") == PermissionState.GRANTED) {
            RahbordBootReceiver.restorePendingReminders(getContext(), false);
            resolveNotification(call, true);
            return;
        }

        requestPermissionForAlias(
            "notifications",
            call,
            "notificationPermissionResult"
        );
    }

    @PermissionCallback
    private void notificationPermissionResult(PluginCall call) {
        if (call == null) return;

        boolean granted =
            Build.VERSION.SDK_INT < 33
            || getPermissionState("notifications") == PermissionState.GRANTED;

        if (granted) {
            RahbordBootReceiver.restorePendingReminders(getContext(), false);
        }
        resolveNotification(call, granted);
    }

    private void resolveNotification(PluginCall call, boolean granted) {
        JSObject result = new JSObject();
        result.put("granted", granted);
        call.resolve(result);
    }
}
