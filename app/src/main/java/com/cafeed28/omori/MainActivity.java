package com.cafeed28.omori;

import android.content.Intent;
import android.content.res.Configuration;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.util.Log;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.preference.PreferenceManager;

import java.io.IOException;


public class MainActivity extends AppCompatActivity {
    private final SharedPreferences.OnSharedPreferenceChangeListener themeListener =
            (preferences, key) -> {
                if ("appearance_mode".equals(key)) {
                    applyTheme(preferences.getString(key, "system"));
                }
            };

    private static void applyTheme(String mode) {
        if ("light".equals(mode)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else if ("dark".equals(mode)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(this);
        applyTheme(preferences.getString("appearance_mode", "system"));

        super.onCreate(savedInstanceState);

        // Several settings and WebView callbacks write through Debug.i().
        // Initialize it before the settings fragment can launch the folder picker.
        try {
            new Debug(getFilesDir().getAbsolutePath());
        } catch (IOException e) {
            Log.e("omori", "Failed to initialize application logger", e);
            Toast.makeText(this, "Fatal error: failed to initialize logging", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        preferences.registerOnSharedPreferenceChangeListener(themeListener);
        setContentView(R.layout.activity_main);
        boolean darkTheme = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        getWindow().getDecorView().setSystemUiVisibility(darkTheme ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        Button playButton = findViewById(R.id.button_play);
        View headerPanel = findViewById(R.id.header_panel);

        ViewCompat.setOnApplyWindowInsetsListener(playButton, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.mandatorySystemGestures());
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            mlp.bottomMargin = Math.max(insets.bottom, Math.round(12 * getResources().getDisplayMetrics().density));
            v.setLayoutParams(mlp);
            return WindowInsetsCompat.CONSUMED;
        });

        ViewCompat.setOnApplyWindowInsetsListener(headerPanel, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            mlp.topMargin = insets.top + Math.round(12 * getResources().getDisplayMetrics().density);
            v.setLayoutParams(mlp);
            return WindowInsetsCompat.CONSUMED;
        });

        var fragment = new SettingsFragment();
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.frame_preferences, fragment)
                .commit();

        fragment.setOnPreferencesUpdateListener((ignoredPreferences) -> playButton.setEnabled(true));

        playButton.setEnabled(true);
        playButton.setOnClickListener(v -> {
            if (!fragment.canPlay(this, PreferenceManager.getDefaultSharedPreferences(this))) {
                fragment.showPlayRequirements();
                return;
            }
            playButton.setEnabled(false);
            new Thread(() -> {
                String backupError = null;
                try {
                    SaveManager.createBackup(this, "before-session");
                } catch (Exception e) {
                    backupError = e.getMessage();
                }
                final String error = backupError;
                runOnUiThread(() -> {
                    if (error != null) {
                        Toast.makeText(this, "Automatic backup failed: " + error, Toast.LENGTH_LONG).show();
                    }
                    startActivity(new Intent(this, GameActivity.class));
                    finish();
                });
            }).start();
        });
    }

    @Override
    protected void onDestroy() {
        PreferenceManager.getDefaultSharedPreferences(this).unregisterOnSharedPreferenceChangeListener(themeListener);
        super.onDestroy();
    }
}