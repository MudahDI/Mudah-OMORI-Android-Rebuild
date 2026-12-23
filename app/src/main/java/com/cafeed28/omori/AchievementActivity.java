package com.cafeed28.omori;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class AchievementActivity extends Activity {
    private static final String[] CATEGORIES = {"All", "Story", "Neutral", "Sunny Route", "Omori Route"};
    private LinearLayout list;
    private TextView progress;
    private EditText search;
    private String selectedCategory = "All";
    private boolean showDescriptions = false;
    private View initialFocus;

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private boolean isDarkTheme() {
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(getColor(R.color.app_background));
        getWindow().setNavigationBarColor(getColor(R.color.app_background));
        getWindow().getDecorView().setSystemUiVisibility(isDarkTheme() ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(14), dp(16), dp(14));
        page.setBackgroundColor(getColor(R.color.app_background));

        TextView eyebrow = text("LOCAL COLLECTION", 10, getColor(R.color.app_accent), true);
        eyebrow.setLetterSpacing(0.12f);
        page.addView(eyebrow);
        TextView title = text("OMORI Achievements", 25, getColor(R.color.app_text_primary), true);
        title.setPadding(0, dp(3), 0, dp(2));
        page.addView(title);
        progress = text("", 13, getColor(R.color.app_text_secondary), true);
        progress.setPadding(0, 0, 0, dp(10));
        page.addView(progress);

        search = new EditText(this);
        search.setSingleLine(true);
        search.setTextSize(14);
        search.setHint("Search achievements...");
        search.setPadding(dp(12), dp(7), dp(12), dp(7));
        search.setBackgroundResource(R.drawable.bg_settings_panel);
        page.addView(search, new LinearLayout.LayoutParams(-1, dp(44)));

        CheckBox spoilers = new CheckBox(this);
        spoilers.setText("Show descriptions (may contain spoilers)");
        spoilers.setTextSize(12);
        spoilers.setTextColor(getColor(R.color.app_text_secondary));
        spoilers.setButtonTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.app_accent)));
        spoilers.setChecked(false);
        spoilers.setOnCheckedChangeListener((button, checked) -> {
            showDescriptions = checked;
            renderList();
        });
        page.addView(spoilers);

        HorizontalScrollView categoriesScroll = new HorizontalScrollView(this);
        categoriesScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout categories = new LinearLayout(this);
        categories.setOrientation(LinearLayout.HORIZONTAL);
        for (String category : CATEGORIES) {
            Button chip = new Button(this);
            chip.setText(category);
            chip.setFocusable(true);
            chip.setFocusableInTouchMode(false);
            chip.setBackgroundResource(android.R.drawable.btn_default);
            if (initialFocus == null) initialFocus = chip;
            chip.setTextSize(11);
            chip.setAllCaps(false);
            chip.setMinHeight(dp(38));
            chip.setPadding(dp(10), 0, dp(10), 0);
            chip.setOnClickListener(v -> {
                selectedCategory = category;
                renderList();
                for (int i = 0; i < categories.getChildCount(); i++) {
                    Button button = (Button) categories.getChildAt(i);
                    button.setAlpha(button.getText().toString().equals(selectedCategory) ? 1f : 0.65f);
                }
            });
            chip.setAlpha(category.equals(selectedCategory) ? 1f : 0.65f);
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(-2, dp(38));
            chipParams.setMargins(0, 0, dp(6), 0);
            categories.addView(chip, chipParams);
        }
        categoriesScroll.addView(categories);
        page.addView(categoriesScroll);

        if (BuildConfig.DEBUG) addDebugPanel(page);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(10), 0, dp(12));
        scroll.addView(list);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(page);

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderList(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        renderList();
        if (initialFocus != null) initialFocus.requestFocus();
    }

    @Override protected void onResume() { super.onResume(); AchievementManager.syncFromNwCompat(this); if (list != null) renderList(); }


    /** Debug-only tools; this panel is not present in release builds. */
    private void addDebugPanel(LinearLayout page) {
        TextView label = text("DEBUG ACHIEVEMENTS", 10, getColor(R.color.app_accent), true);
        label.setPadding(0, dp(8), 0, dp(4));
        page.addView(label);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        page.addView(actions);

        Button testToast = new Button(this);
        testToast.setText("Test Toast");
        testToast.setAllCaps(false);
        testToast.setOnClickListener(v ->
                android.widget.Toast.makeText(this, "Achievement toast test", android.widget.Toast.LENGTH_SHORT).show());
        actions.addView(testToast, new LinearLayout.LayoutParams(0, dp(44), 1f));

        Button unlockOne = new Button(this);
        unlockOne.setText("Unlock per Item");
        unlockOne.setAllCaps(false);
        unlockOne.setOnClickListener(v -> {
            List<OmoriAchievementCatalog.Item> items = OmoriAchievementCatalog.all();
            String[] names = new String[items.size()];
            for (int i = 0; i < items.size(); i++) names[i] = items.get(i).id + " — " + items.get(i).name;
            new android.app.AlertDialog.Builder(this).setTitle("Unlock achievement")
                    .setItems(names, (dialog, which) -> {
                        OmoriAchievementCatalog.Item item = items.get(which);
                        boolean changed = AchievementManager.unlock(this, item.id);
                        android.widget.Toast.makeText(this, changed ? "Unlocked: " + item.name : "Already unlocked",
                                android.widget.Toast.LENGTH_SHORT).show();
                        renderList();
                    }).show();
        });
        actions.addView(unlockOne, new LinearLayout.LayoutParams(0, dp(44), 1f));

        LinearLayout bulk = new LinearLayout(this);
        bulk.setOrientation(LinearLayout.HORIZONTAL);
        page.addView(bulk);

        Button unlockAll = new Button(this);
        unlockAll.setText("Unlock All");
        unlockAll.setAllCaps(false);
        unlockAll.setOnClickListener(v -> {
            for (OmoriAchievementCatalog.Item item : OmoriAchievementCatalog.all()) {
                AchievementManager.setUnlocked(this, item.id, true);
            }
            renderList();
        });
        bulk.addView(unlockAll, new LinearLayout.LayoutParams(0, dp(44), 1f));

        Button resetAll = new Button(this);
        resetAll.setText("Reset All");
        resetAll.setAllCaps(false);
        resetAll.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                .setTitle("Reset achievements?")
                .setMessage("This clears local achievement unlocks and progress only.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reset", (dialog, which) -> {
                    AchievementManager.resetAll(this);
                    renderList();
                }).show());
        bulk.addView(resetAll, new LinearLayout.LayoutParams(0, dp(44), 1f));
    }

    @Override
    public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        int code = event.getKeyCode();
        if (event.getAction() == android.view.KeyEvent.ACTION_UP
                && (code == android.view.KeyEvent.KEYCODE_ESCAPE
                || code == android.view.KeyEvent.KEYCODE_BACK
                || code == android.view.KeyEvent.KEYCODE_BUTTON_B)) {
            finish();
            return true;
        }
        if (event.isFromSource(android.view.InputDevice.SOURCE_GAMEPAD)
                && code == android.view.KeyEvent.KEYCODE_BUTTON_A) {
            android.view.KeyEvent mapped = new android.view.KeyEvent(event.getDownTime(),
                    event.getEventTime(), event.getAction(),
                    android.view.KeyEvent.KEYCODE_DPAD_CENTER, event.getRepeatCount(),
                    event.getMetaState(), event.getDeviceId(), event.getScanCode(),
                    event.getFlags(), event.getSource());
            return super.dispatchKeyEvent(mapped);
        }
        return super.dispatchKeyEvent(event);
    }

    private void renderList() {
        if (list == null) return;
        list.removeAllViews();
        int unlocked = AchievementManager.getUnlockedCount(this);
        progress.setText(unlocked + " / " + OmoriAchievementCatalog.size() + " completed  ·  "
                + Math.round(unlocked * 100f / OmoriAchievementCatalog.size()) + "%");

        String query = search == null ? "" : search.getText().toString().trim().toLowerCase(Locale.ROOT);
        List<OmoriAchievementCatalog.Item> visible = new ArrayList<>();
        for (OmoriAchievementCatalog.Item item : OmoriAchievementCatalog.all()) {
            if (!"All".equals(selectedCategory) && !selectedCategory.equals(item.category)) continue;
            if (!query.isEmpty() && !item.name.toLowerCase(Locale.ROOT).contains(query)
                    && !item.description.toLowerCase(Locale.ROOT).contains(query)) continue;
            visible.add(item);
        }
        if (visible.isEmpty()) {
            TextView empty = text("No matching achievements.", 13, getColor(R.color.app_text_secondary), false);
            empty.setGravity(Gravity.CENTER);
            list.addView(empty, new LinearLayout.LayoutParams(-1, dp(100)));
        } else {
            String previousCategory = "";
            for (OmoriAchievementCatalog.Item item : visible) {
                if ("All".equals(selectedCategory) && !previousCategory.equals(item.category)) {
                    TextView section = text(item.category.toUpperCase(Locale.ROOT), 11,
                            getColor(R.color.app_accent), true);
                    section.setLetterSpacing(0.1f);
                    section.setPadding(0, dp(10), 0, dp(7));
                    list.addView(section);
                    previousCategory = item.category;
                }
                addAchievement(item);
            }
        }
    }

    private void addAchievement(OmoriAchievementCatalog.Item item) {
        boolean unlocked = AchievementManager.isUnlocked(this, item.id);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(13), dp(11), dp(13), dp(11));
        card.setBackgroundResource(R.drawable.bg_collection_card);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(7));
        list.addView(card, params);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        String visibleName = item.hidden && !unlocked ? "Hidden achievement" : item.name;
        TextView name = text(visibleName, 13,
                getColor(unlocked ? R.color.app_text_primary : R.color.app_text_secondary), true);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));

        TextView status = text(unlocked ? "UNLOCKED" : "LOCKED", 9,
                getColor(unlocked ? R.color.app_accent : R.color.app_text_secondary), true);
        status.setLetterSpacing(0.08f);
        row.addView(status);
        card.addView(row);

        if (showDescriptions && (!item.hidden || unlocked)) {
            TextView description = text(item.description, 12,
                    getColor(R.color.app_text_secondary), false);
            description.setPadding(0, dp(6), 0, 0);
            card.addView(description);
        } else if (!unlocked) {
            TextView hidden = text(item.hidden ? "Details hidden until unlocked." : "Description hidden to avoid spoilers.", 10,
                    getColor(R.color.app_text_secondary), false);
            hidden.setPadding(0, dp(5), 0, 0);
            card.addView(hidden);
        }

        if ("neutral_bunny_exterminator".equals(item.id)
                || "neutral_squizzard".equals(item.id)) {
            String key = "neutral_bunny_exterminator".equals(item.id) ? "bunny_kills" : "squizzard_kills";
            int current = Math.min(100, AchievementManager.getProgress(this, key));
            TextView meter = text("Progress · " + current + " / 100", 10,
                    getColor(R.color.app_text_secondary), true);
            meter.setPadding(0, dp(5), 0, 0);
            card.addView(meter);
        }

        if (unlocked) {
            long at = AchievementManager.getUnlockedAt(this, item.id);
            String date = at > 0 ? DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault())
                    .format(new Date(at)) : "Unlocked";
            TextView stamp = text("Completed · " + date, 10,
                    getColor(R.color.app_text_secondary), false);
            stamp.setPadding(0, dp(5), 0, 0);
            card.addView(stamp);
        }
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }
}