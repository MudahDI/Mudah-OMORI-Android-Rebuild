package com.cafeed28.omori;

import static android.view.InputDevice.SOURCE_GAMEPAD;
import static android.view.InputDevice.SOURCE_JOYSTICK;

import android.app.Activity;
import android.app.Dialog;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

public class GameActivity extends Activity {
    private OmoWebView mWebView;
    private Dialog mMenuDialog;
    private Dialog mQuitDialog;
    private long mSessionStartedAt;
    private long mAccumulatedSessionMs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mSessionStartedAt = System.currentTimeMillis();
        AchievementManager.sessionStarted(this);
        GameCompatibility.configureWindow(this);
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

    @Override
    protected void onDestroy() {
        if (mSessionStartedAt != 0L) {
            mAccumulatedSessionMs += System.currentTimeMillis() - mSessionStartedAt;
            AchievementManager.sessionEnded(this, mAccumulatedSessionMs);
            mSessionStartedAt = 0L;
        }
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