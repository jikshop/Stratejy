package ir.azmoonyar.daftarchestrategy;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;

public class RahbordReminderReceiver extends BroadcastReceiver {

    private static final String CHANNEL = "rahbord_reminders";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) {
            return;
        }

        int id = intent.getIntExtra(
                "id",
                (int) (System.currentTimeMillis() & 0x7fffffff)
        );

        String title = intent.getStringExtra("title");
        String body = intent.getStringExtra("body");
        String repeat = intent.getStringExtra("repeat");
        if (repeat == null) repeat = "none";
        String scope = intent.getStringExtra("scope");
        if (scope == null) scope = "custom";
        long scheduledAt = intent.getLongExtra("at", System.currentTimeMillis());

        if (title == null || title.trim().isEmpty()) {
            title = "یادآوری دفترچه راهبرد";
        }

        if (body == null || body.trim().isEmpty()) {
            body = "زمان پیگیری چرخه فرا رسیده است.";
        }

        NotificationManager manager =
                (NotificationManager) context.getSystemService(
                        Context.NOTIFICATION_SERVICE
                );

        if (manager == null) {
            if ("daily".equals(repeat) || "weekly".equals(repeat)) scheduleNext(context, id, title, body, repeat, scope, scheduledAt);
            return;
        }

        // Android 13+: notification permission is required. Keep recurring
        // reminders alive even if the permission was revoked after scheduling.
        if (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission(
                        Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED) {
            if ("daily".equals(repeat) || "weekly".equals(repeat)) scheduleNext(context, id, title, body, repeat, scope, scheduledAt);
            return;
        }

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL,
                    "یادآوری‌های دفترچه راهبرد",
                    NotificationManager.IMPORTANCE_HIGH
            );

            channel.setDescription(
                    "یادآوری‌های زمان‌بندی‌شده دفترچه راهبرد"
            );

            manager.createNotificationChannel(channel);
        }

        NotificationCompat.Builder builder =
                new NotificationCompat.Builder(context, CHANNEL)
                        .setSmallIcon(android.R.drawable.ic_dialog_info)
                        .setContentTitle(title)
                        .setContentText(body)
                        .setStyle(new NotificationCompat.BigTextStyle()
                                .bigText(body))
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setAutoCancel(true);

        Intent launch =
                context.getPackageManager()
                        .getLaunchIntentForPackage(context.getPackageName());

        if (launch != null) {
            launch.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_SINGLE_TOP
            );

            PendingIntent pendingIntent = PendingIntent.getActivity(
                    context,
                    id,
                    launch,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | PendingIntent.FLAG_IMMUTABLE
            );

            builder.setContentIntent(pendingIntent);
        }

        try {
            manager.notify(id, builder.build());
            if ("daily".equals(repeat) || "weekly".equals(repeat)) {
                scheduleNext(context, id, title, body, repeat, scope, scheduledAt);
            } else {
                removeSavedReminder(context, id);
            }
        } catch (SecurityException ignored) {
            // Retain and advance recurring reminders if Android rejects delivery.
            if ("daily".equals(repeat) || "weekly".equals(repeat)) scheduleNext(context, id, title, body, repeat, scope, scheduledAt);
        }
    }

    private void scheduleNext(Context context, int id, String title, String body, String repeat, String scope, long scheduledAt) {
        java.util.Calendar next = java.util.Calendar.getInstance();
        next.setTimeInMillis(scheduledAt > 0 ? scheduledAt : System.currentTimeMillis());
        next.add(java.util.Calendar.DATE, "daily".equals(repeat) ? 1 : 7);
        while (next.getTimeInMillis() <= System.currentTimeMillis()) {
            next.add(java.util.Calendar.DATE, "daily".equals(repeat) ? 1 : 7);
        }
        long nextAt = next.getTimeInMillis();
        android.content.SharedPreferences prefs = context.getSharedPreferences(
                "rahbord_reminders", Context.MODE_PRIVATE);
        org.json.JSONObject saved = new org.json.JSONObject();
        try {
            saved.put("at", nextAt);
            saved.put("title", title);
            saved.put("body", body);
            saved.put("repeat", repeat);
            saved.put("scope", scope);
            if (!prefs.edit().putString("r_" + id, saved.toString()).commit()) return;
            Intent nextIntent = new Intent(context, RahbordReminderReceiver.class);
            nextIntent.putExtra("id", id);
            nextIntent.putExtra("title", title);
            nextIntent.putExtra("body", body);
            nextIntent.putExtra("repeat", repeat);
            nextIntent.putExtra("scope", scope);
            nextIntent.putExtra("at", nextAt);
            android.app.PendingIntent pending = android.app.PendingIntent.getBroadcast(
                    context, id, nextIntent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE);
            android.app.AlarmManager alarms = (android.app.AlarmManager)
                    context.getSystemService(Context.ALARM_SERVICE);
            if (alarms != null) alarms.setAndAllowWhileIdle(
                    android.app.AlarmManager.RTC_WAKEUP, nextAt, pending);
        } catch (Exception error) {
            android.util.Log.e("RahbordReminder", "Could not schedule recurring reminder", error);
        }
    }

    private void removeSavedReminder(Context context, int id) {
        context.getSharedPreferences(
                "rahbord_reminders",
                Context.MODE_PRIVATE
        ).edit()
                .remove("r_" + id)
                .apply();
    }
}
