package com.cafeed28.omori;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.preference.PreferenceManager;

import java.io.IOException;

public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        try {
            new Debug(getFilesDir().getAbsolutePath());
        } catch (IOException e) {
            e.printStackTrace();
            Toast.makeText(this, "Fatal error: failed to init logging", Toast.LENGTH_LONG).show();
            finish();
        }

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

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

        fragment.setOnPreferencesUpdateListener((preferences) -> {
            // Keep PLAY interactive and explain setup requirements on tap.
            playButton.setEnabled(true);
        });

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
}