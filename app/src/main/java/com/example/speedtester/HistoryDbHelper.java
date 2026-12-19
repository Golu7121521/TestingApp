package com.example.speedtester;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/** SQLite storage for test history. Keeps only the newest HISTORY_LIMIT rows. */
public class HistoryDbHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "speedtest_history.db";
    private static final int DB_VERSION = 1;
    private static final String TABLE = "history";

    public HistoryDbHelper(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "timestamp INTEGER NOT NULL, "
                + "ping REAL, "
                + "jitter REAL, "
                + "download REAL, "
                + "upload REAL, "
                + "network TEXT, "
                + "server TEXT)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE);
        onCreate(db);
    }

    /** Inserts a result and trims the table to the newest 50 rows. */
    public long insert(SpeedTestResult r) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("timestamp", r.getTimestamp());
        values.put("ping", r.getPingMs());
        values.put("jitter", r.getJitterMs());
        values.put("download", r.getDownloadMbps());
        values.put("upload", r.getUploadMbps());
        values.put("network", r.getNetworkType());
        values.put("server", r.getServerHost());
        long id = db.insert(TABLE, null, values);
        db.execSQL("DELETE FROM " + TABLE + " WHERE id NOT IN (SELECT id FROM " + TABLE
                + " ORDER BY id DESC LIMIT " + AppConfig.HISTORY_LIMIT + ")");
        return id;
    }

    /** Returns newest first. */
    public List<SpeedTestResult> getAll() {
        List<SpeedTestResult> list = new ArrayList<>();
        Cursor c = getReadableDatabase().query(TABLE, null, null, null, null, null,
                "id DESC", String.valueOf(AppConfig.HISTORY_LIMIT));
        try {
            while (c.moveToNext()) {
                list.add(new SpeedTestResult(
                        c.getLong(c.getColumnIndexOrThrow("id")),
                        c.getLong(c.getColumnIndexOrThrow("timestamp")),
                        c.getDouble(c.getColumnIndexOrThrow("ping")),
                        c.getDouble(c.getColumnIndexOrThrow("jitter")),
                        c.getDouble(c.getColumnIndexOrThrow("download")),
                        c.getDouble(c.getColumnIndexOrThrow("upload")),
                        c.getString(c.getColumnIndexOrThrow("network")),
                        c.getString(c.getColumnIndexOrThrow("server"))));
            }
        } finally {
            c.close();
        }
        return list;
    }

    public void clearAll() {
        getWritableDatabase().delete(TABLE, null, null);
    }
}
