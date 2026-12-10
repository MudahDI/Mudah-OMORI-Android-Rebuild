package com.cafeed28.omori;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetManager;
import android.graphics.Rect;
import android.net.Uri;
import android.util.AttributeSet;
import android.util.Log;
import android.view.Display;
import android.view.View;
import android.view.Window;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public class OmoWebView extends WebView {
    public interface OnCloseWindowListener {
        void onCloseWindow();
    }

    private OnCloseWindowListener mOnCloseWindowListener;
    private final AssetManager mAssets;
    private final String mDataDirectory;
    private final String mGameDirectory;
    private final String mKey;
    private final boolean mOneLoader;

    public void setOnCloseWindowListener(OnCloseWindowListener l) {
        mOnCloseWindowListener = l;
    }

    public OmoWebView(Context context) { this(context, null); }
    public OmoWebView(Context context, @Nullable AttributeSet attrs) { this(context, attrs, 0); }
    public OmoWebView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    @SuppressLint("SetJavaScriptEnabled")
    public OmoWebView(Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);

        OmoApplication application = (OmoApplication) context.getApplicationContext();
        SharedPreferences preferences = application.getPreferences();

        mAssets = context.getAssets();
        mDataDirectory = context.getFilesDir().getPath();
        mGameDirectory = preferences.getString(context.getString(R.string.preference_directory), null);
        mKey = preferences.getString(context.getString(R.string.preference_key), null);
        mOneLoader = preferences.getBoolean(context.getString(R.string.preference_oneloader), false);

        addJavascriptInterface(new NwCompat(this, mDataDirectory, mGameDirectory, mKey), NwCompat.INTERFACE);
        if (context instanceof GameActivity) {
            addJavascriptInterface(new AchievementRuntimeBridge((GameActivity) context), "omoriAchievements");
        }
        setWebViewClient(new ViewClient());
        setWebChromeClient(new ChromeClient());
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        setKeepScreenOn(true);
        setOverScrollMode(OVER_SCROLL_NEVER);

        WebSettings settings = getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        settings.setLoadsImagesAutomatically(true);
        settings.setMediaPlaybackRequiresUserGesture(false);

        if (context instanceof Activity) {
            Activity activity = (Activity) context;
            Window window = activity.getWindow();
            int refreshRate = Integer.parseInt(preferences.getString(
                    context.getString(R.string.preference_refresh_rate), "60"));
            if (refreshRate > 0) setFrameRate(window, refreshRate);
        } else {
            Debug.i().log(Log.ERROR, "failed to set frame rate, isAttachedToWindow() == false, how?");
            Toast.makeText(getContext(), "Failed to set frame rate, view logs for details", Toast.LENGTH_LONG).show();
        }
    }

    public void start() {
        var url = new Uri.Builder().scheme("http").authority("game").appendPath("index.html").build().toString();
        loadUrl(url);
    }

    private void setFrameRate(Window window, int frameRate) {
        Display display = window.getWindowManager().getDefaultDisplay();
        if (Math.floor(display.getRefreshRate()) == frameRate) return;

        Display.Mode currentMode = display.getMode();
        Debug.i().log(Log.INFO, "current mode: %s", currentMode);
        Display.Mode targetMode = null;
        for (Display.Mode mode : display.getSupportedModes()) {
            Debug.i().log(Log.INFO, "mode: %s", mode.toString());
            boolean sameResolutionMode = currentMode.getPhysicalWidth() == mode.getPhysicalWidth()
                    && currentMode.getPhysicalHeight() == mode.getPhysicalHeight();
            if (sameResolutionMode && Math.floor(mode.getRefreshRate()) == frameRate) {
                targetMode = mode;
                break;
            }
        }
        if (targetMode != null) {
            Debug.i().log(Log.INFO, "targetMode(%d): %s", targetMode.getModeId(), targetMode);
            var attributes = window.getAttributes();
            attributes.preferredRefreshRate = targetMode.getRefreshRate();
            window.setAttributes(attributes);
        } else {
            Debug.i().log(Log.WARN, "requested refresh rate %d Hz is not supported; using system default", frameRate);
        }
    }

    public void eval(String format, Object... args) {
        String code = String.format(Locale.ENGLISH, format, args);
        evaluateJavascript(code, null);
    }

    @Override
    protected void onFocusChanged(boolean focused, int direction, Rect previouslyFocusedRect) {
        if (!focused) requestFocus();
        super.onFocusChanged(focused, direction, previouslyFocusedRect);
    }

    private class ViewClient extends WebViewClient {
        private final NwCompatPathHandler mPathHandler = new NwCompatPathHandler(mAssets, mGameDirectory);
        @Override
        public void onPageFinished(WebView view, String url) {
            super.onPageFinished(view, url);
            if (url != null && url.startsWith("http://game/")) injectAchievementRuntime();
        }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            var path = request.getUrl().getEncodedPath();
            if (path == null) return null;
            if (path.charAt(0) == '/') path = path.substring(1);
            if (path.contains("%")) {
                var decodedPath = Uri.decode(path);
                if (!decodedPath.contains("\0")) path = decodedPath;
            }
            return mPathHandler.handle(path, mOneLoader);
        }
    }

    private void injectAchievementRuntime() {
        try (InputStream input = mAssets.open("achievement-runtime.js");
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            evaluateJavascript(output.toString("UTF-8"), null);
        } catch (Exception e) {
            Debug.i().log(Log.ERROR, "failed to inject achievement runtime: %s", e.toString());
        }
    }

    private class ChromeClient extends WebChromeClient {
        @Override
        public void onCloseWindow(WebView window) {
            if (mOnCloseWindowListener != null) mOnCloseWindowListener.onCloseWindow();
            super.onCloseWindow(window);
        }
        @Override
        public boolean onConsoleMessage(@NonNull ConsoleMessage consoleMessage) {
            var logLine = String.format("[CONSOLE]: %s", consoleMessage.message());
            if (BuildConfig.DEBUG) {
                switch (consoleMessage.messageLevel()) {
                    case ERROR:
                        Debug.i().log(Log.ERROR, "%s\n  from %s:%s", logLine, consoleMessage.sourceId(), consoleMessage.lineNumber());
                        break;
                    case WARNING: Debug.i().log(Log.WARN, logLine); break;
                    case LOG: Debug.i().log(Log.INFO, logLine); break;
                    case TIP:
                    case DEBUG: Debug.i().log(Log.DEBUG, logLine); break;
                }
            }
            return true;
        }
    }
}