package com.nullsecgram.core;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MessageObject;
import org.telegram.tgnet.TLRPC;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Local SQLite store (nullsec_history.db) for Anti-Delete markers and message Edit History.
 */
public final class NullSecHistoryStore {
    private static final String DB_NAME = "nullsec_history.db";
    private static final int DB_VERSION = 1;

    private static volatile DbHelper helper;
    private static final Set<String> deletedCache = ConcurrentHashMap.newKeySet();
    private static final ConcurrentHashMap<String, String> latestTextCache = new ConcurrentHashMap<>();
    private static volatile boolean cacheWarmed = false;

    public static final class EditEntry {
        public final String text;
        public final long savedAtMillis;

        public EditEntry(String text, long savedAtMillis) {
            this.text = text;
            this.savedAtMillis = savedAtMillis;
        }
    }

    private static final class DbHelper extends SQLiteOpenHelper {
        DbHelper(Context ctx) {
            super(ctx, DB_NAME, null, DB_VERSION);
        }

        @Override
        public void onCreate(SQLiteDatabase db) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS deleted_msgs (" +
                "account INTEGER NOT NULL," +
                "dialog_id INTEGER NOT NULL," +
                "msg_id INTEGER NOT NULL," +
                "deleted_at INTEGER NOT NULL," +
                "PRIMARY KEY (account, dialog_id, msg_id)" +
                ")"
            );
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS edit_history (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "account INTEGER NOT NULL," +
                "dialog_id INTEGER NOT NULL," +
                "msg_id INTEGER NOT NULL," +
                "text TEXT NOT NULL," +
                "saved_at INTEGER NOT NULL" +
                ")"
            );
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_edit_lookup ON edit_history(account, dialog_id, msg_id)");
        }

        @Override
        public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
            // Schema v1
        }
    }

    private NullSecHistoryStore() {
    }

    private static DbHelper getHelper() {
        if (helper != null) {
            return helper;
        }
        synchronized (NullSecHistoryStore.class) {
            if (helper == null) {
                Context ctx = ApplicationLoader.applicationContext;
                if (ctx == null) {
                    return null;
                }
                helper = new DbHelper(ctx);
            }
            return helper;
        }
    }

    private static String key(int account, long dialogId, int msgId) {
        return account + ":" + dialogId + ":" + msgId;
    }

    private static String wildcardKey(int account, int msgId) {
        return account + ":0:" + msgId;
    }

    private static void warmCacheIfNeeded() {
        if (cacheWarmed) {
            return;
        }
        DbHelper h = getHelper();
        if (h == null) {
            return;
        }
        synchronized (NullSecHistoryStore.class) {
            if (cacheWarmed) {
                return;
            }
            try (Cursor c = h.getReadableDatabase().rawQuery(
                "SELECT account, dialog_id, msg_id FROM deleted_msgs ORDER BY deleted_at DESC LIMIT 8000", null)) {
                while (c.moveToNext()) {
                    deletedCache.add(key(c.getInt(0), c.getLong(1), c.getInt(2)));
                }
            } catch (Throwable ignored) {
            }
            cacheWarmed = true;
        }
    }

    public static void markDeleted(int account, long dialogId, List<Integer> msgIds) {
        if (msgIds == null || msgIds.isEmpty()) {
            return;
        }
        warmCacheIfNeeded();
        long now = System.currentTimeMillis();
        DbHelper h = getHelper();
        SQLiteDatabase db = null;
        try {
            if (h != null) {
                db = h.getWritableDatabase();
                db.beginTransaction();
            }
            for (int i = 0; i < msgIds.size(); i++) {
                Integer idObj = msgIds.get(i);
                if (idObj == null) {
                    continue;
                }
                int mid = idObj;
                deletedCache.add(key(account, dialogId, mid));
                if (db != null) {
                    ContentValues cv = new ContentValues();
                    cv.put("account", account);
                    cv.put("dialog_id", dialogId);
                    cv.put("msg_id", mid);
                    cv.put("deleted_at", now);
                    db.insertWithOnConflict("deleted_msgs", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
                }
            }
            if (db != null) {
                db.setTransactionSuccessful();
            }
        } catch (Throwable ignored) {
        } finally {
            if (db != null) {
                try {
                    db.endTransaction();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    public static boolean isDeleted(int account, long dialogId, int msgId) {
        if (msgId <= 0) {
            return false;
        }
        warmCacheIfNeeded();
        return deletedCache.contains(key(account, dialogId, msgId))
            || deletedCache.contains(wildcardKey(account, msgId));
    }

    public static void observeMessageText(int account, long dialogId, int msgId, String text) {
        if (msgId <= 0 || text == null || text.isEmpty()) {
            return;
        }
        latestTextCache.put(key(account, dialogId, msgId), text);
    }

    public static void captureEdit(int account, TLRPC.Message editedMessage) {
        NullSecConfig.ensureLoaded();
        if (!NullSecConfig.saveEditHistory || editedMessage == null || editedMessage.id <= 0) {
            return;
        }
        long dialogId = MessageObject.getDialogId(editedMessage);
        String newText = editedMessage.message == null ? "" : editedMessage.message;
        String k = key(account, dialogId, editedMessage.id);
        String prevText = latestTextCache.get(k);

        if (prevText != null && !prevText.equals(newText)) {
            appendEditRevision(account, dialogId, editedMessage.id, prevText);
        }
        if (!newText.isEmpty()) {
            appendEditRevision(account, dialogId, editedMessage.id, newText);
            latestTextCache.put(k, newText);
        }
    }

    private static void appendEditRevision(int account, long dialogId, int msgId, String text) {
        DbHelper h = getHelper();
        if (h == null || text == null) {
            return;
        }
        try {
            SQLiteDatabase db = h.getWritableDatabase();
            // Avoid duplicating identical consecutive revisions
            try (Cursor c = db.rawQuery(
                "SELECT text FROM edit_history WHERE account=? AND dialog_id=? AND msg_id=? ORDER BY id DESC LIMIT 1",
                new String[]{String.valueOf(account), String.valueOf(dialogId), String.valueOf(msgId)})) {
                if (c.moveToFirst() && text.equals(c.getString(0))) {
                    return;
                }
            }
            ContentValues cv = new ContentValues();
            cv.put("account", account);
            cv.put("dialog_id", dialogId);
            cv.put("msg_id", msgId);
            cv.put("text", text);
            cv.put("saved_at", System.currentTimeMillis());
            db.insert("edit_history", null, cv);
        } catch (Throwable ignored) {
        }
    }

    public static List<EditEntry> getEditHistory(int account, long dialogId, int msgId) {
        List<EditEntry> out = new ArrayList<>();
        DbHelper h = getHelper();
        if (h == null) {
            return out;
        }
        try (Cursor c = h.getReadableDatabase().rawQuery(
            "SELECT text, saved_at FROM edit_history WHERE account=? AND dialog_id=? AND msg_id=? ORDER BY id ASC",
            new String[]{String.valueOf(account), String.valueOf(dialogId), String.valueOf(msgId)})) {
            while (c.moveToNext()) {
                out.add(new EditEntry(c.getString(0), c.getLong(1)));
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    public static String formatEditHistoryReport(int account, long dialogId, int msgId) {
        boolean del = isDeleted(account, dialogId, msgId);
        List<EditEntry> entries = getEditHistory(account, dialogId, msgId);
        StringBuilder sb = new StringBuilder();
        if (del) {
            sb.append("🗑 Статус: сообщение было удалено собеседником (сохранено NullSecGram)\n\n");
        }
        if (entries.isEmpty()) {
            sb.append("История правок для этого сообщения пуста (изменений пока не зафиксировано).");
            return sb.toString();
        }
        SimpleDateFormat fmt = new SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault());
        for (int i = 0; i < entries.size(); i++) {
            EditEntry e = entries.get(i);
            sb.append("#").append(i + 1)
                .append(" [").append(fmt.format(new Date(e.savedAtMillis))).append("]\n")
                .append(e.text).append("\n\n");
        }
        return sb.toString().trim();
    }

    public static int getDeletedCount() {
        warmCacheIfNeeded();
        return deletedCache.size();
    }

    public static void clearAll() {
        deletedCache.clear();
        latestTextCache.clear();
        DbHelper h = getHelper();
        if (h == null) {
            return;
        }
        try {
            SQLiteDatabase db = h.getWritableDatabase();
            db.delete("deleted_msgs", null, null);
            db.delete("edit_history", null, null);
        } catch (Throwable ignored) {
        }
    }
}
