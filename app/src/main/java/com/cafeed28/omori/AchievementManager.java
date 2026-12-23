package com.cafeed28.omori;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public final class AchievementManager {
    private static final String PREFS = "local_achievements";
    private AchievementManager() {}

    private static final Object STATE_LOCK = new Object();
    private static final String STATE_FILE = "omori-achievements.json";

    private static File stateFile(Context context) {
        return new File(context.getFilesDir(), STATE_FILE);
    }

    private static JSONObject readState(Context context) {
        synchronized (STATE_LOCK) {
            File file = stateFile(context);
            if (file.isFile()) {
                try {
                    byte[] bytes = Files.readAllBytes(file.toPath());
                    return new JSONObject(new String(bytes, StandardCharsets.UTF_8));
                } catch (Exception e) {
                    if (BuildConfig.DEBUG) Debug.i().log(android.util.Log.ERROR,
                            "achievement state read failed: %s", e.toString());
                }
            }

            // One-time migration from the previous SharedPreferences store.
            JSONObject migrated = new JSONObject();
            try {
                for (java.util.Map.Entry<String, ?> entry : prefs(context).getAll().entrySet()) {
                    Object value = entry.getValue();
                    if (value instanceof Boolean || value instanceof Integer
                            || value instanceof Long || value instanceof Float
                            || value instanceof String) {
                        migrated.put(entry.getKey(), value);
                    }
                }
                if (migrated.length() > 0) writeState(context, migrated);
            } catch (Exception e) {
                if (BuildConfig.DEBUG) Debug.i().log(android.util.Log.WARN,
                        "achievement migration failed: %s", e.toString());
            }
            return migrated;
        }
    }

    private static boolean writeState(Context context, JSONObject state) {
        synchronized (STATE_LOCK) {
            File target = stateFile(context);
            File temp = new File(context.getFilesDir(), STATE_FILE + ".tmp");
            try {
                byte[] bytes = state.toString().getBytes(StandardCharsets.UTF_8);
                try (java.io.FileOutputStream output = new java.io.FileOutputStream(temp)) {
                    output.write(bytes);
                    output.getFD().sync();
                }
                try {
                    Files.move(temp.toPath(), target.toPath(),
                            java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                    Files.move(temp.toPath(), target.toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                return true;
            } catch (Exception e) {
                if (BuildConfig.DEBUG) Debug.i().log(android.util.Log.ERROR,
                        "achievement state write failed: %s", e.toString());
                // Keep the previous committed file intact if the temp write fails.
                return false;
            } finally {
                if (temp.exists()) temp.delete();
            }
        }
    }

    private static java.util.Map<String, String> externalAliases() {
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
            aliases.put("SOUS_CHEF", "neutral_sous_chef");
            aliases.put("EVERYONE_IS_A_CRITIC", "neutral_critics");
            aliases.put("UNBREAD_TWINS", "neutral_unbread_twins");
        return aliases;
    }

    /** Resolves NWCompat/Steam API names and local catalogue IDs to one canonical ID. */
    public static String resolveExternalId(String externalKey) {
        if (externalKey == null || externalKey.trim().isEmpty()) return null;
        String key = externalKey.trim();
        String mapped = externalAliases().get(key);
        if (mapped != null && OmoriAchievementCatalog.find(mapped) != null) return mapped;
        String normalized = normalizeAchievementKey(key);
        for (OmoriAchievementCatalog.Item item : OmoriAchievementCatalog.all()) {
            if (normalizeAchievementKey(item.id).equals(normalized)
                    || normalizeAchievementKey(item.name).equals(normalized)) return item.id;
            String shortId = item.id.substring(item.id.indexOf('_') + 1);
            if (normalizeAchievementKey(shortId).equals(normalized)) return item.id;
        }
        return null;
    }

    private static void syncLegacyToFile(Context context) {
        synchronized (STATE_LOCK) {
            JSONObject state = readState(context);
            SharedPreferences legacy = prefs(context);
            boolean changed = false;
            for (OmoriAchievementCatalog.Item item : OmoriAchievementCatalog.all()) {
                if (legacy.getBoolean(item.id, false) && !state.optBoolean(item.id, false)) {
                    try {
                        state.put(item.id, true);
                        state.put(item.id + "_at", legacy.getLong(item.id + "_at",
                                System.currentTimeMillis()));
                        changed = true;
                    } catch (org.json.JSONException ignored) {}
                }
            }
            if (changed) writeState(context, state);
        }
    }

    public static void resetAll(Context context) {
        synchronized (STATE_LOCK) {
            JSONObject state = readState(context);
            java.util.Iterator<String> keys = state.keys();
            java.util.List<String> remove = new java.util.ArrayList<>();
            while (keys.hasNext()) {
                String key = keys.next();
                if (key.startsWith("progress_")) remove.add(key);
            }
            for (OmoriAchievementCatalog.Item item : OmoriAchievementCatalog.all()) {
                remove.add(item.id);
                remove.add(item.id + "_at");
            }
            for (String key : remove) state.remove(key);
            writeState(context, state);
            SharedPreferences.Editor edit = prefs(context).edit();
            for (String key : remove) edit.remove(key);
            edit.apply();
        }
    }


    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Returns true only for the first unlock, so notifications cannot repeat. */
    public static boolean unlock(Context context, String id) {
        if (id == null || OmoriAchievementCatalog.find(id) == null) return false;
        synchronized (STATE_LOCK) {
            JSONObject state = readState(context);
            if (state.optBoolean(id, false)) return false;
            long unlockedAt = System.currentTimeMillis();
            try {
                state.put(id, true);
                state.put(id + "_at", unlockedAt);
            } catch (org.json.JSONException e) {
                return false;
            }
            if (!writeState(context, state)) return false;
            prefs(context).edit().putBoolean(id, true).putLong(id + "_at", unlockedAt).apply();
            return true;
        }
    }

    public static void setUnlocked(Context context, String id, boolean unlocked) {
        if (id == null || OmoriAchievementCatalog.find(id) == null) return;
        synchronized (STATE_LOCK) {
            JSONObject state = readState(context);
            boolean previous = state.optBoolean(id, false);
            try {
                state.put(id, unlocked);
                if (unlocked && !previous) state.put(id + "_at", System.currentTimeMillis());
                if (!unlocked) state.remove(id + "_at");
            } catch (org.json.JSONException e) {
                return;
            }
            if (!writeState(context, state)) return;
            SharedPreferences.Editor edit = prefs(context).edit().putBoolean(id, unlocked);
            if (unlocked) edit.putLong(id + "_at", state.optLong(id + "_at", System.currentTimeMillis()));
            else edit.remove(id + "_at");
            edit.apply();
        }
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
            java.util.Map<String, String> aliases = externalAliases();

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
            if (imported > 0) {
                edit.commit();
                syncLegacyToFile(context);
            }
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
        if (id == null || OmoriAchievementCatalog.find(id) == null) return false;
        synchronized (STATE_LOCK) {
            JSONObject state = readState(context);
            return state.optBoolean(id, prefs(context).getBoolean(id, false));
        }
    }

    public static long getUnlockedAt(Context context, String id) {
        if (id == null) return 0L;
        synchronized (STATE_LOCK) {
            JSONObject state = readState(context);
            return state.optLong(id + "_at", prefs(context).getLong(id + "_at", 0L));
        }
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
        synchronized (STATE_LOCK) {
            JSONObject state = readState(context);
            int count = 0;
            for (OmoriAchievementCatalog.Item item : OmoriAchievementCatalog.all()) {
                if (state.optBoolean(item.id, prefs(context).getBoolean(item.id, false))) count++;
            }
            return count;
        }
    }
}