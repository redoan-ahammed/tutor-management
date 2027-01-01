package com.redoan.tutormanagement;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Local data store mirroring the website's DB layer.
 * Same sync keys, same per-key timestamps, same dirty-key tracking,
 * so the native app and the website share one server dataset.
 */
public final class Store {
    public static final String STUDENTS = "tutor_students";
    public static final String ATTENDANCE = "tutor_attendance";
    public static final String PAYMENTS = "tutor_payments";
    public static final String EXAMS = "tutor_exams";
    public static final String ROUTINE = "tutor_routine";
    public static final String REMINDERS = "tutor_reminders";
    public static final String SETTINGS = "tutor_settings";
    public static final String ACTIVITY = "tutor_activity";
    public static final String LEDGER = "tutor_ledger";
    public static final String NOTES = "tutor_notes";
    public static final String CONTACTS = "tutor_contacts";
    public static final String PASSWORD = "tutor_password";

    public static final String[] SYNC_KEYS = {
            STUDENTS, ATTENDANCE, PAYMENTS, EXAMS, ROUTINE, REMINDERS,
            SETTINGS, ACTIVITY, LEDGER, NOTES, CONTACTS, PASSWORD
    };

    private static final String PREFS = "tutor_store_v3";

    private final SharedPreferences prefs;
    private final Map<String, Object> data = new HashMap<>();
    final Map<String, Long> keyTs = new HashMap<>();
    final Set<String> dirty = new HashSet<>();
    long serverTs = 0;
    boolean loadedFromServer = false;
    String syncState = "syncing"; // ok | syncing | error | offline

    public Store(Context ctx) {
        prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        loadLocal();
    }

    private void loadLocal() {
        for (String k : SYNC_KEYS) {
            String raw = prefs.getString("d_" + k, null);
            if (raw == null) continue;
            try {
                if (PASSWORD.equals(k)) data.put(k, new JSONObject(raw).optString("v", ""));
                else if (SETTINGS.equals(k)) data.put(k, new JSONObject(raw));
                else data.put(k, new JSONArray(raw));
            } catch (Exception ignored) {}
        }
        serverTs = prefs.getLong("_serverTs", 0);
        try {
            JSONObject kt = new JSONObject(prefs.getString("_keyTs", "{}"));
            Iterator<String> it = kt.keys();
            while (it.hasNext()) { String k = it.next(); keyTs.put(k, kt.optLong(k, 0)); }
            JSONArray dk = new JSONArray(prefs.getString("_dirty", "[]"));
            for (int i = 0; i < dk.length(); i++) dirty.add(dk.optString(i));
        } catch (Exception ignored) {}
    }

    private void persistKey(String k) {
        Object v = data.get(k);
        SharedPreferences.Editor e = prefs.edit();
        if (v == null) e.remove("d_" + k);
        else if (PASSWORD.equals(k)) {
            try { e.putString("d_" + k, new JSONObject().put("v", String.valueOf(v)).toString()); }
            catch (Exception ignored) {}
        } else e.putString("d_" + k, v.toString());
        e.apply();
    }

    void persistSyncState() {
        try {
            JSONObject kt = new JSONObject();
            for (Map.Entry<String, Long> en : keyTs.entrySet()) kt.put(en.getKey(), en.getValue());
            prefs.edit()
                    .putLong("_serverTs", serverTs)
                    .putString("_keyTs", kt.toString())
                    .putString("_dirty", new JSONArray(dirty).toString())
                    .apply();
        } catch (Exception ignored) {}
    }

    // ---- typed access ----
    public JSONArray arr(String key) {
        Object v = data.get(key);
        if (v instanceof JSONArray) return (JSONArray) v;
        JSONArray a = new JSONArray();
        data.put(key, a);
        return a;
    }

    public JSONObject obj(String key) {
        Object v = data.get(key);
        if (v instanceof JSONObject) return (JSONObject) v;
        JSONObject o = new JSONObject();
        data.put(key, o);
        return o;
    }

    public boolean has(String key) { return data.containsKey(key); }

    public String password() {
        Object v = data.get(PASSWORD);
        if (v != null && !String.valueOf(v).isEmpty()) return String.valueOf(v);
        return DEFAULT_PASSWORD;
    }

    // Same fallback the website uses when no password has been set on the server yet.
    static final String DEFAULT_PASSWORD = "1950";

    /** Local write: persist, mark dirty, stamp key time (website DB._set parity). */
    public void set(String key, Object value) {
        data.put(key, value);
        persistKey(key);
        dirty.add(key);
        keyTs.put(key, System.currentTimeMillis());
        persistSyncState();
    }

    /** Write without dirty marking (auth/session, server-applied values). */
    public void setQuiet(String key, Object value) {
        data.put(key, value);
        persistKey(key);
    }

    // ---- server apply (website ServerSync._applyData parity) ----
    public synchronized void applyServer(JSONObject serverData) {
        JSONObject skt = serverData.optJSONObject("_keyTs");
        for (String k : SYNC_KEYS) {
            if (!serverData.has(k) || serverData.isNull(k)) continue;
            if (dirty.contains(k)) {
                long mine = keyTs.containsKey(k) ? keyTs.get(k) : 0;
                long theirs = skt != null ? skt.optLong(k, 0) : 0;
                if (mine > theirs) continue;
            }
            Object v = serverData.opt(k);
            data.put(k, v);
            persistKey(k);
            dirty.remove(k);
        }
        if (skt != null) {
            Iterator<String> it = skt.keys();
            while (it.hasNext()) {
                String k = it.next();
                if (!dirty.contains(k)) {
                    long cur = keyTs.containsKey(k) ? keyTs.get(k) : 0;
                    keyTs.put(k, Math.max(cur, skt.optLong(k, 0)));
                }
            }
        }
        persistSyncState();
    }

    /** Save payload exactly like the website: all sync keys + timestamps. */
    public synchronized JSONObject buildPayload() {
        JSONObject payload = new JSONObject();
        try {
            payload.put("_updatedAt", System.currentTimeMillis());
            payload.put("_version", "6.0");
            JSONObject kt = new JSONObject();
            for (Map.Entry<String, Long> en : keyTs.entrySet()) kt.put(en.getKey(), en.getValue());
            payload.put("_keyTs", kt);
            for (String k : SYNC_KEYS) {
                Object v = data.get(k);
                if (v != null) payload.put(k, v);
            }
        } catch (Exception ignored) {}
        return payload;
    }

    public synchronized void onSaveSuccess(JSONObject resp, long sentTs) {
        JSONObject kt = resp.optJSONObject("keyTs");
        if (kt != null) {
            Iterator<String> it = kt.keys();
            while (it.hasNext()) {
                String k = it.next();
                long cur = keyTs.containsKey(k) ? keyTs.get(k) : 0;
                keyTs.put(k, Math.max(cur, kt.optLong(k, 0)));
            }
        }
        dirty.clear();
        serverTs = resp.optLong("savedAt", sentTs);
        persistSyncState();
    }

    // ---- auth (local only, never synced) ----
    public void saveAuth(boolean remember) {
        prefs.edit().putBoolean("auth_ok", true)
                .putBoolean("auth_remember", remember)
                .putLong("auth_time", System.currentTimeMillis()).apply();
    }

    public boolean authRemembered() {
        return prefs.getBoolean("auth_ok", false) && prefs.getBoolean("auth_remember", false);
    }

    public void clearAuth() {
        prefs.edit().remove("auth_ok").remove("auth_remember").remove("auth_time").apply();
    }

    // ---- hosting anti-bot cookie ----
    public String cookie() { return prefs.getString("_cookie", null); }
    public void saveCookie(String c) { prefs.edit().putString("_cookie", c).apply(); }

    // ---- backup export/import (website format) ----
    public String exportBackup() {
        JSONObject out = new JSONObject();
        try {
            for (String k : SYNC_KEYS) {
                if (PASSWORD.equals(k)) out.put(k, password());
                else if (data.get(k) != null) out.put(k, data.get(k));
            }
            out.put("_exportedAt", new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                    java.util.Locale.US).format(new java.util.Date()));
            out.put("_version", "2.1");
        } catch (Exception ignored) {}
        return out.toString();
    }

    public boolean importBackup(String json) {
        try {
            JSONObject in = new JSONObject(json);
            boolean any = false;
            for (String k : SYNC_KEYS) {
                if (!in.has(k) || in.isNull(k)) continue;
                set(k, in.opt(k));
                any = true;
            }
            return any;
        } catch (Exception e) {
            return false;
        }
    }

    public void wipeLocal() {
        for (String k : SYNC_KEYS) { data.remove(k); }
        dirty.clear();
        keyTs.clear();
        serverTs = 0;
        SharedPreferences.Editor e = prefs.edit();
        for (String k : SYNC_KEYS) e.remove("d_" + k);
        e.apply();
        persistSyncState();
    }

    // ---- small JSON helpers ----
    public static List<JSONObject> list(JSONArray a) {
        List<JSONObject> out = new ArrayList<>();
        if (a == null) return out;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) out.add(o);
        }
        return out;
    }

    public static JSONArray toArray(List<JSONObject> items) {
        JSONArray a = new JSONArray();
        for (JSONObject o : items) a.put(o);
        return a;
    }

    public static JSONObject findById(JSONArray a, String id) {
        for (JSONObject o : list(a)) if (id != null && id.equals(o.optString("id"))) return o;
        return null;
    }
}
