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

            // NWCompat achievement keys are not identical to the local catalogue IDs.
            // Match normalized display names first, then use explicit aliases for entries
            // whose NWCompat wording differs from the local catalogue title.
            java.util.Map<String, String> aliases = new java.util.HashMap<>();
            aliases.put("GOOD_DOG_2", "neutral_good_dog_question");
            aliases.put("SWEETHEART_I_MEAN_TOFU", "neutral_tofu");
            aliases.put("THANK_YOU", "neutral_rococo");
            aliases.put("A_BIT_LESS_LONELY", "omori_gator_statues");
            aliases.put("TAKE_ME_TO_THE_RIVER", "omori_fish_song");
            aliases.put("WELCOME_HOME", "omori_castle");
            aliases.put("I_LL_CHERISH_YOU_ALL_FOREVER", "omori_flower_crown");
            aliases.put("ANYTIME_IS_A_GOOD_TIME_FOR_A_PICNIC", "omori_picnics");
            aliases.put("WE_LL_ALWAYS_BE_THERE_FOR_YOU_OMORI", "omori_mirrors");
            aliases.put("THE_VIEW_IS_PRETTY_NICE", "omori_telescopes");
            aliases.put("POWER_OF_FRIENDSHIP", "neutral_friendship");
            aliases.put("YOU_THINK_YOU_RE_CLEVER_HUH", "neutral_clever");
            aliases.put("GOOD_BOY", "omori_good_boy");
            aliases.put("ONE_MORE_DAY", "sunny_good_ending");
            aliases.put("CLOSE_YOUR_EYES", "sunny_bad_ending");
            aliases.put("THERE_IS_SOMETHING_BEHIND_YOU", "neutral_other_ending");
            aliases.put("GOOD_DOG", "neutral_good_dog");
            aliases.put("MINTY_FRESH", "neutral_minty_fresh");
            aliases.put("IT_IS_ALL_A_DREAM", "neutral_all");
            aliases.put("WHEN_SHE_WAS_HERE", "sunny_mari_flowers");
            aliases.put("FOES_FILED", "omori_foes_filed");
            aliases.put("THE_BRIGHTEST_STARS", "omori_brightest_stars");
            aliases.put("THE_FIRST_LAW", "neutral_roboheart");
            aliases.put("INHUMAN", "omori_mutantheart");
            aliases.put("MINOR_IMPERFECTION", "omori_perfectheart");
            aliases.put("SERIOUSLY_YOU_RE_THE_COOLEST", "omori_boss_rush");
            aliases.put("REPRESSED", "omori_repressed");
            aliases.put("UP_HIGH", "sunny_high_five");
            aliases.put("DOWN_LOW", "sunny_down_low");
            aliases.put("TOO_SLOW", "sunny_too_slow");
            aliases.put("I_LL_JUST_TAKE_THAT", "sunny_twenty");
            aliases.put("IT_IS_HONEST_WORK", "sunny_jobs");
            aliases.put("THAT_CANT_BE_GOOD_FOR_BUSINESS", "sunny_quit_job");
            aliases.put("MATH_WHIZ", "sunny_math");
            aliases.put("GRAMMAR_WHIZ", "sunny_grammar");
            aliases.put("TUMMY_FULL_OF_FISH", "sunny_cat");
            aliases.put("NERD", "sunny_nerd");
            aliases.put("THE_ART_OF_SELF_DEFENSE", "sunny_self_defense");
            aliases.put("BEES", "sunny_bees");
            aliases.put("MUSIC_CONNOISSEUR_OF_SORTS", "sunny_music");
            aliases.put("THE_VERY_BEST", "sunny_pet_rock");
            aliases.put("REDUCE_REUSE_AND_RECYCLE", "sunny_recyclepath");
            aliases.put("UNIVERSALLY_LOVED", "sunny_loved");
            aliases.put("RIP", "neutral_rip");
            aliases.put("SO_MAJESTIC_SO_BEAUTIFUL", "neutral_butt_certificate");
            aliases.put("WHAT_IS_THE_BIG_IDEA", "neutral_big_idea");
            aliases.put("XD", "neutral_lol_sword");
            aliases.put("AINT_NOBODY_HERE_BUT_US_CHICKENS", "neutral_chicken");
            aliases.put("THE_CURRENCY_OF_THE_FUTURE", "neutral_currency");
            aliases.put("GOOD_DOG_2", "neutral_good_dog_question");

            int imported = 0;
            java.util.Map<String, String> normalizedCatalog = new java.util.HashMap<>();
            for (OmoriAchievementCatalog.Item item : OmoriAchievementCatalog.all()) {
                normalizedCatalog.put(normalizeAchievementKey(item.name), item.id);
                String shortId = item.id.substring(item.id.indexOf('_') + 1);
                normalizedCatalog.put(normalizeAchievementKey(shortId), item.id);
            }

            java.util.Iterator<String> keys = flags.keys();
            SharedPreferences p = prefs(context);
            SharedPreferences.Editor edit = p.edit();
            long unlockedAt = System.currentTimeMillis();
            while (keys.hasNext()) {
                String externalKey = keys.next();
                if (!flags.optBoolean(externalKey, false)) continue;

                String localId = aliases.get(externalKey);
                if (localId == null) {
                    localId = normalizedCatalog.get(normalizeAchievementKey(externalKey));
                }
                if (localId == null || OmoriAchievementCatalog.find(localId) == null) continue;
                if (p.getBoolean(localId, false)) continue;

                edit.putBoolean(localId, true).putLong(localId + "_at", unlockedAt);
                imported++;
            }
            if (imported > 0) edit.commit();
            if (BuildConfig.DEBUG) Debug.i().log(android.util.Log.DEBUG,
                    "nwcompat achievement sync: imported %d flags from %s", imported, config.getAbsolutePath());
            return imported;
        } catch (Exception e) {
            if (BuildConfig.DEBUG) Debug.i().log(android.util.Log.WARN,
                    "nwcompat achievement sync failed: %s", e.toString());
            return 0;
        }
    }

    private static String normalizeAchievementKey(String value) {
        if (value == null) return "";
        return value.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "");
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