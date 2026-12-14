package app.cliphop;

import android.content.Context;

import org.json.JSONObject;

/**
 * iPhone pairing. The shared "Hop to Android" Shortcut holds no personal codes: on its
 * first run it scans the pairing code shown in ClipHop and saves it on the iPhone
 * (iCloud Drive › Shortcuts › ClipHop.json). This class makes that code, and the tiny
 * pages the local server shows in a browser.
 */
final class SetupPage {
    private SetupPage() { }

    /**
     * The pairing code as JSON, for the QR code in step ②:
     * url + t for Same Wi-Fi, and k + r (app key, refresh token) when Dropbox is connected.
     * The Shortcut uses Dropbox whenever "r" is present, so it works on any network.
     * Returns null when neither mode can be used yet.
     */
    static String pairingCode(Context c) {
        String ip = Net.bestAddress(c);
        boolean wifi = Prefs.wifiMode(c) && !"?".equals(ip);
        String refresh = Prefs.str(c, "dbx_refresh");
        if (!wifi && refresh == null) return null;
        try {
            JSONObject o = new JSONObject();
            o.put("app", "ClipHop");
            o.put("v", 1);
            if (wifi) o.put("url", "http://" + ip + ":" + Prefs.PORT + "/clip");
            o.put("t", Prefs.token(c));
            if (refresh != null) {
                o.put("k", Prefs.appKey(c));
                o.put("r", refresh);
            }
            return o.toString().replace("\\/", "/"); // shorter QR, still valid JSON
        } catch (Exception e) {
            return null;
        }
    }

    static String message(String text) {
        return "<!doctype html><html><head><meta charset=utf-8><title>ClipHop</title>"
                + "<meta name=viewport content='width=device-width,initial-scale=1'>"
                + "<meta name=color-scheme content='light dark'>"
                + "<style>body{font:17px/1.45 -apple-system,system-ui,sans-serif;margin:0 auto;padding:24px;max-width:560px}"
                + ".card{background:rgba(127,127,127,.10);border-radius:16px;padding:14px 16px}</style>"
                + "</head><body><h1>📋 ClipHop</h1><div class=card>" + esc(text) + "</div></body></html>";
    }

    static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
