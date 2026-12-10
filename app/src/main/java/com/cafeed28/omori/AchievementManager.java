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
        SharedPreferences p = prefs(context);
        if (!p.getBoolean(id, false)) {
            p.edit().putBoolean(id, true).putLong(id + "_at", System.currentTimeMillis()).apply();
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
        int sessions = p.getInt("sessions", 0) + 1;
        p.edit().putInt("sessions", sessions).apply();
        unlock(context, "first_steps");
        if (sessions >= 5) unlock(context, "regular");
    }

    public static void sessionEnded(Context context, long durationMs) {
        SharedPreferences p = prefs(context);
        long total = p.getLong("playtime_ms", 0L) + Math.max(0L, durationMs);
        p.edit().putLong("playtime_ms", total).apply();
        if (total >= 30L * 60L * 1000L) unlock(context, "long_journey");
        if (total >= 3L * 60L * 60L * 1000L) unlock(context, "dedicated");
    }

    public static long getPlaytime(Context context) {
        return prefs(context).getLong("playtime_ms", 0L);
    }

    public static int getSessions(Context context) {
        return prefs(context).getInt("sessions", 0);
    }
}
