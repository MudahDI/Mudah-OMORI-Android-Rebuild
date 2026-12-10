package com.cafeed28.omori;

import android.content.Context;
import android.content.SharedPreferences;

public final class AchievementManager {
    private static final String PREFS = "local_achievements";
    private AchievementManager() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static void unlock(Context context, String id) {
        setUnlocked(context, id, true);
    }

    public static void setUnlocked(Context context, String id, boolean unlocked) {
        SharedPreferences p = prefs(context);
        boolean previous = p.getBoolean(id, false);
        SharedPreferences.Editor edit = p.edit().putBoolean(id, unlocked);
        if (unlocked && !previous) edit.putLong(id + "_at", System.currentTimeMillis());
        if (!unlocked) edit.remove(id + "_at");
        edit.apply();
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