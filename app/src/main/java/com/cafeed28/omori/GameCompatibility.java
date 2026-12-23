package com.cafeed28.omori;

import android.app.Activity;
import android.os.Build;
import android.view.Display;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.WebView;

import java.util.Map;
import java.util.WeakHashMap;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/** Android-specific window and WebView lifecycle handling for the game session. */
public final class GameCompatibility {
    private static final Map<WebView, String> SAFE_AREA_SCRIPTS = new WeakHashMap<>();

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

        // Ask Android for the requested refresh rate through both the preferred
        // mode ID and the legacy preferred refresh-rate hint.
        attributes.preferredRefreshRate = targetRate;
        if (bestMode != null && bestDifference <= 2.0f) {
            attributes.preferredDisplayModeId = bestMode.getModeId();
        } else {
            attributes.preferredDisplayModeId = 0;
        }
        window.setAttributes(attributes);
    }

    public static void configureSafeArea(WebView webView) {
        if (webView == null) return;

        ViewCompat.setOnApplyWindowInsetsListener(webView, (view, windowInsets) -> {
            int insetTypes = WindowInsetsCompat.Type.displayCutout()
                    | WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.mandatorySystemGestures();
            Insets insets = windowInsets.getInsets(insetTypes);
            Insets systemBars = windowInsets.getInsetsIgnoringVisibility(
                    WindowInsetsCompat.Type.systemBars());
            float density = view.getResources().getDisplayMetrics().density;
            int left = Math.round(Math.max(insets.left, systemBars.left) / density);
            int top = Math.round(Math.max(insets.top, systemBars.top) / density);
            int right = Math.round(Math.max(insets.right, systemBars.right) / density);
            int bottom = Math.round(Math.max(insets.bottom, systemBars.bottom) / density);

            String script = "(function(){"
                    + "var root=document.documentElement;if(!root)return;"
                    + "var values={left:" + left + ",top:" + top
                    + ",right:" + right + ",bottom:" + bottom + "};"
                    + "Object.keys(values).forEach(function(edge){"
                    + "var value=values[edge]+'px';"
                    + "root.style.setProperty('--omori-safe-area-'+edge,value);"
                    + "root.style.setProperty('--safe-area-inset-'+edge,value);"
                    + "});"
                    + "window.dispatchEvent(new CustomEvent('omori-safe-area-change',{detail:values}));"
                    + "})();";
            synchronized (SAFE_AREA_SCRIPTS) {
                SAFE_AREA_SCRIPTS.put(webView, script);
            }
            webView.evaluateJavascript(script, null);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(webView);
    }

    /** Reapplies the latest insets after each page navigation. */
    public static void applySafeArea(WebView webView) {
        if (webView == null) return;
        String script;
        synchronized (SAFE_AREA_SCRIPTS) {
            script = SAFE_AREA_SCRIPTS.get(webView);
        }
        if (script != null) webView.evaluateJavascript(script, null);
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
                "if(window.nw&&window.nw.Window){window.nw.Window.get().dispatchEvent(new Event('restore'));}"
                        + "window.dispatchEvent(new Event('omori-native-resume'));",
                null);
    }

    public static void pauseGame(WebView webView) {
        if (webView == null) return;
        // Queue the game/audio pause notification first, but never make Android's
        // Activity pause lifecycle depend on a JavaScript callback.
        webView.evaluateJavascript(
                "if(window.nw&&window.nw.Window){window.nw.Window.get().dispatchEvent(new Event('minimize'));}"
                        + "window.dispatchEvent(new Event('omori-native-pause'));",
                null);
        webView.onPause();
        webView.pauseTimers();
    }
}
