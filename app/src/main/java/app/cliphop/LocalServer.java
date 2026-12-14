package app.cliphop;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A tiny HTTP server on port 8765. It runs only on this device and only answers on the
 * local network: the iPhone Shortcut posts the clipboard to /clip, and the Dropbox
 * sign-in comes back to http://localhost:8765/dropbox.
 */
final class LocalServer {
    private static final String TAG = "ClipHop";
    private static final int MAX_BODY = 2 * 1024 * 1024;
    private static final int MAX_HEADER_LINE = 8 * 1024;

    private static LocalServer instance;

    private final Context app;
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private volatile boolean lanAllowed;
    private volatile boolean running = true;
    private volatile String error;
    private ServerSocket socket;

    /** Starts the server if it isn't running. lan=false means: answer this device only. */
    static synchronized LocalServer ensure(Context c, boolean lan) {
        if (instance == null || !instance.running) {
            instance = new LocalServer(c.getApplicationContext());
            instance.start();
        }
        instance.lanAllowed = lan;
        return instance;
    }

    static synchronized void stop() {
        if (instance != null) {
            instance.shutdown();
            instance = null;
        }
    }

    static synchronized boolean isRunning() {
        return instance != null && instance.running;
    }

    /** A message if the port could not be opened, otherwise null. */
    static synchronized String error() {
        return instance == null ? null : instance.error;
    }

    private LocalServer(Context app) {
        this.app = app;
    }

    private void start() {
        Thread t = new Thread(() -> {
            try {
                ServerSocket ss = new ServerSocket();
                ss.setReuseAddress(true);
                ss.bind(new InetSocketAddress(Prefs.PORT));
                synchronized (this) { socket = ss; }
                error = null;
                while (running) {
                    Socket s = ss.accept();
                    pool.execute(() -> handle(s));
                }
            } catch (IOException e) {
                if (running) {
                    Log.w(TAG, "Server stopped", e);
                    error = app.getString(R.string.server_port_busy, Prefs.PORT);
                    running = false;
                }
            }
        }, "ClipHop-server");
        t.setDaemon(true);
        t.start();
    }

    private synchronized void shutdown() {
        running = false;
        try {
            if (socket != null) socket.close();
        } catch (IOException ignored) { }
        pool.shutdownNow();
    }

    // ---------- One request ----------

    private void handle(Socket s) {
        try (Socket sock = s) {
            sock.setSoTimeout(20_000);
            boolean local = sock.getInetAddress().isLoopbackAddress();
            InputStream in = new BufferedInputStream(sock.getInputStream());
            OutputStream out = sock.getOutputStream();

            String requestLine = readLine(in);
            if (requestLine == null) return;
            String[] parts = requestLine.split(" ");
            if (parts.length < 2) { send(out, 400, "text/plain", "Bad request"); return; }
            String method = parts[0].toUpperCase(Locale.ROOT);
            Uri uri = Uri.parse("http://x" + parts[1]);
            String path = uri.getPath() == null ? "/" : uri.getPath();

            Map<String, String> headers = new HashMap<>();
            String line;
            while ((line = readLine(in)) != null && !line.isEmpty()) {
                int c = line.indexOf(':');
                if (c > 0) headers.put(line.substring(0, c).trim().toLowerCase(Locale.ROOT), line.substring(c + 1).trim());
            }

            if (!local && !lanAllowed) {
                send(out, 403, "text/plain", "ClipHop: Wi-Fi mode is off on your Android device.");
                return;
            }

            byte[] body;
            try {
                body = readBody(in, headers);
            } catch (TooLarge e) {
                send(out, 413, "text/plain", "ClipHop: that clip is too big (limit 2 MB).");
                return;
            }

            if (path.equals("/clip") && method.equals("POST")) {
                if (!tokenOk(headers, uri)) {
                    Thread.sleep(600); // slows down guessing
                    send(out, 401, "text/plain", "ClipHop: wrong pairing code. Scan the QR code in ClipHop on your Android device again.");
                    return;
                }
                String text = Clips.fromBody(body, headers.get("content-type"));
                if (text == null || text.isEmpty()) {
                    send(out, 400, "text/plain", "ClipHop: the clipboard was empty.");
                    return;
                }
                Clips.deliver(app, text, app.getString(R.string.source_wifi));
                send(out, 200, "text/plain; charset=utf-8", "✅ On your Android clipboard");
            } else if (path.equals("/setup") && method.equals("GET")) {
                if (!tokenOk(headers, uri)) {
                    send(out, 401, "text/html; charset=utf-8", SetupPage.locked());
                    return;
                }
                send(out, 200, "text/html; charset=utf-8", SetupPage.html(app, headers.get("host")));
            } else if (path.equals("/dropbox") && method.equals("GET")) {
                if (!local) { send(out, 403, "text/plain", "Forbidden"); return; }
                String result = Dropbox.handleCallback(app, uri.getQueryParameter("code"),
                        uri.getQueryParameter("state"), uri.getQueryParameter("error_description"));
                send(out, 200, "text/html; charset=utf-8", SetupPage.message(result));
            } else if (path.equals("/") && method.equals("GET")) {
                send(out, 200, "text/html; charset=utf-8", SetupPage.message("ClipHop is running on this device."));
            } else if (path.equals("/favicon.ico")) {
                send(out, 404, "text/plain", "");
            } else {
                send(out, 404, "text/plain", "Not found");
            }
        } catch (Exception e) {
            Log.d(TAG, "Request failed", e);
        }
    }

    private boolean tokenOk(Map<String, String> headers, Uri uri) {
        String expected = Prefs.token(app);
        String given = headers.get("x-cliphop-token");
        if (given == null) {
            String auth = headers.get("authorization");
            if (auth != null && auth.toLowerCase(Locale.ROOT).startsWith("bearer ")) given = auth.substring(7).trim();
        }
        if (given == null) given = uri.getQueryParameter("t");
        if (given == null) return false;
        return MessageDigest.isEqual(given.trim().getBytes(StandardCharsets.UTF_8),
                expected.getBytes(StandardCharsets.UTF_8));
    }

    // ---------- Tiny HTTP helpers ----------

    private static final class TooLarge extends IOException { }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') break;
            if (c != '\r') b.write(c);
            if (b.size() > MAX_HEADER_LINE) throw new IOException("Header too long");
        }
        if (c == -1 && b.size() == 0) return null;
        return b.toString("UTF-8");
    }

    private static byte[] readBody(InputStream in, Map<String, String> headers) throws IOException {
        String te = headers.get("transfer-encoding");
        if (te != null && te.toLowerCase(Locale.ROOT).contains("chunked")) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            while (true) {
                String sizeLine = readLine(in);
                if (sizeLine == null) break;
                int semi = sizeLine.indexOf(';');
                if (semi >= 0) sizeLine = sizeLine.substring(0, semi);
                int size = Integer.parseInt(sizeLine.trim(), 16);
                if (size == 0) {
                    String l;
                    while ((l = readLine(in)) != null && !l.isEmpty()) { } // trailers
                    break;
                }
                if (b.size() + size > MAX_BODY) throw new TooLarge();
                b.write(readExactly(in, size));
                readLine(in); // CRLF after the chunk
            }
            return b.toByteArray();
        }
        String cl = headers.get("content-length");
        if (cl == null) return new byte[0];
        int n = Integer.parseInt(cl.trim());
        if (n > MAX_BODY) throw new TooLarge();
        if (n <= 0) return new byte[0];
        return readExactly(in, n);
    }

    private static byte[] readExactly(InputStream in, int n) throws IOException {
        byte[] buf = new byte[n];
        int off = 0;
        while (off < n) {
            int r = in.read(buf, off, n - off);
            if (r < 0) throw new IOException("Body ended early");
            off += r;
        }
        return buf;
    }

    private static void send(OutputStream out, int code, String type, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        String reason = code == 200 ? "OK" : code == 400 ? "Bad Request" : code == 401 ? "Unauthorized"
                : code == 403 ? "Forbidden" : code == 404 ? "Not Found" : code == 413 ? "Payload Too Large" : "Error";
        String head = "HTTP/1.1 " + code + " " + reason + "\r\n"
                + "Content-Type: " + type + "\r\n"
                + "Content-Length: " + b.length + "\r\n"
                + "Cache-Control: no-store\r\n"
                + "Connection: close\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.US_ASCII));
        out.write(b);
        out.flush();
    }
}
