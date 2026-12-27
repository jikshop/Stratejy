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

        Intent intent = createOverlayIntent(call, RahbordOverlayService.ACTION_SHOW);
        startOverlayService(intent);
        call.resolve();
    }

    @PluginMethod
    public void updateOverlay(PluginCall call) {
        Intent intent = createOverlayIntent(call, RahbordOverlayService.ACTION_UPDATE);
        startOverlayService(intent);
        call.resolve();
    }

    private Intent createOverlayIntent(PluginCall call, String action) {
        Intent intent = new Intent(getContext(), RahbordOverlayService.class);
        intent.setAction(action);
        intent.putExtra("title", call.getData().optString("title", "چرخه فعال"));
        intent.putExtra("step", call.getData().optString("step", "مرحله جاری"));
        intent.putExtra("progress", call.getData().optInt("progress", 0));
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
        getContext().stopService(
            new Intent(getContext(), RahbordOverlayService.class)
        );
        call.resolve();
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
            android.view.View decor =
                activity.getWindow().getDecorView();

            if (enabled) {
                int flags =
                    android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                    | android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE;

                decor.setSystemUiVisibility(flags);
            } else {
                decor.setSystemUiVisibility(
                    android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                );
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

        Intent intent = new Intent(context, RahbordReminderReceiver.class);
        intent.putExtra("title", title);
        intent.putExtra("body", body);
        intent.putExtra("id", id);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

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
            alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, at, pendingIntent);
        } catch (RuntimeException e) {
            android.content.SharedPreferences.Editor rollback = preferences.edit();
            if (previous == null) rollback.remove(key);
            else rollback.putString(key, previous);
            rollback.commit();
            call.reject("ثبت زمان‌بندی یادآوری توسط Android ناموفق بود.", e);
            return;
        }

        JSObject result = new JSObject();
        result.put("id", id);
        result.put("scheduled", true);
        call.resolve(result);
    }

    // ---------- Notification permission ----------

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
