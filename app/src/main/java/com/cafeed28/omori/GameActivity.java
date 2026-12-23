package com.cafeed28.omori;

import static android.view.InputDevice.SOURCE_GAMEPAD;
import static android.view.InputDevice.SOURCE_JOYSTICK;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;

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
import androidx.preference.PreferenceManager;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.io.File;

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
    private boolean mOverlayOpen, mKeepGamePaused, mSelectPressed, mStartPressed, mAudioMuted;
    private boolean mAchievementActivityPending;
    private boolean mVirtualPadVisible = true;
    private View mQuickOverlayButton;
    private static final float LEFT_STICK_DEADZONE = 0.15f;
    private static final String PREF_GAMEPAD_PAD_MODE = "gamepad_virtual_pad_mode";
    private static final String PREF_GAMEPAD_SWAP_AB = "gamepad_swap_ab";
    private static final String PREF_AUDIO_MUTED = "quick_audio_muted";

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
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        mAudioMuted = prefs.getBoolean(PREF_AUDIO_MUTED, false);
        applyVirtualPadMode();
        addQuickOverlayButton();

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


    private void applyVirtualPadMode() {
        String mode = PreferenceManager.getDefaultSharedPreferences(this)
                .getString(PREF_GAMEPAD_PAD_MODE, "auto");
        setVirtualPadVisible(!"always_hide".equals(mode));
    }

    private void setVirtualPadVisible(boolean visible) {
        mVirtualPadVisible = visible;
        if (mWebView == null) return;
        String script = "(function(){var q='.pad,#virtual-gamepad,.virtual-gamepad,.virtualGamepad,[data-virtual-gamepad],.virtual-gamepad-container,#virtual-gamepad-container';"
                + "document.querySelectorAll(q).forEach(function(n){n.style.display=" + (visible ? "''" : "'none'")
                + ";n.style.pointerEvents=" + (visible ? "''" : "'none'") + ";});"
                + "window.dispatchEvent(new CustomEvent('omori-virtual-pad-visibility',{detail:{visible:" + visible + "}}));})();";
        mWebView.evaluateJavascript(script, null);
    }

    private void onPhysicalGamepadInput() {
        String mode = PreferenceManager.getDefaultSharedPreferences(this)
                .getString(PREF_GAMEPAD_PAD_MODE, "auto");
        if ("auto".equals(mode)) setVirtualPadVisible(false);
    }

    private void onTouchInput() {
        String mode = PreferenceManager.getDefaultSharedPreferences(this)
                .getString(PREF_GAMEPAD_PAD_MODE, "auto");
        if ("auto".equals(mode)) setVirtualPadVisible(true);
    }

    private void addQuickOverlayButton() {
        View decor = getWindow().getDecorView();
        if (!(decor instanceof FrameLayout)) return;
        FrameLayout root = (FrameLayout) decor;
        TextView button = new TextView(this);
        button.setText("⋯");
        button.setTextSize(23);
        button.setGravity(Gravity.CENTER);
        button.setTextColor(Color.WHITE);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(220, 20, 18, 28));
        bg.setCornerRadius(dp(24));
        bg.setStroke(dp(1), Color.rgb(224, 67, 91));
        button.setBackground(bg);
        button.setElevation(dp(8));
        button.setFocusable(true);
        button.setContentDescription("Open quick game menu");
        button.setOnClickListener(v -> openQuickOverlay());
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.BOTTOM | Gravity.END);
        lp.setMargins(0, 0, dp(18), dp(18));
        root.addView(button, lp);
        mQuickOverlayButton = button;
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.displayCutout()
                    | WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.mandatorySystemGestures());
            FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) button.getLayoutParams();
            p.setMargins(0, 0, Math.max(dp(18), safe.right + dp(12)), Math.max(dp(18), safe.bottom + dp(12)));
            button.setLayoutParams(p);
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
    }

    private void openQuickOverlay() {
        if (mOverlayOpen || isFinishing() || isDestroyed()) return;
        mOverlayOpen = true;
        mKeepGamePaused = false;
        GameCompatibility.pauseGame(mWebView);
        String[] items = {"Achievements", "Toggle Virtual Pad", "Mute / Unmute Audio", "Save Backup", "Resume"};
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Quick Menu")
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0:
                            mKeepGamePaused = true;
                            mAchievementActivityPending = true;
                            startActivity(new Intent(this, AchievementActivity.class));
                            break;
                        case 1:
                            setVirtualPadVisible(!mVirtualPadVisible);
                            break;
                        case 2:
                            mAudioMuted = !mAudioMuted;
                            PreferenceManager.getDefaultSharedPreferences(this).edit()
                                    .putBoolean(PREF_AUDIO_MUTED, mAudioMuted).apply();
                            applyGameAudioMute();
                            break;
                        case 3:
                            mKeepGamePaused = true;
                            runQuickBackup();
                            break;
                        default:
                            break;
                    }
                }).create();
        dialog.setOnDismissListener(d -> {
            mOverlayOpen = false;
            if (!mKeepGamePaused && mActivityResumed && !isFinishing() && !isDestroyed())
                GameCompatibility.resumeGame(mWebView);
        });
        dialog.show();
    }

    private void applyGameAudioMute() {
        if (mWebView == null) return;
        String js = "(function(){var m=" + mAudioMuted + ";"
                + "if(window.WebAudio&&WebAudio._masterGainNode&&WebAudio._masterGainNode.gain){"
                + "var g=WebAudio._masterGainNode.gain;if(typeof window.__omoriOriginalMasterGain==='undefined')window.__omoriOriginalMasterGain=g.value;"
                + "g.value=m?0:window.__omoriOriginalMasterGain;}"
                + "if(window.Howler&&Howler.mute)Howler.mute(m);"
                + "document.querySelectorAll('audio,video').forEach(function(e){e.muted=m;});})();";
        mWebView.evaluateJavascript(js, null);
    }

    private void showQuickBackupManager() {
        AlertDialog manager = new AlertDialog.Builder(this).setTitle("Save Backup Manager")
                .setItems(new String[]{"Backup Now", "Restore Backup"}, (d, which) -> {
                    if (which == 0) runQuickBackup();
                    else showQuickRestoreList();
                }).setNegativeButton("Close", null).create();
        manager.setOnDismissListener(d -> {
            mKeepGamePaused = false;
            if (mActivityResumed && !isFinishing() && !isDestroyed()) GameCompatibility.resumeGame(mWebView);
        });
        manager.show();
    }

    private void runQuickBackup() {
        new Thread(() -> {
            String message;
            try {
                File backup = SaveManager.createBackup(getApplicationContext(), "quick");
                message = backup == null ? "No save data found." : "Backup created: " + backup.getName();
            } catch (Exception e) { message = "Backup failed: " + e.getMessage(); }
            final String result = message;
            runOnUiThread(() -> {
                Toast.makeText(this, result, Toast.LENGTH_LONG).show();
                mKeepGamePaused = false;
                if (mActivityResumed && !isFinishing() && !isDestroyed()) GameCompatibility.resumeGame(mWebView);
            });
        }).start();
    }

    private void showQuickRestoreList() {
        List<File> backups = SaveManager.listBackups(this);
        if (backups.isEmpty()) {
            Toast.makeText(this, "No backups available.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[backups.size()];
        for (int i=0;i<backups.size();i++) {
            File file=backups.get(i);
            labels[i]=DateFormat.getDateTimeInstance().format(new Date(file.lastModified()))+" · "+file.getName();
        }
        new AlertDialog.Builder(this).setTitle("Choose backup").setItems(labels,
                (d, which) -> confirmQuickRestore(backups.get(which))).setNegativeButton("Cancel", null).show();
    }

    private void confirmQuickRestore(File backup) {
        new AlertDialog.Builder(this).setTitle("Overwrite active save?")
                .setMessage("The selected backup will replace the active OMORI save. A safety backup is created first.\n\n"+backup.getName())
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Restore", (d, which) -> new Thread(() -> {
                    String message;
                    try { SaveManager.restoreBackup(getApplicationContext(), backup); message="Backup restored. Restart the game to apply it."; }
                    catch (Exception e) { message="Restore failed: "+e.getMessage(); }
                    final String result=message;
                    runOnUiThread(() -> Toast.makeText(this,result,Toast.LENGTH_LONG).show());
                }).start()).show();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) onTouchInput();
        return super.dispatchTouchEvent(event);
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
        if (mAchievementActivityPending) {
            mAchievementActivityPending = false;
            mKeepGamePaused = false;
        }
        if (!mOverlayOpen && !mKeepGamePaused) GameCompatibility.resumeGame(mWebView);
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
        if (event.isFromSource(SOURCE_GAMEPAD) || event.isFromSource(SOURCE_JOYSTICK)) {
            onPhysicalGamepadInput();
            int keyCode = event.getKeyCode();
            if (keyCode == KeyEvent.KEYCODE_BUTTON_SELECT || keyCode == KeyEvent.KEYCODE_BUTTON_START) {
                boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
                if (down && event.getRepeatCount() == 0) {
                    if (keyCode == KeyEvent.KEYCODE_BUTTON_SELECT) mSelectPressed = true;
                    else mStartPressed = true;
                } else if (event.getAction() == KeyEvent.ACTION_UP) {
                    if (keyCode == KeyEvent.KEYCODE_BUTTON_SELECT) mSelectPressed = false;
                    else mStartPressed = false;
                }
                if (down && event.getRepeatCount() == 0 && mSelectPressed && mStartPressed) {
                    mSelectPressed = false; mStartPressed = false; openQuickOverlay(); return true;
                }
                if (mOverlayOpen) return true;
            }
            if (keyCode == KeyEvent.KEYCODE_BUTTON_MODE && event.getAction() == KeyEvent.ACTION_UP) {
                openQuickOverlay(); return true;
            }
            if (PreferenceManager.getDefaultSharedPreferences(this).getBoolean(PREF_GAMEPAD_SWAP_AB, false)) {
                if (keyCode == KeyEvent.KEYCODE_BUTTON_A || keyCode == KeyEvent.KEYCODE_BUTTON_B) {
                    int mappedCode = keyCode == KeyEvent.KEYCODE_BUTTON_A
                            ? KeyEvent.KEYCODE_BUTTON_B : KeyEvent.KEYCODE_BUTTON_A;
                    KeyEvent mapped = new KeyEvent(event.getDownTime(), event.getEventTime(),
                            event.getAction(), mappedCode, event.getRepeatCount(), event.getMetaState(),
                            event.getDeviceId(), event.getScanCode(), event.getFlags(), event.getSource());
                    return mWebView.dispatchKeyEvent(mapped);
                }
            }
            return mWebView.dispatchKeyEvent(event);
        }
        if (event.getKeyCode() == KeyEvent.KEYCODE_ESCAPE && event.getAction() == KeyEvent.ACTION_UP) {
            openQuickOverlay(); return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (event.isFromSource(SOURCE_JOYSTICK) || event.isFromSource(SOURCE_GAMEPAD)) {
            onPhysicalGamepadInput();
            MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[event.getPointerCount()];
            MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[event.getPointerCount()];
            for (int i = 0; i < event.getPointerCount(); i++) {
                properties[i] = new MotionEvent.PointerProperties();
                event.getPointerProperties(i, properties[i]);
                coords[i] = new MotionEvent.PointerCoords();
                event.getPointerCoords(i, coords[i]);
            }
            float x = event.getAxisValue(MotionEvent.AXIS_X);
            float y = event.getAxisValue(MotionEvent.AXIS_Y);
            if (Math.sqrt(x*x + y*y) < LEFT_STICK_DEADZONE) {
                for (MotionEvent.PointerCoords coord : coords) {
                    coord.setAxisValue(MotionEvent.AXIS_X, 0f);
                    coord.setAxisValue(MotionEvent.AXIS_Y, 0f);
                }
            }
            MotionEvent filtered = MotionEvent.obtain(event.getDownTime(), event.getEventTime(),
                    event.getAction(), event.getPointerCount(), properties, coords, event.getMetaState(),
                    event.getButtonState(), event.getXPrecision(), event.getYPrecision(),
                    event.getDeviceId(), event.getEdgeFlags(), event.getSource(), event.getFlags());
            mWebView.dispatchGenericMotionEvent(filtered);
            filtered.recycle();
            return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }
}