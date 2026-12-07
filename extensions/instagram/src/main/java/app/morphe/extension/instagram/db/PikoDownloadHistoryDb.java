/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Handler;
import android.os.Looper;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import app.morphe.extension.shared.Logger;

/**
 * Media ids Piko has saved, so downloads can be recognised whatever their file is now called or
 * wherever it was moved. Lookups read an in-memory copy because download buttons query it while
 * the feed binds rows on the main thread.
 */
public class PikoDownloadHistoryDb extends SQLiteOpenHelper {
    public static final String KIND_IMAGE = "image";
    public static final String KIND_VIDEO = "video";
    public static final String KIND_AUDIO = "audio";

    private static final String DB_NAME = "piko_download_history.db";
    private static final int DB_VERSION = 1;
    private static final String TABLE = "downloads";
    private static final String COL_MEDIA_PK = "media_pk";
    private static final String COL_KIND = "kind";
    private static final String COL_SAVED_AT = "saved_at";

    private static volatile PikoDownloadHistoryDb instance;

    private final Set<String> keys = ConcurrentHashMap.newKeySet();
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public static PikoDownloadHistoryDb getInstance(Context context) {
        PikoDownloadHistoryDb current = instance;
        if (current != null) return current;
        synchronized (PikoDownloadHistoryDb.class) {
            if (instance == null) {
                PikoDownloadHistoryDb created = new PikoDownloadHistoryDb(context.getApplicationContext());
                Thread loader = new Thread(created::loadKeys, "piko-download-history");
                loader.setDaemon(true);
                loader.start();
                instance = created;
            }
            return instance;
        }
    }

    PikoDownloadHistoryDb(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    public static String key(String mediaPk, String kind) {
        return mediaPk + ":" + kind;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " ("
                + COL_MEDIA_PK + " TEXT NOT NULL, "
                + COL_KIND + " TEXT NOT NULL, "
                + COL_SAVED_AT + " INTEGER NOT NULL, "
                + "PRIMARY KEY (" + COL_MEDIA_PK + ", " + COL_KIND + "))");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 1 is the only schema.
    }

    /** Synchronized with writes so a clear during the load cannot be undone by it. */
    synchronized void loadKeys() {
        try (Cursor cursor = getReadableDatabase().query(
                TABLE, new String[]{COL_MEDIA_PK, COL_KIND}, null, null, null, null, null)) {
            while (cursor.moveToNext()) keys.add(key(cursor.getString(0), cursor.getString(1)));
        } catch (Exception | LinkageError e) {
            Logger.printException(() -> "Could not load the download history", e);
        }
        notifyListeners();
    }

    public boolean contains(String key) {
        return key != null && keys.contains(key);
    }

    /** True when the picture or the video of the media was saved; its audio alone does not count. */
    public boolean containsAnyVisual(String mediaPk) {
        if (mediaPk == null || mediaPk.isEmpty()) return false;
        return keys.contains(key(mediaPk, KIND_IMAGE)) || keys.contains(key(mediaPk, KIND_VIDEO));
    }

    public synchronized void record(String key) {
        int split = key == null ? -1 : key.lastIndexOf(':');
        if (split <= 0 || split == key.length() - 1) return;
        // The in-memory copy still answers for this session if the database write fails.
        keys.add(key);
        try {
            ContentValues values = new ContentValues();
            values.put(COL_MEDIA_PK, key.substring(0, split));
            values.put(COL_KIND, key.substring(split + 1));
            values.put(COL_SAVED_AT, System.currentTimeMillis());
            getWritableDatabase().insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_REPLACE);
        } catch (Exception | LinkageError e) {
            Logger.printException(() -> "Could not record a download", e);
        }
        notifyListeners();
    }

    public int count() {
        try {
            return (int) DatabaseUtils.queryNumEntries(getReadableDatabase(), TABLE);
        } catch (Exception | LinkageError e) {
            Logger.printException(() -> "Could not count the download history", e);
            return 0;
        }
    }

    public synchronized void clear() {
        keys.clear();
        try {
            getWritableDatabase().delete(TABLE, null, null);
        } catch (Exception | LinkageError e) {
            Logger.printException(() -> "Could not clear the download history", e);
        }
        notifyListeners();
    }

    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    private void notifyListeners() {
        for (Runnable listener : listeners) mainHandler.post(listener);
    }
}
