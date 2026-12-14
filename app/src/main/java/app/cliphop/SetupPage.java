package app.cliphop;

import android.content.Context;
import android.text.TextUtils;

/**
 * The page the iPhone opens after scanning the QR code on the Android device. It is served by
 * that device itself over the local network and shows the exact values to put in the Shortcut,
 * each with a Copy button.
 */
final class SetupPage {
    private SetupPage() { }

    private static final String STYLE = "<meta name=viewport content='width=device-width,initial-scale=1'>"
            + "<meta name=color-scheme content='light dark'>"
            + "<style>"
            + ":root{--ink:#172B3A;--mint:#1FA68C;--sun:#F2A93B;--card:rgba(127,127,127,.10)}"
            + "body{font:17px/1.45 -apple-system,system-ui,sans-serif;margin:0;padding:20px;max-width:640px;margin:auto}"
            + "h1{font-size:26px;margin:.2em 0}h2{font-size:20px;margin:1.6em 0 .4em;color:var(--mint)}"
            + "h3{font-size:16px;margin:1.2em 0 .3em}"
            + ".card{background:var(--card);border-radius:16px;padding:14px 16px;margin:10px 0}"
            + "ol{padding-left:1.3em}li{margin:.45em 0}"
            + ".v{display:flex;gap:8px;align-items:center;margin:6px 0}"
            + ".v input{flex:1;min-width:0;font:15px ui-monospace,Menlo,monospace;padding:10px;border-radius:10px;"
            + "border:1px solid rgba(127,127,127,.4);background:transparent;color:inherit}"
            + "button{font:600 15px -apple-system,system-ui;padding:10px 14px;border:0;border-radius:10px;"
            + "background:var(--mint);color:#fff}"
            + "b.a{background:rgba(31,166,140,.15);padding:1px 6px;border-radius:6px}"
            + ".note{opacity:.75;font-size:15px}"
            + "</style>";

    private static final String SCRIPT = "<script>"
            + "function cp(id,btn){var e=document.getElementById(id);e.focus();e.select();"
            + "e.setSelectionRange(0,99999);var ok=false;"
            + "try{ok=document.execCommand('copy')}catch(x){}"
            + "btn.textContent=ok?'Copied ✓':'Select & copy';setTimeout(function(){btn.textContent='Copy'},1800)}"
            + "</script>";

    static String message(String text) {
        return "<!doctype html><html><head><meta charset=utf-8><title>ClipHop</title>" + STYLE + "</head><body>"
                + "<h1>📋 ClipHop</h1><div class=card>" + esc(text) + "</div></body></html>";
    }

    static String locked() {
        return message("This setup page needs the code from the QR in ClipHop on your Android device. "
                + "Open ClipHop there and scan the QR code again.");
    }

    static String html(Context c, String hostHeader) {
        String host = TextUtils.isEmpty(hostHeader) ? Net.bestAddress(c) + ":" + Prefs.PORT : hostHeader;
        String clipUrl = "http://" + host + "/clip";
        StringBuilder b = new StringBuilder(8192);
        b.append("<!doctype html><html><head><meta charset=utf-8><title>ClipHop setup</title>")
                .append(STYLE).append(SCRIPT).append("</head><body>")
                .append("<h1>📋 Set up ClipHop on your iPhone</h1>")
                .append("<p class=note>Build the Shortcut once in the <b>Shortcuts</b> app. ")
                .append("Keep this page open next to it and use the Copy buttons.</p>");

        // ---- Wi-Fi ----
        b.append("<h2>1 · Same Wi-Fi: “Hop to Android”</h2><div class=card><ol>")
                .append("<li>Open <b>Shortcuts</b>, tap <b>+</b>, and name it <b>Hop to Android</b>.</li>")
                .append("<li>Add the action <b class=a>Get Clipboard</b>.</li>")
                .append("<li>Add <b class=a>Get Contents of URL</b> and paste this as the URL:")
                .append(field("u", clipUrl)).append("</li>")
                .append("<li>Tap the <b>›</b> arrow on that action. Set <b>Method</b> to <b>POST</b>.</li>")
                .append("<li>Under <b>Headers</b>, tap <b>Add new header</b>. Key:")
                .append(field("hk", "X-ClipHop-Token")).append("Value:").append(field("hv", Prefs.token(c)))
                .append("</li>")
                .append("<li>Set <b>Request Body</b> to <b>JSON</b>. Tap <b>Add new field</b> → <b>Text</b>. ")
                .append("Key: <b>text</b>. For the value, tap it and choose the <b>Clipboard</b> variable.</li>")
                .append("<li>Optional: add <b class=a>Show Notification</b> with <b>Contents of URL</b> to see “✅ On your Android clipboard”.</li>")
                .append("<li>Run it once. When iOS asks to <b>find devices on your local network</b>, tap <b>Allow</b>.</li>")
                .append("</ol></div>");

        // ---- Dropbox ----
        b.append("<h2>2 · Anywhere: “Hop via Dropbox”</h2>");
        String refresh = Prefs.str(c, "dbx_refresh");
        if (refresh == null) {
            b.append("<div class=card>Connect Dropbox in ClipHop on your Android device first, then reload this page.</div>");
        } else {
            b.append("<p class=note>This sends the clip to the <b>Apps/ClipHop</b> folder in your own Dropbox. ")
                    .append("Your Android device picks it up and deletes it. The code below only opens that one folder.</p>")
                    .append("<div class=card><ol>")
                    .append("<li>New Shortcut, name it <b>Hop via Dropbox</b>.</li>")
                    .append("<li>Add <b class=a>Get Contents of URL</b>. URL:")
                    .append(field("t", "https://api.dropboxapi.com/oauth2/token"))
                    .append("Method <b>POST</b>, Request Body <b>Form</b>, with three <b>Text</b> fields:")
                    .append("<br><b>grant_type</b>").append(field("g", "refresh_token"))
                    .append("<b>refresh_token</b>").append(field("r", refresh))
                    .append("<b>client_id</b>").append(field("k", Prefs.appKey(c)))
                    .append("</li>")
                    .append("<li>Add <b class=a>Get Dictionary Value</b>: get <b>Value</b> for key ")
                    .append(field("ak", "access_token")).append(" in <b>Contents of URL</b>.</li>")
                    .append("<li>Add <b class=a>Get Clipboard</b>.</li>")
                    .append("<li>Add another <b class=a>Get Contents of URL</b>. URL:")
                    .append(field("up", "https://content.dropboxapi.com/2/files/upload"))
                    .append("Method <b>POST</b>. Add three headers:")
                    .append("<br><b>Authorization</b>: type <code>Bearer </code> (with a space), then insert the ")
                    .append("<b>Dictionary Value</b> variable.")
                    .append("<br><b>Dropbox-API-Arg</b>")
                    .append(field("da", "{\"path\":\"/clip.txt\",\"mode\":\"add\",\"autorename\":true}"))
                    .append("<b>Content-Type</b>").append(field("ct", "application/octet-stream"))
                    .append("Request Body <b>File</b>, and choose the <b>Clipboard</b> variable.</li>")
                    .append("<li>Optional: add <b class=a>Show Notification</b> “Sent to Android”.</li>")
                    .append("</ol></div>");
        }

        b.append("<h2>3 · Make it one tap</h2><div class=card><ul>")
                .append("<li><b>Back Tap:</b> Settings → Accessibility → Touch → Back Tap → Double Tap → your Shortcut.</li>")
                .append("<li><b>Action button</b> (iPhone 15 Pro and later): Settings → Action Button → Shortcut.</li>")
                .append("<li><b>Home Screen / Control Center:</b> add the Shortcut as an icon or a control.</li>")
                .append("</ul><p class=note>iOS lets a Shortcut read the clipboard only when you run it, ")
                .append("so there is always one tap on the iPhone. If iOS asks to paste each time: ")
                .append("<b>Settings → Apps → Shortcuts → Paste from Other Apps → Allow</b>.</p></div>")
                .append("</body></html>");
        return b.toString();
    }

    /**
     * Link to the static setup page on GitHub Pages, with this device's values after the "#".
     * Browsers never send the "#" part to a server, so the page works on any network
     * without anyone else seeing the codes. Returns null when there is nothing to set up yet.
     */
    static String onlineLink(Context c) {
        StringBuilder b = new StringBuilder(BuildConfig.SETUP_PAGE_URL).append("#v=1");
        String ip = Net.bestAddress(c);
        boolean wifi = Prefs.wifiMode(c) && !"?".equals(ip);
        String refresh = Prefs.str(c, "dbx_refresh");
        if (!wifi && refresh == null) return null;
        if (wifi) b.append("&h=").append(enc(ip + ":" + Prefs.PORT));
        b.append("&t=").append(enc(Prefs.token(c)));
        if (refresh != null) {
            b.append("&k=").append(enc(Prefs.appKey(c))).append("&r=").append(enc(refresh));
        }
        return b.toString();
    }

    private static String enc(String s) {
        try {
            return java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return s;
        }
    }

    private static int fieldCount;

    private static String field(String id, String value) {
        String fid = id + (fieldCount++);
        return "<div class=v><input id='" + fid + "' readonly value='" + esc(value) + "'>"
                + "<button onclick=\"cp('" + fid + "',this)\">Copy</button></div>";
    }

    static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
