package ir.azmoonyar.daftarchestrategy;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import org.json.JSONObject;

import java.util.Map;

public class RahbordBootReceiver extends BroadcastReceiver {

    private static final String TAG = "RahbordBootReceiver";
    private static final String PREFS = "rahbord_reminders";

    @Override
    public void onReceive(Context context, Intent event) {

        if (context == null || event == null) {
            return;
        }

        if (!Intent.ACTION_BOOT_COMPLETED.equals(event.getAction())) {
            return;
        }

        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        if (alarmManager == null) {
            Log.e(TAG, "AlarmManager is unavailable.");
            return;
        }

        Map<String, ?> reminders =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .getAll();

        long now = System.currentTimeMillis();

        for (Map.Entry<String, ?> entry : reminders.entrySet()) {

            String key = entry.getKey();

            if (key == null
                    || !key.startsWith("r_")
                    || !(entry.getValue() instanceof String)) {
                continue;
            }

            try {
                int id = Integer.parseInt(key.substring(2));

                JSONObject data = new JSONObject(
                        (String) entry.getValue()
                );

                long at = data.optLong("at", 0);

                if (at <= now) {
                    removeReminder(context, key);
                    continue;
                }

                Intent reminderIntent =
                        new Intent(context, RahbordReminderReceiver.class);

                reminderIntent.putExtra("id", id);
                reminderIntent.putExtra(
                        "title",
                        data.optString(
                                "title",
                                "یادآوری دفترچه راهبرد"
                        )
                );
                reminderIntent.putExtra(
                        "body",
                        data.optString(
                                "body",
                                "زمان پیگیری چرخه فرا رسیده است."
                        )
                );

                PendingIntent pendingIntent =
                        PendingIntent.getBroadcast(
                                context,
                                id,
                                reminderIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT
                                        | PendingIntent.FLAG_IMMUTABLE
                        );

                alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        at,
                        pendingIntent
                );

            } catch (Exception error) {
                Log.w(
                        TAG,
                        "Could not restore reminder: " + key,
                        error
                );
            }
        }
    }

    private void removeReminder(Context context, String key) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(key)
                .apply();
    }
}
