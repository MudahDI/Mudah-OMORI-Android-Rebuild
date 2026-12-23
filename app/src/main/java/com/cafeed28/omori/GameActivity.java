package com.cafeed28.omori;

import static android.view.InputDevice.SOURCE_GAMEPAD;
import static android.view.InputDevice.SOURCE_JOYSTICK;

import android.app.Activity;
import android.app.Dialog;
import android.os.Bundle;
import android.os.Build;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Gravity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AlertDialog;

public class GameActivity extends Activity {
    private OmoWebView mWebView;
    private Dialog mMenuDialog;
    private Dialog mQuitDialog;
    private long mSessionStartedAt;
    private long mAccumulatedSessionMs;
    private View mAchievementBanner;
    private boolean mActivityResumed;
    private final Handler mAchievementHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mSessionStartedAt = System.currentTimeMillis();
        AchievementManager.sessionStarted(this);
        GameCompatibility.configureWindow(this, "60");
        setContentView(R.layout.activity_game);

        mWebView = findViewById(R.id.webView);
        mWebView.setOnCloseWindowListener(this::finishAndRemoveTask);
        GameCompatibility.configureSafeArea(mWebView);

        // Draw edge-to-edge into short-edge display cutouts; do not reserve a black margin.
        mWebView.start();

        final CharSequence[] menuItems = new CharSequence[] {"Toggle FPS counter", "Toggle touch input", "Edit controls", "Take Screenshot", "Quit game"};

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
                        case 3: // Take screenshot
                            d.dismiss();
                            new android.os.Handler(getMainLooper()).postDelayed(() -> ScreenshotManager.capture(this), 350);
                            return;
                        case 4: // Quit game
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
        if (item == null) return;
        runOnUiThread(() -> {
            if (!mActivityResumed || isFinishing() || isDestroyed()) return;
            View decor = getWindow().getDecorView();
            if (!(decor instanceof FrameLayout) || isFinishing() || isDestroyed()) return;
            FrameLayout root = (FrameLayout) decor;

            mAchievementHandler.removeCallbacksAndMessages(null);
            if (mAchievementBanner != null) {
                android.view.ViewParent parent = mAchievementBanner.getParent();
                if (parent instanceof ViewGroup) ((ViewGroup) parent).removeView(mAchievementBanner);
                mAchievementBanner = null;
            }

            // Top-center achievement card: OMORI palette, readable wrapping, and no touch capture.
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(12), dp(16), dp(12));
            card.setClickable(false);
            card.setFocusable(false);
            card.setFocusableInTouchMode(false);

            GradientDrawable background = new GradientDrawable();
            background.setColor(Color.rgb(18, 17, 24));
            background.setCornerRadius(dp(5));
            background.setStroke(dp(2), Color.rgb(224, 67, 91));
            card.setBackground(background);
            card.setElevation(dp(10));

            TextView emblem = new TextView(this);
            emblem.setText("★");
            emblem.setTextColor(Color.rgb(255, 205, 112));
            emblem.setTextSize(25);
            emblem.setGravity(Gravity.CENTER);
            emblem.setTypeface(Typeface.create("monospace", Typeface.BOLD));
            GradientDrawable emblemBackground = new GradientDrawable();
            emblemBackground.setColor(Color.rgb(55, 34, 47));
            emblemBackground.setCornerRadius(dp(3));
            emblemBackground.setStroke(dp(1), Color.rgb(255, 190, 94));
            emblem.setBackground(emblemBackground);
            LinearLayout.LayoutParams emblemParams = new LinearLayout.LayoutParams(dp(48), dp(48));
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
            title.setSingleLine(false);
            copy.addView(title);

            TextView description = new TextView(this);
            description.setText(item.description);
            description.setTextColor(Color.rgb(190, 190, 199));
            description.setTextSize(11);
            description.setIncludeFontPadding(false);
            description.setPadding(0, dp(4), 0, 0);
            description.setSingleLine(false);
            copy.addView(description);

            int screenWidth = root.getWidth();
            if (screenWidth <= 0) screenWidth = getResources().getDisplayMetrics().widthPixels;
            int safeLeft = dp(16);
            int safeRight = dp(16);
            int safeTop = dp(18);
            androidx.core.view.WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(root);
            if (insets != null) {
                int types = WindowInsetsCompat.Type.displayCutout()
                        | WindowInsetsCompat.Type.systemBars()
                        | WindowInsetsCompat.Type.mandatorySystemGestures();
                Insets safe = insets.getInsets(types);
                Insets stableBars = insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.systemBars());
                safeLeft = Math.max(safeLeft, Math.max(safe.left, stableBars.left) + dp(12));
                safeRight = Math.max(safeRight, Math.max(safe.right, stableBars.right) + dp(12));
                safeTop = Math.max(safeTop, Math.max(safe.top, stableBars.top) + dp(12));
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

    @Override
    protected void onDestroy() {
        if (mSessionStartedAt != 0L) {
            mAccumulatedSessionMs += System.currentTimeMillis() - mSessionStartedAt;
            mSessionStartedAt = 0L;
        }
        AchievementManager.sessionEnded(this, mAccumulatedSessionMs);
        if (mWebView != null) {
            try {
                ViewGroup contentView = (ViewGroup) mWebView.getParent();
                contentView.removeView(mWebView);

                // causes "Renderer process crash detected (code -1)"
                // chatgpt says it is normal when we're calling destroy
                // i didn't found any proof of it in documentation or elsewhere
                mWebView.destroy();
                mWebView = null;
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        super.onDestroy();
    }

    private void hideAchievementBanner() {
        mAchievementHandler.removeCallbacksAndMessages(null);
        if (mAchievementBanner != null) {
            android.view.ViewParent parent = mAchievementBanner.getParent();
            if (parent instanceof ViewGroup) ((ViewGroup) parent).removeView(mAchievementBanner);
            mAchievementBanner = null;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        mActivityResumed = true;
        if (mSessionStartedAt == 0L) mSessionStartedAt = System.currentTimeMillis();
        GameCompatibility.hideSystemBars(this);
        GameCompatibility.resumeGame(mWebView);
    }

    @Override
    protected void onPause() {
        mActivityResumed = false;
        hideAchievementBanner();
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