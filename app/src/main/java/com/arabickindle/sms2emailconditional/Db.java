package com.arabickindle.sms2emailconditional;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/** Forwarding rules and the forwarding log (kept on the device only). */
public final class Db extends SQLiteOpenHelper {
    public static final String PENDING = "pending", SENT = "sent", FAILED = "failed";
    private static final int KEEP_LOG = 300;
    private static Db instance;

    public static synchronized Db get(Context c) {
        if (instance == null) instance = new Db(c.getApplicationContext());
        return instance;
    }

    private Db(Context c) { super(c, "sms2email.db", null, 2); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE rules(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, sender TEXT, text TEXT, email TEXT, enabled INTEGER DEFAULT 1)");
        db.execSQL("CREATE TABLE log(id INTEGER PRIMARY KEY AUTOINCREMENT, time INTEGER, sender TEXT, body TEXT, email TEXT, status TEXT, error TEXT, attempts INTEGER DEFAULT 0)");
        seen(db);
    }

    private static void seen(SQLiteDatabase db) { db.execSQL("CREATE TABLE IF NOT EXISTS seen(k TEXT PRIMARY KEY, time INTEGER)"); }

    @Override public void onUpgrade(SQLiteDatabase db, int o, int n) { if (o < 2) seen(db); }

    // ---- rules ----
    public static final class Rule {
        public long id; public String name = "", sender = "", text = "", email = ""; public boolean enabled = true;

        /** Empty fields match anything; several words separated by commas = any of them. */
        public boolean matches(String from, String body) {
            return enabled && contains(from, sender) && contains(body, text);
        }
        private static boolean contains(String value, String patterns) {
            if (patterns == null || patterns.trim().isEmpty()) return true;
            String v = value == null ? "" : value.toLowerCase();
            for (String p : patterns.split(",")) {
                String t = p.trim().toLowerCase();
                if (!t.isEmpty() && v.contains(t)) return true;
            }
            return false;
        }
    }

    public List<Rule> rules() {
        List<Rule> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT id,name,sender,text,email,enabled FROM rules ORDER BY id", null)) {
            while (c.moveToNext()) {
                Rule r = new Rule();
                r.id = c.getLong(0); r.name = c.getString(1); r.sender = c.getString(2);
                r.text = c.getString(3); r.email = c.getString(4); r.enabled = c.getInt(5) == 1;
                out.add(r);
            }
        }
        return out;
    }

    public void saveRule(Rule r) {
        ContentValues v = new ContentValues();
        v.put("name", r.name); v.put("sender", r.sender); v.put("text", r.text); v.put("email", r.email); v.put("enabled", r.enabled ? 1 : 0);
        if (r.id == 0) r.id = getWritableDatabase().insert("rules", null, v);
        else getWritableDatabase().update("rules", v, "id=?", new String[]{String.valueOf(r.id)});
    }

    public void deleteRule(long id) { getWritableDatabase().delete("rules", "id=?", new String[]{String.valueOf(id)}); }

    /** True the first time a message key is seen; keys older than 3 days are dropped. */
    public boolean firstTime(String key) {
        ContentValues v = new ContentValues();
        v.put("k", key); v.put("time", System.currentTimeMillis());
        boolean fresh = getWritableDatabase().insertWithOnConflict("seen", null, v, SQLiteDatabase.CONFLICT_IGNORE) != -1;
        if (fresh) getWritableDatabase().execSQL("DELETE FROM seen WHERE time < " + (System.currentTimeMillis() - 3L * 24 * 3600 * 1000));
        return fresh;
    }

    // ---- log ----
    public static final class Entry {
        public long id, time; public String sender, body, email, status, error; public int attempts;
    }

    public long addPending(String sender, String body, String email) {
        ContentValues v = new ContentValues();
        v.put("time", System.currentTimeMillis()); v.put("sender", sender); v.put("body", body);
        v.put("email", email); v.put("status", PENDING);
        long id = getWritableDatabase().insert("log", null, v);
        getWritableDatabase().execSQL("DELETE FROM log WHERE id NOT IN (SELECT id FROM log ORDER BY id DESC LIMIT " + KEEP_LOG + ")");
        return id;
    }

    public void setStatus(long id, String status, String error) {
        getWritableDatabase().execSQL("UPDATE log SET status=?, error=?, attempts=attempts+1 WHERE id=?",
                new Object[]{status, error, id});
    }

    public void retryFailed() { getWritableDatabase().execSQL("UPDATE log SET status='pending' WHERE status='failed'"); }

    public void clearLog() { getWritableDatabase().delete("log", null, null); }

    public List<Entry> log(String onlyStatus, int limit) {
        List<Entry> out = new ArrayList<>();
        String where = onlyStatus == null ? "" : " WHERE status='" + onlyStatus + "'";
        String order = onlyStatus == null ? " ORDER BY id DESC" : " ORDER BY id";
        try (Cursor c = getReadableDatabase().rawQuery("SELECT id,time,sender,body,email,status,error,attempts FROM log" + where + order + " LIMIT " + limit, null)) {
            while (c.moveToNext()) {
                Entry e = new Entry();
                e.id = c.getLong(0); e.time = c.getLong(1); e.sender = c.getString(2); e.body = c.getString(3);
                e.email = c.getString(4); e.status = c.getString(5); e.error = c.getString(6); e.attempts = c.getInt(7);
                out.add(e);
            }
        }
        return out;
    }

    public int count(String status) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM log WHERE status=?", new String[]{status})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }
}
