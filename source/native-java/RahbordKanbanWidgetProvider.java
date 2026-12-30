package ir.azmoonyar.daftarchestrategy;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import org.json.JSONArray;
import org.json.JSONObject;

public final class RahbordKanbanWidgetProvider extends AppWidgetProvider {
    private static final String PREFS = "rahbord_kanban_widget";
    private static final String SNAPSHOT = "snapshot";

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) updateOne(context, manager, id);
    }

    @Override public void onEnabled(Context context) { updateAll(context); }

    public static void updateAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        ComponentName provider = new ComponentName(context, RahbordKanbanWidgetProvider.class);
        int[] ids = manager.getAppWidgetIds(provider);
        for (int id : ids) updateOne(context, manager, id);
    }

    private static void updateOne(Context context, AppWidgetManager manager, int id) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_kanban);
        String raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(SNAPSHOT, "");
        try {
            if (raw.isEmpty()) throw new org.json.JSONException("empty");
            JSONObject data = new JSONObject(raw);
            views.setTextViewText(R.id.widget_board, data.optString("board", "تابلوی کانبان"));
            views.setTextViewText(R.id.widget_counts,
                    "کل " + data.optInt("total", 0) + "  ·  انجام‌شده " + data.optInt("done", 0)
                    + "  ·  عقب‌افتاده " + data.optInt("overdue", 0));
            JSONArray tasks = data.optJSONArray("tasks");
            StringBuilder lines = new StringBuilder();
            if (tasks != null) {
                for (int i = 0; i < Math.min(tasks.length(), 3); i++) {
                    JSONObject task = tasks.optJSONObject(i);
                    if (task == null) continue;
                    if (lines.length() > 0) lines.append("\n");
                    lines.append("• ").append(task.optString("title", "کار بدون عنوان"));
                }
            }
            views.setTextViewText(R.id.widget_tasks,
                    lines.length() == 0 ? "کار مهمی ثبت نشده است" : lines.toString());
        } catch (org.json.JSONException error) {
            views.setTextViewText(R.id.widget_board, "دفترچه راهبرد · کانبان");
            views.setTextViewText(R.id.widget_counts, "برای دریافت اطلاعات، برنامه را باز کنید.");
            views.setTextViewText(R.id.widget_tasks, "آخرین وضعیت تابلو پس از همگام‌سازی نمایش داده می‌شود.");
        }
        Intent launch = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pending = PendingIntent.getActivity(context, 7301, launch,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            views.setOnClickPendingIntent(R.id.widget_root, pending);
        }
        manager.updateAppWidget(id, views);
    }
}
