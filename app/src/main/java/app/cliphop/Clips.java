package app.cliphop;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.PersistableBundle;
import android.util.Log;

import org.json.JSONObject;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Turns whatever the iPhone sent into text and puts it on the Android clipboard. */
final class Clips {
    static final String ACTION_CHANGED = "app.cliphop.CHANGED";
    static final String CHANNEL_CLIPS = "clips";
    static final int NOTIF_CLIP = 2;
    private static final String TAG = "ClipHop";
    private static Handler main;

    private Clips() { }

    /** Called from network threads when a clip arrives. Safe to call from any thread. */
    static void deliver(Context ctx, String text, String source) {
        final Context c = ctx.getApplicationContext();
        if (text == null) return;
        final String clip = trimTrailingNewline(text);
        if (clip.isEmpty()) return;
        Prefs.addHistory(c, clip, source);
        mainHandler().post(() -> {
            boolean copied = copy(c, clip);
            notifyClip(c, clip, source, copied);
            c.sendBroadcast(new Intent(ACTION_CHANGED).setPackage(c.getPackageName()));
        });
    }

    private static synchronized Handler mainHandler() {
        if (main == null) main = new Handler(Looper.getMainLooper());
        return main;
    }

    /** Writing to the clipboard is allowed from the background; reading is not (Android 10+). */
    static boolean copy(Context c, String text) {
        try {
            ClipboardManager cm = c.getSystemService(ClipboardManager.class);
            ClipData data = ClipData.newPlainText("ClipHop", text);
            PersistableBundle extras = new PersistableBundle();
            extras.putBoolean(ClipDescription.EXTRA_IS_REMOTE_DEVICE, true);
            data.getDescription().setExtras(extras);
            cm.setPrimaryClip(data);
            return true;
        } catch (Exception e) {
            Log.w(TAG, "Could not set clipboard", e);
            return false;
        }
    }

    private static void notifyClip(Context c, String text, String source, boolean copied) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL_CLIPS,
                c.getString(R.string.channel_clips), NotificationManager.IMPORTANCE_DEFAULT));
        String preview = text.length() > 400 ? text.substring(0, 400) + "…" : text;
        PendingIntent open = PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent again = PendingIntent.getActivity(c, 1,
                new Intent(c, CopyActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        String title = c.getString(copied ? R.string.notif_clip_copied : R.string.notif_clip_tap, source);
        Notification n = new Notification.Builder(c, CHANNEL_CLIPS)
                .setSmallIcon(R.drawable.ic_tile)
                .setContentTitle(title)
                .setContentText(preview)
                .setStyle(new Notification.BigTextStyle().bigText(preview))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setTimeoutAfter(60_000)
                .setCategory(Notification.CATEGORY_STATUS)
                .addAction(new Notification.Action.Builder(null,
                        c.getString(R.string.copy_again), again).build())
                .build();
        try {
            nm.notify(NOTIF_CLIP, n);
        } catch (SecurityException ignored) { } // notifications not allowed
    }

    // ---------- Decoding what the iPhone sent ----------

    /**
     * Extracts the clip text from an HTTP body. Accepts a JSON body ({"text": ...}),
     * a form body (text=...), a multipart form or plain raw text, so the Shortcut
     * works whichever "Request Body" type was picked.
     */
    static String fromBody(byte[] body, String contentType) {
        String ct = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        String s = new String(body, StandardCharsets.UTF_8);
        try {
            if (ct.startsWith("application/json") || (ct.isEmpty() && s.trim().startsWith("{"))) {
                JSONObject o = new JSONObject(s);
                for (String k : new String[]{"text", "clip", "clipboard", "Clipboard"}) {
                    if (o.has(k)) return o.optString(k);
                }
                return s;
            }
            if (ct.startsWith("application/x-www-form-urlencoded")) {
                for (String pair : s.split("&")) {
                    int eq = pair.indexOf('=');
                    String k = eq < 0 ? pair : pair.substring(0, eq);
                    if (k.equals("text") || k.equals("clip")) {
                        return URLDecoder.decode(eq < 0 ? "" : pair.substring(eq + 1), "UTF-8");
                    }
                }
                return URLDecoder.decode(s, "UTF-8");
            }
            if (ct.startsWith("multipart/")) {
                String part = firstPart(s, boundary(contentType));
                if (part != null) return part;
            }
        } catch (Exception e) {
            Log.w(TAG, "Body was not in the expected format; using it as plain text", e);
        }
        return stripMultipart(s);
    }

    /** Text from a file in Dropbox. Undoes a multipart wrapper if the Shortcut added one. */
    static String fromFile(byte[] bytes) {
        int start = 0;
        if (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB && (bytes[2] & 0xFF) == 0xBF) {
            start = 3; // UTF-8 byte-order mark
        }
        String s = new String(bytes, start, bytes.length - start, StandardCharsets.UTF_8);
        return stripMultipart(s);
    }

    /** True when the bytes look like text rather than an image or other binary file. */
    static boolean looksLikeText(byte[] b) {
        int n = Math.min(b.length, 4096);
        for (int i = 0; i < n; i++) {
            if (b[i] == 0) return false;
        }
        return true;
    }

    private static String boundary(String contentType) {
        for (String p : contentType.split(";")) {
            p = p.trim();
            if (p.toLowerCase(Locale.ROOT).startsWith("boundary=")) {
                String b = p.substring(9);
                if (b.startsWith("\"") && b.endsWith("\"") && b.length() >= 2) b = b.substring(1, b.length() - 1);
                return b;
            }
        }
        return null;
    }

    /** If s is a multipart body (starts with --boundary), returns its first part's content. */
    private static String stripMultipart(String s) {
        if (!s.startsWith("--")) return s;
        int eol = s.indexOf("\r\n");
        if (eol < 3 || eol > 200) return s;
        String b = s.substring(2, eol);
        if (b.contains(" ")) return s;
        String part = firstPart(s, b);
        return part == null ? s : part;
    }

    private static String firstPart(String s, String boundary) {
        if (boundary == null || boundary.isEmpty()) return null;
        String delim = "--" + boundary;
        int start = s.indexOf(delim);
        if (start < 0) return null;
        int headersEnd = s.indexOf("\r\n\r\n", start);
        if (headersEnd < 0) return null;
        int end = s.indexOf("\r\n" + delim, headersEnd + 4);
        if (end < 0) end = s.length();
        return s.substring(headersEnd + 4, end);
    }

    private static String trimTrailingNewline(String s) {
        // Shortcuts sometimes adds one trailing newline; keep everything else exactly as sent.
        if (s.endsWith("\r\n")) return s.substring(0, s.length() - 2);
        if (s.endsWith("\n")) return s.substring(0, s.length() - 1);
        return s;
    }
}
