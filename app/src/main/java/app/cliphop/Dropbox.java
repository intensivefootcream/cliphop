package app.cliphop;

import android.content.Context;
import android.net.Uri;
import android.util.Base64;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * "Anywhere" mode. The iPhone Shortcut puts the clip as a file into the user's own
 * Dropbox app folder (Apps/ClipHop). This class signs in to that same Dropbox, waits for
 * new files with Dropbox's long-poll endpoint, copies each one to the clipboard and
 * deletes it. Traffic goes straight between this device and Dropbox: no other server.
 */
final class Dropbox {
    static final String REDIRECT = "http://localhost:" + Prefs.PORT + "/dropbox";
    private static final String AUTHORIZE = "https://www.dropbox.com/oauth2/authorize";
    private static final String TOKEN = "https://api.dropboxapi.com/oauth2/token";
    private static final String API = "https://api.dropboxapi.com/2/";
    private static final String CONTENT = "https://content.dropboxapi.com/2/";
    private static final String LONGPOLL = "https://notify.dropboxapi.com/2/files/list_folder/longpoll";
    private static final int MAX_FILE = 2 * 1024 * 1024;
    private static final String TAG = "ClipHop";

    private static Watcher watcher;
    private static volatile String status = "";

    private Dropbox() { }

    static boolean linked(Context c) {
        return Prefs.str(c, "dbx_refresh") != null;
    }

    static String status() { return status; }

    private static void setStatus(Context c, String s) {
        status = s;
        HopService.refreshNotification(c);
    }

    // ---------- Sign-in (OAuth 2 with PKCE: no app secret needed) ----------

    static Uri authorizeUri(Context c) {
        String verifier = Prefs.random(64);
        String state = Prefs.random(24);
        Prefs.put(c, "dbx_verifier", verifier);
        Prefs.put(c, "dbx_state", state);
        String challenge;
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
            challenge = Base64.encodeToString(h, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return Uri.parse(AUTHORIZE).buildUpon()
                .appendQueryParameter("client_id", Prefs.appKey(c))
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("token_access_type", "offline")
                .appendQueryParameter("code_challenge", challenge)
                .appendQueryParameter("code_challenge_method", "S256")
                .appendQueryParameter("redirect_uri", REDIRECT)
                .appendQueryParameter("state", state)
                .build();
    }

    /** Runs on the local server thread when the browser comes back from Dropbox. */
    static String handleCallback(Context c, String code, String state, String error) {
        if (error != null) return "Dropbox said: " + error;
        String expected = Prefs.str(c, "dbx_state");
        if (code == null || expected == null || !expected.equals(state)) {
            return "This sign-in link has expired. Go back to ClipHop and tap Connect Dropbox again.";
        }
        try {
            JSONObject r = postForm(TOKEN, "code=" + enc(code)
                    + "&grant_type=authorization_code"
                    + "&code_verifier=" + enc(Prefs.str(c, "dbx_verifier"))
                    + "&client_id=" + enc(Prefs.appKey(c))
                    + "&redirect_uri=" + enc(REDIRECT));
            Prefs.put(c, "dbx_refresh", r.getString("refresh_token"));
            Prefs.put(c, "dbx_access", r.getString("access_token"));
            Prefs.put(c, "dbx_expires", System.currentTimeMillis() + r.optLong("expires_in", 14400) * 1000L);
            Prefs.put(c, "dbx_cursor", (String) null);
            Prefs.put(c, "dbx_state", (String) null);
            Prefs.setCloudMode(c, true);
            Prefs.setOn(c, true);
            // Android may refuse to start a service while ClipHop is in the background;
            // in that case the app starts it as soon as you switch back to it.
            try { HopService.start(c); } catch (Exception ignored) { }
            return "✅ Dropbox is connected. Go back to ClipHop to finish setting up your iPhone.";
        } catch (Exception e) {
            Log.w(TAG, "Token exchange failed", e);
            return "Couldn't finish signing in: " + e.getMessage();
        }
    }

    static void unlink(Context c) {
        String access = Prefs.str(c, "dbx_access");
        stopWatching();
        Prefs.put(c, "dbx_refresh", (String) null);
        Prefs.put(c, "dbx_access", (String) null);
        Prefs.put(c, "dbx_cursor", (String) null);
        Prefs.setCloudMode(c, false);
        if (access != null) {
            new Thread(() -> { // also revoke the token at Dropbox, best effort
                try { call(API + "auth/token/revoke", access, null, null); } catch (Exception ignored) { }
            }).start();
        }
    }

    // ---------- Watching for clips ----------

    static synchronized void startWatching(Context c) {
        if (watcher != null && watcher.isAlive()) return;
        watcher = new Watcher(c.getApplicationContext());
        watcher.start();
    }

    static synchronized void stopWatching() {
        if (watcher != null) {
            watcher.halt();
            watcher = null;
        }
        status = "";
    }

    private static final class Watcher extends Thread {
        private final Context c;
        private volatile boolean stop;
        private volatile HttpURLConnection current;

        Watcher(Context c) {
            super("ClipHop-dropbox");
            this.c = c;
            setDaemon(true);
        }

        void halt() {
            stop = true;
            interrupt();
            HttpURLConnection h = current;
            if (h != null) h.disconnect();
        }

        @Override
        public void run() {
            int failures = 0;
            while (!stop) {
                try {
                    String cursor = Prefs.str(c, "dbx_cursor");
                    if (cursor == null) {
                        cursor = scan(null); // pick up anything sent while this device was off
                    }
                    setStatus(c, c.getString(R.string.dbx_watching));
                    failures = 0;
                    JSONObject lp = longpoll(cursor);
                    if (stop) break;
                    if (lp.optBoolean("changes")) scan(cursor);
                    int backoff = lp.optInt("backoff", 0);
                    if (backoff > 0) Thread.sleep(backoff * 1000L);
                } catch (AuthGone e) {
                    setStatus(c, c.getString(R.string.dbx_signed_out));
                    Prefs.put(c, "dbx_refresh", (String) null);
                    break;
                } catch (CursorReset e) {
                    Prefs.put(c, "dbx_cursor", (String) null);
                } catch (InterruptedException e) {
                    break;
                } catch (Exception e) {
                    if (stop) break;
                    failures++;
                    long wait = Math.min(120, 1L << Math.min(failures, 7));
                    Log.d(TAG, "Dropbox watch failed, retrying in " + wait + " s", e);
                    setStatus(c, c.getString(R.string.dbx_offline));
                    try { Thread.sleep(wait * 1000L); } catch (InterruptedException ie) { break; }
                }
            }
        }

        /** Lists the app folder (from the start, or from cursor), handles new files, saves the new cursor. */
        private String scan(String cursor) throws Exception {
            List<JSONObject> files = new ArrayList<>();
            JSONObject r;
            if (cursor == null) {
                JSONObject arg = new JSONObject().put("path", "").put("recursive", false);
                r = rpc(c, "files/list_folder", arg);
            } else {
                r = rpc(c, "files/list_folder/continue", new JSONObject().put("cursor", cursor));
            }
            while (true) {
                JSONArray entries = r.getJSONArray("entries");
                for (int i = 0; i < entries.length(); i++) {
                    JSONObject e = entries.getJSONObject(i);
                    if ("file".equals(e.optString(".tag"))) files.add(e);
                }
                if (!r.optBoolean("has_more")) break;
                r = rpc(c, "files/list_folder/continue", new JSONObject().put("cursor", r.getString("cursor")));
            }
            String next = r.getString("cursor");
            Prefs.put(c, "dbx_cursor", next);

            // Oldest first, so the newest clip ends up on the clipboard.
            files.sort((a, b) -> a.optString("server_modified").compareTo(b.optString("server_modified")));
            for (JSONObject f : files) {
                String path = f.optString("path_lower", f.optString("path_display"));
                if (f.optLong("size") > MAX_FILE) continue;
                byte[] bytes = download(c, path);
                if (!Clips.looksLikeText(bytes)) {
                    Log.i(TAG, "Skipping non-text file " + path);
                    continue; // left in Dropbox untouched
                }
                Clips.deliver(c, Clips.fromFile(bytes), c.getString(R.string.source_dropbox));
                try {
                    rpc(c, "files/delete_v2", new JSONObject().put("path", path));
                } catch (Exception e) {
                    Log.w(TAG, "Couldn't delete " + path, e);
                }
            }
            return next;
        }

        private JSONObject longpoll(String cursor) throws Exception {
            URL url = new URL(LONGPOLL);
            HttpURLConnection h = (HttpURLConnection) url.openConnection();
            current = h;
            try {
                h.setRequestMethod("POST");
                h.setConnectTimeout(20_000);
                h.setReadTimeout(240_000); // 120 s timeout + up to 90 s of jitter added by Dropbox
                h.setDoOutput(true);
                h.setRequestProperty("Content-Type", "application/json");
                byte[] body = new JSONObject().put("cursor", cursor).put("timeout", 120)
                        .toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream o = h.getOutputStream()) { o.write(body); }
                int code = h.getResponseCode();
                String text = new String(readAll(code < 400 ? h.getInputStream() : h.getErrorStream()), StandardCharsets.UTF_8);
                if (code == 409 && text.contains("reset")) throw new CursorReset();
                if (code >= 400) throw new IOException("Long-poll HTTP " + code + ": " + text);
                return new JSONObject(text);
            } finally {
                current = null;
                h.disconnect();
            }
        }
    }

    // ---------- API calls ----------

    private static final class AuthGone extends Exception { }
    private static final class CursorReset extends Exception { }

    private static synchronized String accessToken(Context c) throws Exception {
        String access = Prefs.str(c, "dbx_access");
        if (access != null && System.currentTimeMillis() < Prefs.num(c, "dbx_expires") - 120_000) return access;
        String refresh = Prefs.str(c, "dbx_refresh");
        if (refresh == null) throw new AuthGone();
        try {
            JSONObject r = postForm(TOKEN, "grant_type=refresh_token&refresh_token=" + enc(refresh)
                    + "&client_id=" + enc(Prefs.appKey(c)));
            access = r.getString("access_token");
            Prefs.put(c, "dbx_access", access);
            Prefs.put(c, "dbx_expires", System.currentTimeMillis() + r.optLong("expires_in", 14400) * 1000L);
            return access;
        } catch (HttpError e) {
            if (e.code == 400 || e.code == 401) throw new AuthGone();
            throw e;
        }
    }

    private static JSONObject rpc(Context c, String endpoint, JSONObject arg) throws Exception {
        for (int attempt = 0; ; attempt++) {
            try {
                byte[] out = call(API + endpoint, accessToken(c), null, arg.toString().getBytes(StandardCharsets.UTF_8));
                return new JSONObject(new String(out, StandardCharsets.UTF_8));
            } catch (HttpError e) {
                if (e.code == 401 && attempt == 0) { Prefs.put(c, "dbx_expires", 0); continue; }
                if (e.code == 409 && e.body.contains("reset")) throw new CursorReset();
                throw e;
            }
        }
    }

    private static byte[] download(Context c, String path) throws Exception {
        String arg = asciiJson(new JSONObject().put("path", path).toString());
        return call(CONTENT + "files/download", accessToken(c), arg, null);
    }

    private static final class HttpError extends IOException {
        final int code;
        final String body;

        HttpError(int code, String body) {
            super("Dropbox HTTP " + code + ": " + body);
            this.code = code;
            this.body = body;
        }
    }

    /** POST with a Bearer token: JSON body for RPC calls, or Dropbox-API-Arg for downloads. */
    private static byte[] call(String url, String token, String apiArg, byte[] jsonBody) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        try {
            h.setRequestMethod("POST");
            h.setConnectTimeout(20_000);
            h.setReadTimeout(60_000);
            h.setRequestProperty("Authorization", "Bearer " + token);
            if (apiArg != null) h.setRequestProperty("Dropbox-API-Arg", apiArg);
            if (jsonBody != null) {
                h.setDoOutput(true);
                h.setRequestProperty("Content-Type", "application/json");
                try (OutputStream o = h.getOutputStream()) { o.write(jsonBody); }
            } else if (apiArg == null) {
                h.setDoOutput(true);
                h.setFixedLengthStreamingMode(0);
            }
            int code = h.getResponseCode();
            if (code >= 400) {
                InputStream es = h.getErrorStream();
                throw new HttpError(code, es == null ? "" : new String(readAll(es), StandardCharsets.UTF_8));
            }
            return readAll(h.getInputStream());
        } finally {
            h.disconnect();
        }
    }

    private static JSONObject postForm(String url, String form) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        try {
            h.setRequestMethod("POST");
            h.setConnectTimeout(20_000);
            h.setReadTimeout(30_000);
            h.setDoOutput(true);
            h.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            try (OutputStream o = h.getOutputStream()) { o.write(form.getBytes(StandardCharsets.UTF_8)); }
            int code = h.getResponseCode();
            if (code >= 400) {
                InputStream es = h.getErrorStream();
                throw new HttpError(code, es == null ? "" : new String(readAll(es), StandardCharsets.UTF_8));
            }
            return new JSONObject(new String(readAll(h.getInputStream()), StandardCharsets.UTF_8));
        } finally {
            h.disconnect();
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        if (in == null) return new byte[0];
        try (InputStream i = in) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = i.read(buf)) != -1) {
                b.write(buf, 0, r);
                if (b.size() > MAX_FILE + 65536) throw new IOException("Response too large");
            }
            return b.toByteArray();
        }
    }

    private static String enc(String s) {
        try {
            return URLEncoder.encode(s == null ? "" : s, "UTF-8");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Dropbox-API-Arg must be ASCII: escape everything else as \\uXXXX. */
    static String asciiJson(String json) {
        StringBuilder b = new StringBuilder(json.length());
        for (int i = 0; i < json.length(); i++) {
            char ch = json.charAt(i);
            if (ch < 0x80) b.append(ch);
            else b.append(String.format("\\u%04x", (int) ch));
        }
        return b.toString();
    }
}
