package ir.azmoonyar.daftarchestrategy;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

public class RahbordOverlayService extends Service {

    public static final String ACTION_SHOW = "rahbord.SHOW";
    public static final String ACTION_UPDATE = "rahbord.UPDATE";

    private static final String CHANNEL = "rahbord_overlay";
    private static final int NOTIFICATION_ID = 7301;

    private WindowManager wm;
    private View bubble;
    private View panel;
    private WindowManager.LayoutParams bubbleParams;

    private String title = "چرخه فعال";
    private String step = "مرحله جاری";
    private int progress = 0;
    private String accent = "teal";
    private String themeLevel = "balanced";
    private String themeMode = "system";
    private String themeDensity = "comfortable";

    @Override
    public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        createChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            title = intent.getStringExtra("title") != null
                    ? intent.getStringExtra("title") : title;
            step = intent.getStringExtra("step") != null
                    ? intent.getStringExtra("step") : step;
            progress = Math.max(0,
                    Math.min(100, intent.getIntExtra("progress", progress)));
            accent = intent.getStringExtra("accent") != null ? intent.getStringExtra("accent") : accent;
            themeLevel = intent.getStringExtra("themeLevel") != null ? intent.getStringExtra("themeLevel") : themeLevel;
            themeMode = intent.getStringExtra("themeMode") != null ? intent.getStringExtra("themeMode") : themeMode;
            themeDensity = intent.getStringExtra("themeDensity") != null ? intent.getStringExtra("themeDensity") : themeDensity;
        } else {
            android.content.SharedPreferences saved = getSharedPreferences("rahbord_overlay_state", MODE_PRIVATE);
            title = saved.getString("title", title);
            step = saved.getString("step", step);
            progress = Math.max(0, Math.min(100, saved.getInt("progress", progress)));
            accent = saved.getString("accent", accent);
            themeLevel = saved.getString("themeLevel", themeLevel);
            themeMode = saved.getString("themeMode", themeMode);
            themeDensity = saved.getString("themeDensity", themeDensity);
        }
        getSharedPreferences("rahbord_overlay_state", MODE_PRIVATE).edit()
                .putString("title", title).putString("step", step)
                .putInt("progress", progress).putString("accent", accent)
                .putString("themeLevel", themeLevel).putString("themeMode", themeMode)
                .putString("themeDensity", themeDensity).apply();

        try {
            Notification notification = buildForeground();

            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                );
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }
        } catch (Exception e) {
            disablePersistentOverlay();
            stopSelf();
            return START_NOT_STICKY;
        }

        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            disablePersistentOverlay();
            stopSelf();
            return START_NOT_STICKY;
        }

        if (bubble == null) {
            showBubble();
        }
        if (ACTION_UPDATE.equals(intent != null ? intent.getAction() : null)) {
            refreshOverlay();
        }

        return START_STICKY;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager manager =
                    getSystemService(NotificationManager.class);

            if (manager != null) {
                NotificationChannel channel = new NotificationChannel(
                        CHANNEL,
                        "همراه شناور راهبرد",
                        NotificationManager.IMPORTANCE_LOW
                );
                channel.setDescription(
                        "اعلان دائمی سرویس پنجره شناور دفترچه راهبرد"
                );
                manager.createNotificationChannel(channel);
            }
        }
    }

    private Notification buildForeground() {
        Notification.Builder builder =
                Build.VERSION.SDK_INT >= 26
                        ? new Notification.Builder(this, CHANNEL)
                        : new Notification.Builder(this);

        Intent launch =
                getPackageManager().getLaunchIntentForPackage(getPackageName());

        if (launch != null) {
            launch.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_SINGLE_TOP
            );

            PendingIntent pendingIntent = PendingIntent.getActivity(
                    this,
                    7301,
                    launch,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | PendingIntent.FLAG_IMMUTABLE
            );

            builder.setContentIntent(pendingIntent);
        }

        return builder
                .setSmallIcon(android.R.drawable.ic_menu_info_details)
                .setContentTitle("همراه شناور دفترچه راهبرد")
                .setContentText(title + " · " + progress + "٪")
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .build();
    }

    private int accentColor() {
        switch (accent) {
            case "blue": return 0xff2563eb;
            case "violet": return 0xff7c3aed;
            case "amber": return 0xffb7791f;
            default: return 0xff087e83;
        }
    }

    private int bubbleSize() {
        if ("simple".equals(themeLevel)) return dp(48);
        if ("pro".equals(themeLevel)) return dp(60);
        return dp(54);
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), 0xff52708d);
        return drawable;
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(12), dp(8), dp(12), dp(8));
        return view;
    }

    private WindowManager.LayoutParams layout(
            int width, int height, int gravity) {

        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        WindowManager.LayoutParams params =
                new WindowManager.LayoutParams(
                        width,
                        height,
                        type,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT
                );

        params.gravity = gravity;
        return params;
    }

    private void showBubble() {
        if (wm == null || bubble != null) {
            return;
        }

        TextView view = text("ر\n" + progress + "٪", "simple".equals(themeLevel) ? 15 : 18, Color.WHITE);
        view.setBackground(shape(accentColor(), 60));

        bubble = view;
        bubbleParams = layout(
                bubbleSize(),
                bubbleSize(),
                Gravity.TOP | Gravity.START
        );

        bubbleParams.x = dp(12);
        bubbleParams.y = dp(220);

        view.setOnClickListener(v -> togglePanel());

        view.setOnTouchListener(new View.OnTouchListener() {
            float startX, startY;
            int originalX, originalY;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = event.getRawX();
                        startY = event.getRawY();
                        originalX = bubbleParams.x;
                        originalY = bubbleParams.y;
                        moved = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - startX;
                        float dy = event.getRawY() - startY;

                        if (Math.abs(dx) + Math.abs(dy) > dp(8)) {
                            moved = true;
                        }

                        if (moved) {
                            android.util.DisplayMetrics metrics = new android.util.DisplayMetrics();
                            wm.getDefaultDisplay().getMetrics(metrics);
                            int maxX = Math.max(0, metrics.widthPixels - bubbleSize());
                            int maxY = Math.max(0, metrics.heightPixels - bubbleSize());
                            bubbleParams.x = Math.max(0, Math.min(maxX, originalX + (int) dx));
                            bubbleParams.y = Math.max(0, Math.min(maxY, originalY + (int) dy));

                            try {
                                if (bubble != null) {
                                    wm.updateViewLayout(bubble, bubbleParams);
                                }
                            } catch (Exception ignored) {
                            }
                        }
                        return true;

                    case MotionEvent.ACTION_UP:
                        if (!moved) {
                            v.performClick();
                        }
                        return true;

                    case MotionEvent.ACTION_CANCEL:
                        return true;
                }
                return true;
            }
        });

        try {
            wm.addView(bubble, bubbleParams);
        } catch (Exception e) {
            bubble = null;
            bubbleParams = null;
            disablePersistentOverlay();
            stopSelf();
        }
    }

    private void togglePanel() {
        if (panel != null) {
            removePanel();
        } else {
            showPanel();
        }
    }

    private void showPanel() {
        if (wm == null || panel != null || bubble == null) {
            return;
        }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = "compact".equals(themeDensity) ? 8 : 12;
        box.setPadding(dp(pad), dp(pad - 2), dp(pad), dp(pad - 2));
        box.setBackground(shape("light".equals(themeMode) ? 0xfff4f6fb : 0xff14243a, 18));

        box.addView(text(title, 14, "light".equals(themeMode) ? 0xff172033 : Color.WHITE));
        box.addView(text("پیشرفت: " + progress + "٪", 12, "light".equals(themeMode) ? accentColor() : 0xff75e1d2));
        box.addView(text(step, 12, "light".equals(themeMode) ? 0xff334155 : 0xffdce8f5));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        TextView open = text("بازکردن", 11, Color.WHITE);
        open.setBackground(shape(accentColor(), 12));

        TextView hide = text("مخفی", 11, Color.WHITE);
        hide.setBackground(shape(0xff344b65, 12));

        TextView close = text("خاموش", 11, 0xffffc6c6);
        close.setBackground(shape(0xff54313a, 12));

        row.addView(open, new LinearLayout.LayoutParams(
                0, dp(42), 1
        ));
        row.addView(hide, new LinearLayout.LayoutParams(
                0, dp(42), 1
        ));
        row.addView(close, new LinearLayout.LayoutParams(
                0, dp(42), 1
        ));

        box.addView(row);

        open.setOnClickListener(v -> openApplication());
        hide.setOnClickListener(v -> removePanel());
        close.setOnClickListener(v -> {
            disablePersistentOverlay();
            stopSelf();
        });

        android.util.DisplayMetrics metrics = new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getMetrics(metrics);
        int desiredWidth = "simple".equals(themeLevel) ? dp(240) : ("pro".equals(themeLevel) ? dp(300) : dp(270));
        int panelWidth = Math.max(dp(190), Math.min(desiredWidth, metrics.widthPixels - dp(24)));
        WindowManager.LayoutParams params = layout(
                panelWidth,
                WindowManager.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START
        );

        int anchorX = bubbleParams != null ? bubbleParams.x : dp(12);
        params.x = Math.max(dp(8), Math.min(anchorX, metrics.widthPixels - panelWidth - dp(8)));
        int anchorY = bubbleParams != null ? bubbleParams.y + bubbleSize() + dp(8) : dp(280);
        params.y = Math.max(dp(8), Math.min(anchorY, metrics.heightPixels - dp(180)));

        try {
            wm.addView(box, params);
            panel = box;
        } catch (Exception e) {
            panel = null;
        }
    }

    private void openApplication() {
        Intent launch =
                getPackageManager().getLaunchIntentForPackage(getPackageName());

        if (launch == null) {
            return;
        }

        launch.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
        );

        try {
            startActivity(launch);
        } catch (Exception ignored) {
        }
    }

    private void refreshOverlay() {
        if (bubble != null) {
            ((TextView) bubble).setText("ر\n" + progress + "٪");
            bubble.setBackground(shape(accentColor(), 60));
            if (bubbleParams != null) {
                bubbleParams.width = bubbleSize();
                bubbleParams.height = bubbleSize();
                try { wm.updateViewLayout(bubble, bubbleParams); } catch (Exception ignored) {}
            }
        }

        if (panel != null) {
            removePanel();
            showPanel();
        }

        NotificationManager manager =
                getSystemService(NotificationManager.class);

        if (manager != null) {
            manager.notify(NOTIFICATION_ID, buildForeground());
        }
    }

    private void disablePersistentOverlay() {
        getSharedPreferences("rahbord_overlay", MODE_PRIVATE)
                .edit().putBoolean("enabled", false).apply();
    }

    private void removePanel() {
        if (panel == null) {
            return;
        }

        try {
            wm.removeView(panel);
        } catch (Exception ignored) {
        }

        panel = null;
    }

    private void removeBubble() {
        if (bubble == null) {
            return;
        }

        try {
            wm.removeView(bubble);
        } catch (Exception ignored) {
        }

        bubble = null;
        bubbleParams = null;
    }

    private int dp(int value) {
        return (int) (
                value * getResources().getDisplayMetrics().density + 0.5f
        );
    }

    @Override
    public void onDestroy() {
        removePanel();
        removeBubble();

        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } else {
            stopForeground(true);
        }

        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
