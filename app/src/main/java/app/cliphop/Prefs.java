package app.cliphop;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.service.quicksettings.TileService;

import org.json.JSONArray;
import org.json.JSONObject;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

/** Everything ClipHop remembers, kept only on this device. */
final class Prefs {
    static final int PORT = 8765;
    static final int HISTORY_MAX = 25;
    private static final int HISTORY_TEXT_MAX = 20_000;
    private static final String ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789";
    private static final SecureRandom RNG = new SecureRandom();

    private Prefs() { }

    static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("cliphop", Context.MODE_PRIVATE);
    }

    // ---------- On / off and modes ----------

    static boolean isOn(Context c) { return sp(c).getBoolean("on", false); }
    static void setOn(Context c, boolean on) { sp(c).edit().putBoolean("on", on).apply(); }

    static boolean wifiMode(Context c) { return sp(c).getBoolean("wifi", true); }
    static void setWifiMode(Context c, boolean v) { sp(c).edit().putBoolean("wifi", v).apply(); }

    static boolean cloudMode(Context c) { return sp(c).getBoolean("cloud", false); }
    static void setCloudMode(Context c, boolean v) { sp(c).edit().putBoolean("cloud", v).apply(); }

    // ---------- Wi-Fi pairing token ----------

    /** The secret the iPhone Shortcut sends with every clip on the local network. */
    static String token(Context c) {
        String t = sp(c).getString("token", null);
        if (t == null) {
            t = random(20);
            sp(c).edit().putString("token", t).apply();
        }
        return t;
    }

    static void newToken(Context c) {
        sp(c).edit().putString("token", random(20)).apply();
    }

    static String random(int n) {
        StringBuilder b = new StringBuilder(n);
        for (int i = 0; i < n; i++) b.append(ALPHABET.charAt(RNG.nextInt(ALPHABET.length())));
        return b.toString();
    }

    // ---------- Dropbox ----------

    static String appKey(Context c) {
        String k = sp(c).getString("dbx_key", "");
        if (k.isEmpty()) k = BuildConfig.DROPBOX_APP_KEY;
        return k == null ? "" : k.trim();
    }

    static void setAppKey(Context c, String k) {
        sp(c).edit().putString("dbx_key", k == null ? "" : k.trim()).apply();
    }

    static String str(Context c, String key) { return sp(c).getString(key, null); }
    static void put(Context c, String key, String v) { sp(c).edit().putString(key, v).apply(); }
    static long num(Context c, String key) { return sp(c).getLong(key, 0); }
    static void put(Context c, String key, long v) { sp(c).edit().putLong(key, v).apply(); }

    // ---------- History of received clips ----------

    static final class Clip {
        final String text;
        final String source;
        final long at;

        Clip(String text, String source, long at) {
            this.text = text;
            this.source = source;
            this.at = at;
        }
    }

    static synchronized void addHistory(Context c, String text, String source) {
        try {
            JSONArray old = new JSONArray(sp(c).getString("history", "[]"));
            JSONArray now = new JSONArray();
            JSONObject o = new JSONObject();
            o.put("t", text.length() > HISTORY_TEXT_MAX ? text.substring(0, HISTORY_TEXT_MAX) : text);
            o.put("s", source);
            o.put("at", System.currentTimeMillis());
            now.put(o);
            for (int i = 0; i < old.length() && now.length() < HISTORY_MAX; i++) {
                JSONObject e = old.getJSONObject(i);
                if (!e.optString("t").equals(text)) now.put(e); // no duplicates
            }
            sp(c).edit().putString("history", now.toString()).apply();
        } catch (Exception ignored) {
            sp(c).edit().remove("history").apply();
        }
    }

    static synchronized List<Clip> history(Context c) {
        List<Clip> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("history", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject e = a.getJSONObject(i);
                out.add(new Clip(e.optString("t"), e.optString("s"), e.optLong("at")));
            }
        } catch (Exception ignored) { }
        return out;
    }

    static void clearHistory(Context c) { sp(c).edit().remove("history").apply(); }

    static void refreshTile(Context c) {
        try {
            TileService.requestListeningState(c, new ComponentName(c, HopTileService.class));
        } catch (Exception ignored) { }
    }
}
