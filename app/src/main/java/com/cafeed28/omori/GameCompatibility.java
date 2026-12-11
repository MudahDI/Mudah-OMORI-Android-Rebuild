package com.cafeed28.omori;

import android.app.Activity;
import android.os.Build;
import android.view.Display;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.WebView;

import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/** Android-specific window and WebView lifecycle handling for the game session. */
public final class GameCompatibility {
    private GameCompatibility() {}

    public static void configureWindow(Activity activity, String refreshRatePreference) {
        Window window = activity.getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, false);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams attributes = window.getAttributes();
            attributes.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(attributes);
        }

        applyPreferredRefreshRate(activity, refreshRatePreference);
        hideSystemBars(activity);
    }

    /**
     * Requests a display mode matching the selected refresh rate without changing
     * the panel resolution. This is a display preference, not a game FPS limiter.
     */
    private static void applyPreferredRefreshRate(Activity activity, String preference) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return;

        int targetRate;
        try {
            targetRate = Integer.parseInt(preference);
        } catch (Exception ignored) {
            targetRate = 0;
        }

        Window window = activity.getWindow();
        WindowManager.LayoutParams attributes = window.getAttributes();
        if (targetRate <= 0) {
            attributes.preferredRefreshRate = 0f;
            attributes.preferredDisplayModeId = 0;
            window.setAttributes(attributes);
            return;
        }

        Display display = window.getWindowManager().getDefaultDisplay();
        Display.Mode currentMode = display.getMode();
        Display.Mode bestMode = null;
        float bestDifference = Float.MAX_VALUE;

        for (Display.Mode mode : display.getSupportedModes()) {
            if (mode.getPhysicalWidth() != currentMode.getPhysicalWidth()
                    || mode.getPhysicalHeight() != currentMode.getPhysicalHeight()) {
                continue;
            }
            float difference = Math.abs(mode.getRefreshRate() - targetRate);
            if (difference < bestDifference) {
                bestDifference = difference;
                bestMode = mode;
            }
        }

        // Ask Android for 60 Hz through both the preferred mode ID and the
        // legacy preferred refresh-rate hint. The WebView frame loop is capped
        // separately by the early NWCompat requestAnimationFrame shim.
        attributes.preferredRefreshRate = targetRate;
        if (bestMode != null && bestDifference <= 2.0f) {
            attributes.preferredDisplayModeId = bestMode.getModeId();
        } else {
            attributes.preferredDisplayModeId = 0;
        }
        window.setAttributes(attributes);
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
