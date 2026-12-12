package com.cafeed28.omori;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;

public final class AchievementManager {
    private static final String PREFS = "local_achievements";
    private AchievementManager() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Returns true only for the first unlock, so notifications cannot repeat. */
    public static boolean unlock(Context context, String id) {
        if (id == null || OmoriAchievementCatalog.find(id) == null) return false;
        SharedPreferences p = prefs(context);
        if (p.getBoolean(id, false)) return false;
        boolean saved = p.edit().putBoolean(id, true)
                .putLong(id + "_at", System.currentTimeMillis()).commit();
        return saved && p.getBoolean(id, false);
    }

    public static void setUnlocked(Context context, String id, boolean unlocked) {
        SharedPreferences p = prefs(context);
        boolean previous = p.getBoolean(id, false);
        SharedPreferences.Editor edit = p.edit().putBoolean(id, unlocked);
        if (unlocked && !previous) edit.putLong(id + "_at", System.currentTimeMillis());
        if (!unlocked) edit.remove(id + "_at");
        edit.apply();
    }

    /**
     * Imports confirmed game-side achievement flags from the selected game's nwcompat.json.
     * Game flags are additive: a missing/false external flag never relocks a local achievement.
     */
    public static int syncFromNwCompat(Context context) {
        try {
            OmoApplication app = (OmoApplication) context.getApplicationContext();
            String directory = app.getPreferences().getString(
                    context.getString(R.string.preference_directory), null);
            if (directory == null || directory.trim().isEmpty()) return 0;

            // Game directory preference points at the folder containing index.html.
            // NWCompat persists its configuration in www/save on this Android build.
            // Also support installations where the selected folder itself is www.
            File selected = new File(directory);
            File[] candidates = new File[] {
                    new File(selected, "www/save/nwcompat.json"),
                    new File(selected, "save/nwcompat.json"),
                    new File(selected, "nwcompat.json"),
                    new File(selected, "www/nwcompat.json")
            };
            File config = null;
            for (File candidate : candidates) {
                if (candidate.isFile() && candidate.canRead()) {
                    config = candidate;
                    break;
                }
            }
            if (config == null) {
                if (BuildConfig.DEBUG) Debug.i().log(android.util.Log.WARN,
                        "nwcompat achievement sync: nwcompat.json not found under %s", directory);
                return 0;
            }

            StringBuilder json = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    new FileInputStream(config), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) json.append(line);
            }

            JSONObject root = new JSONObject(json.toString());
            JSONObject flags = root.optJSONObject("achievements");
            if (flags == null) return 0;

            int imported = 0;
            if (flags.optBoolean("YOU_THINK_YOU_RE_CLEVER_HUH", false)
                    && !isUnlocked(context, "neutral_clever")) {
                SharedPreferences p = prefs(context);
                boolean saved = p.edit().putBoolean("neutral_clever", true)
                        .putLong("neutral_clever_at", System.currentTimeMillis()).commit();
                if (saved && p.getBoolean("neutral_clever", false)) imported++;
            }
            return imported;
        } catch (Exception e) {
            if (BuildConfig.DEBUG) Debug.i().log(android.util.Log.WARN,
                    "nwcompat achievement sync failed: %s", e.toString());
            return 0;
        }
    }

    public static boolean isUnlocked(Context context, String id) {
        return prefs(context).getBoolean(id, false);
    }

    public static long getUnlockedAt(Context context, String id) {
        return prefs(context).getLong(id + "_at", 0L);
    }

    public static void sessionStarted(Context context) {
        SharedPreferences p = prefs(context);
        p.edit().putInt("sessions", p.getInt("sessions", 0) + 1).apply();
    }

    public static void sessionEnded(Context context, long durationMs) {
        SharedPreferences p = prefs(context);
        long total = p.getLong("playtime_ms", 0L) + Math.max(0L, durationMs);
        p.edit().putLong("playtime_ms", total).apply();
    }

    public static int addProgress(Context context, String key, int amount) {
        if (key == null || key.isEmpty() || amount <= 0) return 0;
        SharedPreferences p = prefs(context);
        int total = Math.max(0, p.getInt("progress_" + key, 0)) + amount;
        p.edit().putInt("progress_" + key, total).apply();
        return total;
    }

    public static int getProgress(Context context, String key) {
        return prefs(context).getInt("progress_" + key, 0);
    }

    public static long getPlaytime(Context context) {
        return prefs(context).getLong("playtime_ms", 0L);
    }

    public static int getSessions(Context context) {
        return prefs(context).getInt("sessions", 0);
    }

    public static int getUnlockedCount(Context context) {
        int count = 0;
        for (OmoriAchievementCatalog.Item item : OmoriAchievementCatalog.all()) {
            if (isUnlocked(context, item.id)) count++;
        }
        return count;
    }
}