package com.redoan.tutormanagement;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Two-way sync with the website backend (api/load.php + api/save.php),
 * same protocol and per-key timestamps as the website's ServerSync.
 *
 * Root-cause note: the free hosting puts an anti-bot JS challenge
 * (aes.js, "__test" cookie) in front of every URL. A fresh client that
 * simply fetches api/load.php receives challenge HTML instead of JSON —
 * which is why the previous shell build could never load server data
 * (login then compared against the fallback password and always failed).
 * This client solves the challenge natively: parse the three hex values,
 * AES-128-CBC-decrypt to get the cookie value, retry with the cookie.
 */
public final class Sync {
    public interface Callback {
        void onDone(boolean ok, boolean changed);
    }

    public interface BodyCallback {
        void onDone(boolean ok, String body);
    }

    /** Generic API call (email test / cron test), anti-bot safe. */
    public void apiCall(String path, String jsonBody, BodyCallback cb) {
        exec.execute(() -> {
            String body = null;
            boolean ok = false;
            try {
                body = request(BASE + path, jsonBody);
                ok = body != null;
            } catch (Exception ignored) {}
            final boolean fOk = ok;
            final String fBody = body;
            if (cb != null) ui.post(() -> cb.onDone(fOk, fBody));
        });
    }

    private static final String BASE = "https://retest.unaux.com/b/";
    private static final String UA =
            "Mozilla/5.0 (Linux; Android 14; Redmi Note 15) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";

    private final Store store;
    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile boolean saving = false;
    private volatile boolean pendingSave = false;
    private int failCount = 0;

    public Sync(Store store) { this.store = store; }

    // ---------- public API (call from UI thread) ----------

    /** Initial/full load, then push any offline dirty keys. */
    public void load(Callback cb) {
        exec.execute(() -> {
            boolean ok = false;
            try {
                store.syncState = "syncing";
                JSONObject j = getJson(BASE + "api/load.php?_=" + System.currentTimeMillis());
                if (j != null && j.optBoolean("success")) {
                    JSONObject data = j.optJSONObject("data");
                    long sTs = data != null ? data.optLong("_updatedAt", 0) : 0;
                    if (!store.dirty.isEmpty()) {
                        if (sTs > 0 && data != null) {
                            store.applyServer(data);
                            store.serverTs = sTs;
                            store.persistSyncState();
                        }
                        saveBlocking();
                    } else if (sTs == 0 && store.serverTs > 0) {
                        saveBlocking();
                    } else if (sTs > 0 && data != null) {
                        store.applyServer(data);
                        store.serverTs = sTs;
                        store.persistSyncState();
                    }
                    ok = true;
                    failCount = 0;
                    store.syncState = "ok";
                }
            } catch (Exception e) {
                failCount++;
                store.syncState = "error";
            }
            store.loadedFromServer = ok || store.loadedFromServer;
            final boolean fOk = ok;
            if (cb != null) ui.post(() -> cb.onDone(fOk, true));
        });
    }

    /** Debounced save after local edits. */
    public void scheduleSave(Callback cb) {
        ui.removeCallbacks(saveRunnable);
        saveCallback = cb;
        ui.postDelayed(saveRunnable, 500);
    }

    private Callback saveCallback;
    private final Runnable saveRunnable = () -> saveNow(saveCallback);

    public void saveNow(Callback cb) {
        if (saving) { pendingSave = true; return; }
        saving = true;
        store.syncState = "syncing";
        exec.execute(() -> {
            boolean ok = saveBlocking();
            saving = false;
            if (cb != null) ui.post(() -> cb.onDone(ok, false));
            if (pendingSave) {
                pendingSave = false;
                ui.postDelayed(() -> saveNow(cb), 800);
            } else if (!ok && !store.dirty.isEmpty()) {
                ui.postDelayed(() -> saveNow(null), 8000);
            }
        });
    }

    /** Poll for website-side changes (since + per-key timestamps). */
    public void poll(Callback cb) {
        if (saving) { if (cb != null) ui.post(() -> cb.onDone(false, false)); return; }
        exec.execute(() -> {
            boolean ok = false, changed = false;
            try {
                JSONObject kt = new JSONObject();
                for (java.util.Map.Entry<String, Long> e : store.keyTs.entrySet()) {
                    kt.put(e.getKey(), e.getValue());
                }
                String url = BASE + "api/load.php?since=" + store.serverTs
                        + "&keyTs=" + URLEncoder.encode(kt.toString(), "UTF-8")
                        + "&_=" + System.currentTimeMillis();
                JSONObject j = getJson(url);
                if (j != null && j.optBoolean("success")) {
                    ok = true;
                    failCount = 0;
                    if (j.optBoolean("updated") && j.has("data")) {
                        JSONObject data = j.optJSONObject("data");
                        long newTs = data != null ? data.optLong("_updatedAt", 0) : 0;
                        if (data != null && newTs > store.serverTs) {
                            store.applyServer(data);
                            store.serverTs = newTs;
                            store.persistSyncState();
                            changed = true;
                        }
                    }
                    store.syncState = "ok";
                }
            } catch (Exception e) {
                failCount++;
                if (failCount >= 3) store.syncState = "error";
            }
            final boolean fOk = ok, fChanged = changed;
            if (cb != null) ui.post(() -> cb.onDone(fOk, fChanged));
            if (!store.dirty.isEmpty()) ui.postDelayed(() -> saveNow(null), 300);
        });
    }

    public void wipeServer(Callback cb) {
        exec.execute(() -> {
            boolean ok = false;
            try {
                JSONObject body = new JSONObject();
                body.put("_updatedAt", System.currentTimeMillis());
                body.put("_wiped", true);
                JSONObject j = postJson(BASE + "api/save.php", body.toString());
                ok = j != null && j.optBoolean("success");
            } catch (Exception ignored) {}
            final boolean fOk = ok;
            if (cb != null) ui.post(() -> cb.onDone(fOk, true));
        });
    }

    // ---------- blocking internals (executor thread) ----------

    private boolean saveBlocking() {
        try {
            long ts = System.currentTimeMillis();
            JSONObject payload = store.buildPayload();
            JSONObject j = postJson(BASE + "api/save.php", payload.toString());
            if (j != null && j.optBoolean("success")) {
                store.onSaveSuccess(j, ts);
                failCount = 0;
                store.syncState = "ok";
                return true;
            }
        } catch (Exception ignored) {}
        failCount++;
        store.syncState = "error";
        return false;
    }

    private JSONObject getJson(String url) throws Exception {
        String body = request(url, null);
        if (body == null) return null;
        body = body.trim();
        if (!body.startsWith("{")) return null;
        return new JSONObject(body);
    }

    private JSONObject postJson(String url, String json) throws Exception {
        String body = request(url, json);
        if (body == null) return null;
        body = body.trim();
        if (!body.startsWith("{")) return null;
        return new JSONObject(body);
    }

    /**
     * HTTP request with hosting anti-bot challenge handling:
     * if the response is the aes.js challenge page, solve it, store the
     * cookie, and retry once (with i=1 like the challenge redirect does).
     */
    private String request(String url, String postBody) throws Exception {
        String body = rawRequest(url, postBody, store.cookie());
        if (body != null && body.contains("toNumbers(") && body.contains("slowAES")) {
            String cookie = solveChallenge(body);
            if (cookie != null) {
                store.saveCookie(cookie);
                String retry = url + (url.contains("?") ? "&i=1" : "?i=1");
                body = rawRequest(retry, postBody, cookie);
            }
        }
        return body;
    }

    private String rawRequest(String url, String postBody, String cookie) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent", UA);
        c.setRequestProperty("Accept", "application/json, text/html;q=0.9");
        c.setRequestProperty("Cache-Control", "no-store");
        if (cookie != null && !cookie.isEmpty()) {
            c.setRequestProperty("Cookie", "__test=" + cookie);
        }
        if (postBody != null) {
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] bytes = postBody.getBytes(StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream os = c.getOutputStream()) { os.write(bytes); }
        }
        int code = c.getResponseCode();
        InputStream is = code >= 200 && code < 400 ? c.getInputStream() : c.getErrorStream();
        if (is == null) return null;
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            char[] buf = new char[8192];
            int n;
            while ((n = br.read(buf)) > 0) sb.append(buf, 0, n);
        }
        if (code < 200 || code >= 400) return null;
        return sb.toString();
    }

    /** slowAES.decrypt(c, CBC, a=key, b=iv) -> hex cookie value. */
    static String solveChallenge(String html) {
        try {
            Matcher m = Pattern.compile("toNumbers\\(\"([0-9a-fA-F]+)\"\\)").matcher(html);
            String[] parts = new String[3];
            int i = 0;
            while (m.find() && i < 3) parts[i++] = m.group(1);
            if (i < 3) return null;
            byte[] key = hexToBytes(parts[0]);
            byte[] iv = hexToBytes(parts[1]);
            byte[] ct = hexToBytes(parts[2]);
            Cipher cipher = Cipher.getInstance("AES/CBC/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(iv));
            byte[] plain = cipher.doFinal(ct);
            StringBuilder hex = new StringBuilder();
            for (byte b : plain) hex.append(String.format("%02x", b & 0xff));
            return hex.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private static byte[] hexToBytes(String hex) {
        byte[] out = new byte[hex.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }
}
