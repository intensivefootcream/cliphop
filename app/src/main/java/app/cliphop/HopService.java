package app.cliphop;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

/**
 * Foreground service that keeps ClipHop ready: the local receiver for Wi-Fi mode and the
 * Dropbox watcher for Anywhere mode. A visible notification keeps One UI from stopping it.
 */
public class HopService extends Service {
    static final String ACTION_STOP = "app.cliphop.STOP";
    private static final String CHANNEL = "listening";
    private static final int NOTIF_ID = 1;

    static volatile HopService instance;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private WifiManager.WifiLock wifiLock;
    private ConnectivityManager.NetworkCallback netCallback;

    static void start(Context c) {
        c.startForegroundService(new Intent(c, HopService.class));
    }

    static void stop(Context c) {
        Prefs.setOn(c, false);
        HopService s = instance;
        if (s != null) s.shutdown();
        else {
            LocalServer.stop();
            Dropbox.stopWatching();
        }
        Prefs.refreshTile(c);
    }

    /** Re-reads the settings (modes switched on/off) while running. */
    static void apply(Context c) {
        HopService s = instance;
        if (s != null) s.handler.post(s::applySettings);
    }

    static void refreshNotification(Context c) {
        HopService s = instance;
        if (s != null) s.handler.post(s::updateNotification);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL, getString(R.string.channel_listening),
                NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification n = buildNotification();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, n);
        }
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stop(this);
            return START_NOT_STICKY;
        }
        Prefs.setOn(this, true);
        applySettings();
        Prefs.refreshTile(this);
        return START_STICKY;
    }

    private void applySettings() {
        if (!Prefs.isOn(this)) return;
        boolean wifi = Prefs.wifiMode(this);
        boolean cloud = Prefs.cloudMode(this) && Dropbox.linked(this);

        if (wifi) {
            LocalServer.ensure(this, true);
            holdWifi(true);
            watchNetwork(true);
        } else {
            LocalServer.stop();
            holdWifi(false);
            watchNetwork(false);
        }
        if (cloud) Dropbox.startWatching(this);
        else Dropbox.stopWatching();

        if (!wifi && !cloud) {
            stop(this); // nothing to do
            return;
        }
        updateNotification();
    }

    private void shutdown() {
        LocalServer.stop();
        Dropbox.stopWatching();
        holdWifi(false);
        watchNetwork(false);
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        instance = null;
        LocalServer.stop();
        Dropbox.stopWatching();
        holdWifi(false);
        watchNetwork(false);
        Prefs.refreshTile(this);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    // ---------- Keep Wi-Fi awake and follow address changes ----------

    @SuppressWarnings("deprecation")
    private void holdWifi(boolean hold) {
        if (hold) {
            if (wifiLock == null) {
                WifiManager wm = getApplicationContext().getSystemService(WifiManager.class);
                wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "ClipHop:wifi");
                wifiLock.setReferenceCounted(false);
            }
            if (!wifiLock.isHeld()) wifiLock.acquire();
        } else if (wifiLock != null && wifiLock.isHeld()) {
            wifiLock.release();
        }
    }

    private void watchNetwork(boolean on) {
        ConnectivityManager cm = getSystemService(ConnectivityManager.class);
        if (on && netCallback == null) {
            netCallback = new ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(Network network) { refreshNotification(HopService.this); }
                @Override public void onLost(Network network) { refreshNotification(HopService.this); }
                @Override public void onLinkPropertiesChanged(Network n, android.net.LinkProperties lp) {
                    refreshNotification(HopService.this);
                }
            };
            try { cm.registerDefaultNetworkCallback(netCallback); } catch (Exception ignored) { netCallback = null; }
        } else if (!on && netCallback != null) {
            try { cm.unregisterNetworkCallback(netCallback); } catch (Exception ignored) { }
            netCallback = null;
        }
    }

    // ---------- Notification ----------

    private void updateNotification() {
        if (instance == null) return;
        try {
            getSystemService(NotificationManager.class).notify(NOTIF_ID, buildNotification());
        } catch (SecurityException ignored) { }
    }

    private Notification buildNotification() {
        StringBuilder text = new StringBuilder();
        if (Prefs.wifiMode(this)) {
            String err = LocalServer.error();
            text.append(err != null ? err : getString(R.string.notif_wifi, Net.bestAddress(this)));
        }
        if (Prefs.cloudMode(this) && Dropbox.linked(this)) {
            if (text.length() > 0) text.append(" · ");
            String s = Dropbox.status();
            text.append(s.isEmpty() ? getString(R.string.dbx_connecting) : s);
        }
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, HopService.class).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(this, CHANNEL);
        if (Build.VERSION.SDK_INT >= 31) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        return b.setSmallIcon(R.drawable.ic_tile)
                .setContentTitle(getString(R.string.notif_title))
                .setContentText(text.toString())
                .setContentIntent(open)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_SERVICE)
                .addAction(new Notification.Action.Builder(null, getString(R.string.turn_off), stop).build())
                .build();
    }
}
