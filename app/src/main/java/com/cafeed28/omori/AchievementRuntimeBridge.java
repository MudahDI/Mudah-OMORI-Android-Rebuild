package com.cafeed28.omori;

import android.webkit.JavascriptInterface;
import android.util.Log;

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
        if (AchievementManager.unlock(activity, id)) {
            activity.showAchievementUnlocked(id);
            Debug.i().log(Log.INFO, "achievement unlocked by game runtime: %s", id);
        }
    }

    /** Debug-only event stream used to map real OMORI events to achievement conditions. */
    @JavascriptInterface
    public void onEngineEvent(String type, String payload) {
        if (!BuildConfig.DEBUG || type == null || payload == null) return;
        if (type.length() > 40 || payload.length() > 2048) return;
        Debug.i().log(Log.DEBUG, "[ACHIEVEMENT EVENT] %s %s", type, payload);
    }
}
