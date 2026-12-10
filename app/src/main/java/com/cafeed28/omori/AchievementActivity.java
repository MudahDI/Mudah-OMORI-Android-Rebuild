package com.cafeed28.omori;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

public class AchievementActivity extends Activity {
    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xFFF2EFE6);
        getWindow().setNavigationBarColor(0xFFF2EFE6);
        getWindow().getDecorView().setSystemUiVisibility(0x00002000 | 0x00000010);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(18), dp(20), dp(24));
        page.setBackgroundColor(0xFFF2EFE6);

        TextView eyebrow = text("LOCAL COLLECTION", 11, 0xFFD95C59, true);
        eyebrow.setLetterSpacing(0.12f);
        page.addView(eyebrow);
        TextView title = text("Achievements", 28, 0xFF20232B, true);
        title.setPadding(0, dp(5), 0, dp(3));
        page.addView(title);
        page.addView(text("Progress is stored only on this device.", 13, 0xFF666A73, false));

        long playtime = AchievementManager.getPlaytime(this);
        int sessions = AchievementManager.getSessions(this);
        long minutes = playtime / 60000L;
        LinearLayout stats = new LinearLayout(this);
        stats.setPadding(dp(14), dp(12), dp(14), dp(12));
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setBackgroundColor(0xFF20232B);
        LinearLayout.LayoutParams statsParams = new LinearLayout.LayoutParams(-1, -2);
        statsParams.setMargins(0, dp(18), 0, dp(18));
        page.addView(stats, statsParams);
        stats.addView(stat("PLAY TIME", minutes + " min"));
        stats.addView(stat("SESSIONS", String.valueOf(sessions)));

        addAchievement(page, "FIRST STEPS", "Launch the game for the first time.", "first_steps");
        addAchievement(page, "REGULAR", "Start five game sessions.", "regular");
        addAchievement(page, "LONG JOURNEY", "Accumulate 30 minutes of play time.", "long_journey");
        addAchievement(page, "DEDICATED", "Accumulate three hours of play time.", "dedicated");
        addAchievement(page, "PHOTOGRAPHER", "Save your first in-game screenshot.", "photographer");
        addAchievement(page, "MEMORY KEEPER", "Create your first save backup.", "memory_keeper");

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(page);
        setContentView(scroll);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private LinearLayout stat(String label, String value) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setPadding(dp(4), 0, dp(16), 0);
        TextView heading = text(label, 10, 0xFFE8A6A6, true);
        TextView number = text(value, 19, 0xFFF4F0E8, true);
        number.setPadding(0, dp(4), 0, 0);
        item.addView(heading);
        item.addView(number);
        return item;
    }

    private void addAchievement(LinearLayout parent, String name, String description, String id) {
        boolean unlocked = AchievementManager.isUnlocked(this, id);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15), dp(13), dp(15), dp(13));
        card.setBackgroundColor(0xFFFFFEFA);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(9));
        parent.addView(card, params);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text(name, 14, unlocked ? 0xFF20232B : 0xFF85858A, true);
        row.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView state = text(unlocked ? "UNLOCKED" : "LOCKED", 10, unlocked ? 0xFFD95C59 : 0xFF99999D, true);
        row.addView(state);
        card.addView(row);
        TextView detail = text(description, 12, 0xFF666A73, false);
        detail.setPadding(0, dp(5), 0, 0);
        card.addView(detail);
        if (unlocked) {
            long at = AchievementManager.getUnlockedAt(this, id);
            TextView date = text(at > 0 ? "Unlocked · " + DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault()).format(new Date(at)) : "Unlocked", 10, 0xFF9A7774, false);
            date.setPadding(0, dp(6), 0, 0);
            card.addView(date);
        }
    }
}
