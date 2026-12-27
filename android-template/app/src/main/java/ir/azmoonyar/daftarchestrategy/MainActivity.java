package ir.azmoonyar.daftarchestrategy;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    private boolean immersiveMode = false;

    public void setImmersiveMode(boolean enabled) {
        immersiveMode = enabled;
        getSharedPreferences("rahbord_display", MODE_PRIVATE)
                .edit().putBoolean("immersive", enabled).apply();
        applyImmersiveMode();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && immersiveMode) applyImmersiveMode();
    }

    private void applyImmersiveMode() {
        android.view.Window window = getWindow();
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            android.view.WindowInsetsController controller = window.getInsetsController();
            if (controller == null) return;
            int bars = android.view.WindowInsets.Type.statusBars() | android.view.WindowInsets.Type.navigationBars();
            if (immersiveMode) {
                controller.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(bars);
            } else controller.show(bars);
        } else {
            android.view.View decor = window.getDecorView();
            if (immersiveMode) decor.setSystemUiVisibility(
                    android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                    | android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
            else decor.setSystemUiVisibility(android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(RahbordNativePlugin.class);
        super.onCreate(savedInstanceState);
        immersiveMode = getSharedPreferences("rahbord_display", MODE_PRIVATE)
                .getBoolean("immersive", false);
        if (immersiveMode) getWindow().getDecorView().post(this::applyImmersiveMode);
    }
}
