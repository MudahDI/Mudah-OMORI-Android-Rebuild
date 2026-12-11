package com.cafeed28.omori;

import static android.view.InputDevice.SOURCE_GAMEPAD;
import static android.view.InputDevice.SOURCE_JOYSTICK;

import android.app.Activity;
import android.app.Dialog;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Gravity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.os.Handler;
import android.os.Looper;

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
                        case 4: // Take screenshot
                            d.dismiss();
                            new android.os.Handler(getMainLooper()).postDelayed(() -> ScreenshotManager.capture(this), 350);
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
            if (!(decor instanceof FrameLayout)) return;
            FrameLayout root = (FrameLayout) decor;
            if (mAchievementBanner != null) {
                root.removeView(mAchievementBanner);
                mAchievementHandler.removeCallbacksAndMessages(mAchievementBanner);
            }
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(18), dp(13), dp(18), dp(13));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.rgb(17, 17, 23));
            bg.setCornerRadius(dp(10));
            bg.setStroke(dp(2), Color.rgb(255, 42, 85));
            card.setBackground(bg);
            card.setElevation(dp(12));

            TextView eyebrow = new TextView(this);
            eyebrow.setText("ACHIEVEMENT UNLOCKED");
            eyebrow.setTextColor(Color.rgb(255, 190, 75));
            eyebrow.setTextSize(10);
            eyebrow.setLetterSpacing(0.13f);
            eyebrow.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            card.addView(eyebrow);

            TextView title = new TextView(this);
            title.setText(item.name);
            title.setTextColor(Color.WHITE);
            title.setTextSize(16);
            title.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            title.setPadding(0, dp(4), 0, 0);
            card.addView(title);

            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            params.setMargins(dp(18), dp(34), dp(18), 0);
            root.addView(card, params);
            card.setAlpha(0f);
            card.setTranslationY(-dp(18));
            card.animate().alpha(1f).translationY(0f).setDuration(220).start();
            mAchievementBanner = card;
            mAchievementHandler.postAtTime(() -> {
                if (mAchievementBanner != card) return;
                card.animate().alpha(0f).translationY(-dp(12)).setDuration(250)
                        .withEndAction(() -> {
                            if (card.getParent() == root) root.removeView(card);
                            if (mAchievementBanner == card) mAchievementBanner = null;
                        }).start();
            }, card, android.os.SystemClock.uptimeMillis() + 3800);
        });
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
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
            android.view.ViewParent bannerParent = mAchievementBanner.getParent();
            if (bannerParent instanceof ViewGroup) ((ViewGroup) bannerParent).removeView(mAchievementBanner);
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