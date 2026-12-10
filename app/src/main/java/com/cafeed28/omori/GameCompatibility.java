package com.cafeed28.omori;

import android.app.Activity;
import android.os.Build;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.WebView;

import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/** Android-specific window and WebView lifecycle handling for the game session. */
public final class GameCompatibility {
    private GameCompatibility() {}

    public static void configureWindow(Activity activity) {
        Window window = activity.getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, false);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams attributes = window.getAttributes();
            attributes.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(attributes);
        }

        hideSystemBars(activity);
    }

    public static void hideSystemBars(Activity activity) {
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(activity.getWindow(), activity.getWindow().getDecorView());
        if (controller == null) return;
        controller.hide(WindowInsetsCompat.Type.systemBars());
        controller.setSystemBarsBehavior(
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    }

    public static void resumeGame(WebView webView) {
        if (webView == null) return;
        webView.resumeTimers();
        webView.onResume();
        webView.evaluateJavascript(
                "if(window.nw&&window.nw.Window){window.nw.Window.get().dispatchEvent(new Event('restore'));}",
                null);
    }

    public static void pauseGame(WebView webView) {
        if (webView == null) return;
        webView.evaluateJavascript(
                "if(window.nw&&window.nw.Window){window.nw.Window.get().dispatchEvent(new Event('minimize'));}",
                value -> {
                    webView.onPause();
                    webView.pauseTimers();
                });
    }
}
