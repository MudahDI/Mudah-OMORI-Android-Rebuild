package com.cafeed28.omori;

import android.webkit.JavascriptInterface;
import android.util.Log;
import org.json.JSONObject;
import java.util.Locale;

/** Narrow bridge from the local RPG Maker runtime into Android achievements. */
public final class AchievementRuntimeBridge {
    private final GameActivity activity;

    AchievementRuntimeBridge(GameActivity activity) {
        this.activity = activity;
    }

    /** Called by the verified runtime evaluator after a game condition is satisfied. */
    @JavascriptInterface
    public void unlock(String id) {
        if (id == null || id.length() > 80) return;
        String localId = AchievementManager.resolveExternalId(id);
        if (localId == null) {
            if (BuildConfig.DEBUG) Debug.i().log(Log.WARN, "unknown achievement ID from runtime: %s", id);
            return;
        }
        if (AchievementManager.unlock(activity, localId)) {
            Debug.i().log(Log.INFO, "achievement unlocked by game runtime: %s -> %s", id, localId);
            activity.showAchievementUnlocked(localId);
        }
    }

    /** Consume verified game events; debug logging is optional, unlocking is not. */
    @JavascriptInterface
    public void onEngineEvent(String type, String payload) {
        if (type == null || payload == null || type.length() > 40 || payload.length() > 2048) return;
        try {
            JSONObject data = new JSONObject(payload);
            if ("actor_name".equals(type)) {
                String name = data.optString("name", "").trim();
                int actorId = data.optInt("actorId", -1);
                if (actorId == 1 && "OMOCAT".equalsIgnoreCase(name)) {
                    unlock("neutral_clever");
                }
            } else if ("skill_use".equals(type)) {
                String skill = data.optString("name", "").trim();
                if ("release energy".equals(skill.toLowerCase(Locale.ROOT))) {
                    unlock("neutral_friendship");
                }
            } else if ("enemy_defeated".equals(type)) {
                String enemy = data.optString("name", "").trim().toLowerCase(Locale.ROOT);
                if ("bunny".equals(enemy)) {
                    if (AchievementManager.addProgress(activity, "bunny_kills", 1) >= 100) {
                        unlock("neutral_bunny_exterminator");
                    }
                } else if ("squizzard".equals(enemy)) {
                    if (AchievementManager.addProgress(activity, "squizzard_kills", 1) >= 100) {
                        unlock("neutral_squizzard");
                    }
                }
            }
            if (BuildConfig.DEBUG) {
                Debug.i().log(Log.DEBUG, "[ACHIEVEMENT EVENT] %s %s", type, payload);
            }
        } catch (Exception e) {
            if (BuildConfig.DEBUG) Debug.i().log(Log.WARN, "achievement event parse failed: %s", e.toString());
        }
    }
}
