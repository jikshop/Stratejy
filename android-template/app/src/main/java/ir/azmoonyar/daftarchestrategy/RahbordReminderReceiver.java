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
            return;
        }

        // Android 13+: notification permission is required.
        if (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission(
                        Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED) {
            // Retain reminder metadata if notification permission was revoked.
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
            removeSavedReminder(context, id);
        } catch (SecurityException ignored) {
            // Retain the saved record if Android rejects delivery.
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
