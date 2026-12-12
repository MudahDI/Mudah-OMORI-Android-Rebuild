package com.cafeed28.omori;

import static android.view.InputDevice.SOURCE_GAMEPAD;
import static android.view.InputDevice.SOURCE_JOYSTICK;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceManager;

public class GameActivity extends Activity {
    private OmoWebView mWebView;
    private Dialog mMenuDialog;
    private Dialog mQuitDialog;
    private long mSessionStartedAt;
    private long mAccumulatedSessionMs;
    private View mAchievementBanner;
    private final Handler mAchievementHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mSessionStartedAt = System.currentTimeMillis();
        AchievementManager.sessionStarted(this);
        String refreshRate = PreferenceManager.getDefaultSharedPreferences(this)
                .getString(getString(R.string.preference_refresh_rate), "60");
        GameCompatibility.configureWindow(this, refreshRate);
        setContentView(R.layout.activity_game);

        mWebView = findViewById(R.id.webView);
        mWebView.setOnCloseWindowListener(this::finishAndRemoveTask);

        // Draw edge-to-edge into short-edge display cutouts; do not reserve a black margin.
        mWebView.start();

        final CharSequence[] menuItems = new CharSequence[] {"Toggle FPS counter", "Toggle touch input", "Edit controls", "Visual Enhancement", "Take Screenshot", "Quit game"};

        mMenuDialog = new AlertDialog.Builder(this)
                .setTitle("Menu")
                .setItems(menuItems, (d, w) -> {
                    switch (w) {
                        case 0: // Toggle FPS counter
                            mWebView.eval("Graphics._toggleFPSCounter();");
                            break;
                        case 1: // Toggle touch input
                            mWebView.eval("TouchInput._toggleTouchInput();");
                            break;
                        case 2: // Edit controls
                            mWebView.eval("Input._editControls();");
                            break;
                        case 3: // Visual Enhancement
                            mWebView.eval("if (typeof window.NWCompatOpenVisualEnhancement === 'function') { window.NWCompatOpenVisualEnhancement(); } else { console.error('NWCompat Visual Enhancement is not initialized'); }");
                            break;
                        case 4: // Take Screenshot
                            d.dismiss();
                            new Handler(getMainLooper()).postDelayed(() -> ScreenshotManager.capture(this), 350);
                            return;
                        case 5: // Quit game
                            mQuitDialog.show();
                            break;
                    }
                    d.dismiss();
                })
                .create();

        mQuitDialog = new AlertDialog.Builder(this)
                .setTitle("Quit game")
                .setMessage("Are you sure you want to quit?")
                .setPositiveButton("Yes", (d, w) -> {
                    new Thread(() -> {
                        String backupError = null;
                        try {
                            SaveManager.createBackup(this, "after-session");
                        } catch (Exception e) {
                            backupError = e.getMessage();
                        }
                        final String error = backupError;
                        runOnUiThread(() -> {
                            if (error != null) {
                                Toast.makeText(this, "Exit backup failed: " + error, Toast.LENGTH_LONG).show();
                            }
                            finishAndRemoveTask();
                        });
                    }).start();
                })
                .setNegativeButton("No", (d, w) -> d.cancel())
                .create();
    }

    void showAchievementUnlocked(String achievementId) {
        OmoriAchievementCatalog.Item item = OmoriAchievementCatalog.find(achievementId);
        if (item == null || isFinishing()) return;
        runOnUiThread(() -> {
            View decor = getWindow().getDecorView();
            if (!(decor instanceof FrameLayout) || isFinishing()) return;
            FrameLayout root = (FrameLayout) decor;

            mAchievementHandler.removeCallbacksAndMessages(null);
            if (mAchievementBanner != null) {
                ViewParentRemover.remove(mAchievementBanner);
                mAchievementBanner = null;
            }

            // Compact, OMORI-inspired achievement toast. It is deliberately non-clickable
            // so gameplay touch input can continue through the banner.
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(12), dp(16), dp(12));
            card.setClickable(false);
            card.setFocusable(false);
            card.setFocusableInTouchMode(false);

            GradientDrawable background = new GradientDrawable();
            background.setColor(Color.rgb(20, 19, 27));
            background.setCornerRadius(dp(5));
            background.setStroke(dp(2), Color.rgb(226, 76, 91));
            card.setBackground(background);
            card.setElevation(dp(10));

            TextView emblem = new TextView(this);
            emblem.setText("★");
            emblem.setTextColor(Color.rgb(255, 205, 104));
            emblem.setTextSize(25);
            emblem.setGravity(Gravity.CENTER);
            emblem.setTypeface(Typeface.create("monospace", Typeface.BOLD));
            GradientDrawable emblemBackground = new GradientDrawable();
            emblemBackground.setColor(Color.rgb(54, 35, 47));
            emblemBackground.setCornerRadius(dp(3));
            emblemBackground.setStroke(dp(1), Color.rgb(255, 190, 94));
            emblem.setBackground(emblemBackground);
            LinearLayout.LayoutParams emblemParams =
                    new LinearLayout.LayoutParams(dp(48), dp(48));
            emblemParams.setMarginEnd(dp(12));
            card.addView(emblem, emblemParams);

            LinearLayout copy = new LinearLayout(this);
            copy.setOrientation(LinearLayout.VERTICAL);
            copy.setGravity(Gravity.CENTER_VERTICAL);
            card.addView(copy, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView eyebrow = new TextView(this);
            eyebrow.setText("ACHIEVEMENT UNLOCKED");
            eyebrow.setTextColor(Color.rgb(255, 190, 75));
            eyebrow.setTextSize(9);
            eyebrow.setLetterSpacing(0.12f);
            eyebrow.setTypeface(Typeface.create("monospace", Typeface.BOLD));
            eyebrow.setIncludeFontPadding(false);
            copy.addView(eyebrow);

            TextView title = new TextView(this);
            title.setText(item.name);
            title.setTextColor(Color.rgb(255, 250, 244));
            title.setTextSize(15);
            title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            title.setIncludeFontPadding(false);
            title.setPadding(0, dp(5), 0, 0);
            copy.addView(title);

            TextView description = new TextView(this);
            description.setText(item.description);
            description.setTextColor(Color.rgb(190, 190, 199));
            description.setTextSize(11);
            description.setIncludeFontPadding(false);
            description.setPadding(0, dp(4), 0, 0);
            copy.addView(description);

            int screenWidth = root.getWidth();
            if (screenWidth <= 0) {
                screenWidth = getResources().getDisplayMetrics().widthPixels;
            }
            int safeLeft = dp(16);
            int safeRight = dp(16);
            int safeTop = dp(18);

            // Keep the toast clear of landscape display cutouts/notches.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                WindowInsets insets = root.getRootWindowInsets();
                if (insets != null && insets.getDisplayCutout() != null) {
                    android.view.DisplayCutout cutout = insets.getDisplayCutout();
                    safeLeft = Math.max(safeLeft, cutout.getSafeInsetLeft() + dp(12));
                    safeRight = Math.max(safeRight, cutout.getSafeInsetRight() + dp(12));
                    safeTop = Math.max(safeTop, cutout.getSafeInsetTop() + dp(12));
                }
            }

            int availableWidth = Math.max(dp(220), screenWidth - safeLeft - safeRight);
            int cardWidth = Math.min(availableWidth, dp(560));
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    cardWidth, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            params.setMargins(safeLeft, safeTop, safeRight, 0);
            root.addView(card, params);

            card.setAlpha(0f);
            card.setTranslationY(-dp(16));
            card.animate().alpha(1f).translationY(0f).setDuration(240).start();
            mAchievementBanner = card;

            mAchievementHandler.postAtTime(() -> {
                if (mAchievementBanner != card) return;
                card.animate().alpha(0f).translationY(-dp(10)).setDuration(260)
                        .withEndAction(() -> {
                            if (card.getParent() == root) root.removeView(card);
                            if (mAchievementBanner == card) mAchievementBanner = null;
                        }).start();
            }, card, SystemClock.uptimeMillis() + 4200);
        });
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class ViewParentRemover {
        static void remove(View view) {
            android.view.ViewParent parent = view.getParent();
            if (parent instanceof ViewGroup) ((ViewGroup) parent).removeView(view);
        }
    }

    @Override
    protected void onDestroy() {
        if (mSessionStartedAt != 0L) {
            mAccumulatedSessionMs += System.currentTimeMillis() - mSessionStartedAt;
            mSessionStartedAt = 0L;
        }
        AchievementManager.sessionEnded(this, mAccumulatedSessionMs);
        mAchievementHandler.removeCallbacksAndMessages(null);
        if (mAchievementBanner != null) {
            ViewParentRemover.remove(mAchievementBanner);
            mAchievementBanner = null;
        }
        if (mMenuDialog != null && mMenuDialog.isShowing()) mMenuDialog.dismiss();
        if (mQuitDialog != null && mQuitDialog.isShowing()) mQuitDialog.dismiss();

        if (mWebView != null) {
            OmoWebView webView = mWebView;
            mWebView = null;
            try {
                android.view.ViewParent parent = webView.getParent();
                if (parent instanceof ViewGroup) ((ViewGroup) parent).removeView(webView);
                webView.stopLoading();
                webView.removeJavascriptInterface(NwCompat.INTERFACE);
                webView.removeJavascriptInterface("omoriAchievements");
                webView.setWebChromeClient(null);
                webView.setWebViewClient(null);
                webView.destroy();
            } catch (Exception e) {
                Debug.i().log(android.util.Log.ERROR, "WebView cleanup failed: %s", e.toString());
            }
        }

        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mSessionStartedAt == 0L) mSessionStartedAt = System.currentTimeMillis();
        GameCompatibility.hideSystemBars(this);
        GameCompatibility.resumeGame(mWebView);
    }

    @Override
    protected void onPause() {
        GameCompatibility.pauseGame(mWebView);
        if (mSessionStartedAt != 0L) {
            mAccumulatedSessionMs += System.currentTimeMillis() - mSessionStartedAt;
            mSessionStartedAt = 0L;
        }
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) GameCompatibility.hideSystemBars(this);
    }

    @Override
    public void onBackPressed() {
        mMenuDialog.show();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.isFromSource(SOURCE_GAMEPAD)) {
            int keyCode = event.getKeyCode();
            if (keyCode == KeyEvent.KEYCODE_BUTTON_MODE) {
                if (event.getAction() == KeyEvent.ACTION_UP) {
                    onBackPressed();
                }
            } else {
                mWebView.dispatchKeyEvent(event);
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (event.isFromSource(SOURCE_JOYSTICK)) {
            mWebView.dispatchGenericMotionEvent(event);
            return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }
}
