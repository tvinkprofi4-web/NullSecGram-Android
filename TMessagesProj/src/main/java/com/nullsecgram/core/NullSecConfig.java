package com.nullsecgram.core;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

/**
 * Persistent configuration for NullSecGram modules (stored in nullsec_settings.xml).
 */
public final class NullSecConfig {
    private static final String PREFS_NAME = "nullsec_settings";
    private static final Object LOCK = new Object();
    private static volatile boolean loaded = false;

    public static volatile boolean ghostMode = false;
    public static volatile boolean hideReadMessages = true;
    public static volatile boolean hideReadStories = true;
    public static volatile boolean hideOnlineStatus = true;
    public static volatile boolean hideTypingStatus = true;
    public static volatile boolean markReadAfterSend = true;

    public static volatile boolean saveDeletedMessages = true;
    public static volatile boolean saveEditHistory = true;
    public static volatile boolean disableAds = true;
    public static volatile boolean localCommandsEnabled = true;

    public static volatile String aiApiKey = "";
    public static volatile String aiModel = "gemini-4-hydrogen";

    private NullSecConfig() {
    }

    private static SharedPreferences prefs() {
        Context ctx = ApplicationLoader.applicationContext;
        if (ctx == null) {
            return null;
        }
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static void ensureLoaded() {
        if (loaded) {
            return;
        }
        synchronized (LOCK) {
            if (loaded) {
                return;
            }
            SharedPreferences p = prefs();
            if (p == null) {
                return;
            }
            ghostMode = p.getBoolean("ghost_mode", false);
            hideReadMessages = p.getBoolean("hide_read_messages", true);
            hideReadStories = p.getBoolean("hide_read_stories", true);
            hideOnlineStatus = p.getBoolean("hide_online_status", true);
            hideTypingStatus = p.getBoolean("hide_typing_status", true);
            markReadAfterSend = p.getBoolean("mark_read_after_send", true);

            saveDeletedMessages = p.getBoolean("save_deleted_messages", true);
            saveEditHistory = p.getBoolean("save_edit_history", true);
            disableAds = p.getBoolean("disable_ads", true);
            localCommandsEnabled = p.getBoolean("local_commands_enabled", true);

            aiApiKey = p.getString("ai_api_key", "");
            aiModel = p.getString("ai_model", "gemini-4-hydrogen");
            loaded = true;
        }
    }

    public static void save() {
        SharedPreferences p = prefs();
        if (p == null) {
            return;
        }
        p.edit()
            .putBoolean("ghost_mode", ghostMode)
            .putBoolean("hide_read_messages", hideReadMessages)
            .putBoolean("hide_read_stories", hideReadStories)
            .putBoolean("hide_online_status", hideOnlineStatus)
            .putBoolean("hide_typing_status", hideTypingStatus)
            .putBoolean("mark_read_after_send", markReadAfterSend)
            .putBoolean("save_deleted_messages", saveDeletedMessages)
            .putBoolean("save_edit_history", saveEditHistory)
            .putBoolean("disable_ads", disableAds)
            .putBoolean("local_commands_enabled", localCommandsEnabled)
            .putString("ai_api_key", aiApiKey == null ? "" : aiApiKey.trim())
            .putString("ai_model", aiModel == null ? "gemini-4-hydrogen" : aiModel.trim())
            .apply();
    }

    public static boolean isReadBlocked() {
        ensureLoaded();
        return ghostMode && hideReadMessages;
    }

    public static boolean isStoriesBlocked() {
        ensureLoaded();
        return ghostMode && hideReadStories;
    }

    public static boolean isOnlineBlocked() {
        ensureLoaded();
        return ghostMode && hideOnlineStatus;
    }

    public static boolean isTypingBlocked() {
        ensureLoaded();
        return ghostMode && hideTypingStatus;
    }

    public static String getStatusSummary() {
        ensureLoaded();
        String g = ghostMode ? "Призрак ВКЛ" : "Призрак ВЫКЛ";
        String d = saveDeletedMessages ? "Анти-удаление ВКЛ" : "Анти-удаление ВЫКЛ";
        return g + " • " + d;
    }
}
