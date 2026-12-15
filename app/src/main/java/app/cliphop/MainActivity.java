package app.cliphop;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.StatusBarManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.text.format.DateUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import io.nayuki.qrcodegen.QrCode;

import java.util.List;

/** Main screen: on/off, the two modes, iPhone setup (QR code), recent clips and setup checklist. */
public class MainActivity extends Activity {
    static final int ACCENT = 0xFF1FA68C;   // ClipHop mint
    private static final int INK = 0xFF172B3A;
    private static final int OK = 0xFF2E9E5B;
    private static final int WARN = 0xFFD9822B;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            refresh();
            handler.postDelayed(this, 2000);
        }
    };
    private final BroadcastReceiver changed = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { refresh(); }
    };

    private TextView status, sub, dbxState, setupHint, stepTitle;
    private Button toggle, dbxButton, shareLink, newCode, stepBtn1, stepBtn2;
    private int step = 1;
    private Switch wifiSwitch, cloudSwitch;
    private ImageView qr;
    private LinearLayout history;
    private Row notifRow, batteryRow, tileRow;
    private String qrFor;
    private int historyStamp = -1;
    private boolean updating;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildUi());
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Coming back from the Dropbox sign-in: start the service if Android didn't let it start then.
        if (Prefs.isOn(this) && HopService.instance == null) HopService.start(this);
        registerReceiver(changed, new IntentFilter(Clips.ACTION_CHANGED), Context.RECEIVER_NOT_EXPORTED);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(ticker);
        unregisterReceiver(changed);
        super.onPause();
    }

    // ---------------- UI ----------------

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(24);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        // Keep the content a comfortable width on a big tablet / DeX window.
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        colLp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(column, colLp);
        column.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int max = dp(560);
            if (r - l > max) {
                ViewGroup.LayoutParams p = v.getLayoutParams();
                p.width = max;
                v.setLayoutParams(p);
            }
        });

        column.addView(text(getString(R.string.app_name), 28, true));
        TextView tagline = text(getString(R.string.tagline), 15, false);
        tagline.setAlpha(0.7f);
        column.addView(tagline);

        // Status card
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(20), dp(24), dp(20), dp(24));
        card.setBackground(rounded(0x221FA68C, dp(20)));
        status = text("", 24, true);
        status.setGravity(Gravity.CENTER);
        sub = text("", 15, false);
        sub.setGravity(Gravity.CENTER);
        sub.setAlpha(0.75f);
        toggle = new Button(this);
        toggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        toggle.setAllCaps(false);
        toggle.setTextColor(Color.WHITE);
        toggle.setPadding(dp(32), dp(14), dp(32), dp(14));
        toggle.setOnClickListener(v -> onToggle());
        card.addView(status);
        card.addView(sub, lp(0, dp(4)));
        card.addView(toggle, lpWrap(dp(20)));
        column.addView(card, lp(0, dp(16)));

        // Modes
        column.addView(section(getString(R.string.modes_header)));
        TextView intro = text(getString(R.string.modes_intro), 14, false);
        intro.setAlpha(0.75f);
        column.addView(intro, lp(0, 0));
        wifiSwitch = modeSwitch(column, R.string.mode_wifi, R.string.mode_wifi_why);
        wifiSwitch.setOnCheckedChangeListener((b, on) -> {
            if (updating) return;
            Prefs.setWifiMode(this, on);
            HopService.apply(this);
            refresh();
        });
        cloudSwitch = modeSwitch(column, R.string.mode_cloud, R.string.mode_cloud_why);
        cloudSwitch.setOnCheckedChangeListener((b, on) -> {
            if (updating) return;
            if (on && !Dropbox.linked(this)) {
                setChecked(cloudSwitch, false);
                connectDropbox();
                return;
            }
            Prefs.setCloudMode(this, on);
            if (on && !Prefs.isOn(this)) {
                Prefs.setOn(this, true);
                HopService.start(this);
            }
            HopService.apply(this);
            refresh();
        });
        LinearLayout dbxRow = new LinearLayout(this);
        dbxRow.setGravity(Gravity.CENTER_VERTICAL);
        dbxState = text("", 14, false);
        dbxState.setAlpha(0.75f);
        dbxRow.addView(dbxState, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        dbxButton = new Button(this);
        dbxButton.setAllCaps(false);
        dbxButton.setOnClickListener(v -> {
            if (Dropbox.linked(this)) confirmDisconnect();
            else connectDropbox();
        });
        dbxRow.addView(dbxButton);
        lastBox.addView(dbxRow, lp(0, dp(6)));
        Button ownKey = new Button(this, null, android.R.attr.borderlessButtonStyle);
        ownKey.setAllCaps(false);
        ownKey.setText(R.string.own_key_link);
        ownKey.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        ownKey.setTextColor(ACCENT);
        ownKey.setOnClickListener(v -> askAppKey(false));
        LinearLayout.LayoutParams okLp = lpWrap(0);
        okLp.gravity = Gravity.START;
        lastBox.addView(ownKey, okLp);

        // iPhone setup in two steps: ① get the Shortcut, ② pair it by scanning a code
        column.addView(section(getString(R.string.iphone_header)));
        LinearLayout tabs = new LinearLayout(this);
        stepBtn1 = stepButton(tabs, R.string.step1_tab, 1);
        stepBtn2 = stepButton(tabs, R.string.step2_tab, 2);
        column.addView(tabs, lp(0, 0));
        LinearLayout qrCard = new LinearLayout(this);
        qrCard.setOrientation(LinearLayout.VERTICAL);
        qrCard.setGravity(Gravity.CENTER_HORIZONTAL);
        qrCard.setPadding(dp(16), dp(18), dp(16), dp(18));
        qrCard.setBackground(rounded(0x14888888, dp(16)));
        stepTitle = text("", 18, true);
        stepTitle.setGravity(Gravity.CENTER);
        qrCard.addView(stepTitle, lp(0, 0));
        qr = new ImageView(this);
        qr.setBackgroundColor(Color.WHITE);
        qrCard.addView(qr, lpSize(dp(260), dp(14)));
        setupHint = text("", 15, false);
        setupHint.setGravity(Gravity.CENTER);
        qrCard.addView(setupHint, lp(0, dp(14)));
        shareLink = new Button(this);
        shareLink.setAllCaps(false);
        shareLink.setText(R.string.share_shortcut);
        shareLink.setOnClickListener(v -> shareShortcutLink());
        qrCard.addView(shareLink, lpWrap(dp(10)));
        newCode = new Button(this);
        newCode.setAllCaps(false);
        newCode.setText(R.string.new_code);
        newCode.setOnClickListener(v -> confirmNewCode());
        qrCard.addView(newCode, lpWrap(dp(10)));
        column.addView(qrCard, lp(0, dp(8)));

        // Recent clips
        LinearLayout histHead = new LinearLayout(this);
        histHead.setGravity(Gravity.BOTTOM);
        histHead.addView(section(getString(R.string.history_header)),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button clear = new Button(this);
        clear.setAllCaps(false);
        clear.setText(R.string.clear);
        clear.setOnClickListener(v -> { Prefs.clearHistory(this); refresh(); });
        histHead.addView(clear);
        column.addView(histHead);
        history = new LinearLayout(this);
        history.setOrientation(LinearLayout.VERTICAL);
        column.addView(history);

        // One-time setup
        column.addView(section(getString(R.string.setup_header)));
        if (Build.VERSION.SDK_INT >= 33) {
            notifRow = new Row(column, getString(R.string.perm_notif), getString(R.string.perm_notif_why),
                    () -> requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1));
        }
        batteryRow = new Row(column, getString(R.string.perm_battery), getString(R.string.perm_battery_why),
                this::askBattery);
        tileRow = new Row(column, getString(R.string.add_tile), getString(R.string.add_tile_why), this::addTile);

        TextView foot = text(getString(R.string.footer), 13, false);
        foot.setAlpha(0.6f);
        column.addView(foot, lp(0, dp(24)));
        return scroll;
    }

    private void refresh() {
        boolean on = Prefs.isOn(this);
        boolean linked = Dropbox.linked(this);
        boolean wifi = Prefs.wifiMode(this);
        boolean cloud = Prefs.cloudMode(this) && linked;
        String ip = Net.bestAddress(this);

        status.setText(on ? R.string.status_on : R.string.status_off);
        StringBuilder s = new StringBuilder();
        if (on) {
            String err = LocalServer.error();
            if (wifi) s.append(err != null ? err : getString(R.string.notif_wifi, ip));
            if (cloud) {
                if (s.length() > 0) s.append("\n");
                String ds = Dropbox.status();
                s.append(ds.isEmpty() ? getString(R.string.dbx_connecting) : ds);
            }
        } else {
            s.append(getString(R.string.status_off_sub));
        }
        sub.setText(s);
        toggle.setText(on ? R.string.turn_off : R.string.turn_on);
        toggle.setBackground(rounded(on ? 0xFF6B6B6B : ACCENT, dp(28)));

        setChecked(wifiSwitch, wifi);
        setChecked(cloudSwitch, cloud);
        dbxState.setText(linked ? getString(R.string.dbx_linked) : getString(R.string.dbx_not_linked));
        dbxButton.setText(linked ? R.string.disconnect : R.string.connect_dropbox);

        // iPhone setup
        boolean realLink = !BuildConfig.SHORTCUT_URL.isEmpty();
        String payload;
        styleStep(stepBtn1, step == 1);
        styleStep(stepBtn2, step == 2);
        if (step == 1) {
            payload = realLink ? BuildConfig.SHORTCUT_URL : BuildConfig.SHORTCUT_GUIDE_URL;
            stepTitle.setText(R.string.step1_title);
            setupHint.setText(realLink ? R.string.step1_hint : R.string.step1_hint_guide);
            shareLink.setVisibility(View.VISIBLE);
            newCode.setVisibility(View.GONE);
        } else {
            payload = SetupPage.pairingCode(this);
            stepTitle.setText(R.string.step2_title);
            setupHint.setText(payload != null ? R.string.step2_hint : R.string.setup_needs_mode);
            shareLink.setVisibility(View.GONE);
            newCode.setVisibility(payload != null ? View.VISIBLE : View.GONE);
        }
        if (payload != null) {
            if (!payload.equals(qrFor)) {
                qr.setImageBitmap(qrBitmap(payload));
                qrFor = payload;
            }
            qr.setAlpha(1f);
        } else {
            qr.setImageBitmap(null);
            qrFor = null;
            qr.setAlpha(0.15f);
        }

        renderHistory();

        if (notifRow != null) {
            notifRow.set(checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED);
        }
        batteryRow.set(getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()));
        tileRow.setNeutral(getString(R.string.add));
    }

    private void renderHistory() {
        List<Prefs.Clip> clips = Prefs.history(this);
        int stamp = clips.isEmpty() ? 0 : (int) (clips.get(0).at ^ clips.size());
        if (stamp == historyStamp) return;
        historyStamp = stamp;
        history.removeAllViews();
        if (clips.isEmpty()) {
            TextView none = text(getString(R.string.history_empty), 14, false);
            none.setAlpha(0.6f);
            history.addView(none);
            return;
        }
        for (Prefs.Clip c : clips) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(14), dp(10), dp(14), dp(10));
            row.setBackground(rounded(0x14888888, dp(14)));
            TextView t = text(c.text, 15, false);
            t.setMaxLines(3);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(t);
            TextView meta = text(c.source + " · "
                    + DateUtils.getRelativeTimeSpanString(c.at, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
                    + " · " + getString(R.string.tap_to_copy), 12, false);
            meta.setAlpha(0.6f);
            row.addView(meta);
            row.setOnClickListener(v -> {
                if (Clips.copy(this, c.text)) Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
            });
            history.addView(row, lp(0, dp(6)));
        }
    }

    // ---------------- Actions ----------------

    private void onToggle() {
        if (Prefs.isOn(this)) {
            HopService.stop(this);
        } else {
            if (!Prefs.wifiMode(this) && !(Prefs.cloudMode(this) && Dropbox.linked(this))) {
                Prefs.setWifiMode(this, true); // nothing chosen yet: Wi-Fi is the zero-setup mode
            }
            Prefs.setOn(this, true);
            HopService.start(this);
        }
        handler.postDelayed(this::refresh, 300);
        refresh();
    }

    private void connectDropbox() {
        if (Prefs.appKey(this).isEmpty()) {
            askAppKey(true);
            return;
        }
        // The browser comes back to http://localhost:8765/dropbox, answered by ClipHop itself.
        LocalServer.ensure(this, Prefs.isOn(this) && Prefs.wifiMode(this));
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Dropbox.authorizeUri(this)));
            Toast.makeText(this, R.string.dbx_browser_hint, Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, R.string.no_browser, Toast.LENGTH_LONG).show();
        }
    }

    private void shareShortcutLink() {
        String url = BuildConfig.SHORTCUT_URL.isEmpty() ? BuildConfig.SHORTCUT_GUIDE_URL : BuildConfig.SHORTCUT_URL;
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url);
        startActivity(Intent.createChooser(send, getString(R.string.share_shortcut)));
    }

    private Button stepButton(LinearLayout parent, int label, int which) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setOnClickListener(v -> { step = which; refresh(); });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(52), 1);
        p.setMargins(which == 1 ? 0 : dp(4), 0, which == 1 ? dp(4) : 0, 0);
        parent.addView(b, p);
        return b;
    }

    private void styleStep(Button b, boolean selected) {
        b.setBackgroundTintList(ColorStateList.valueOf(selected ? ACCENT : 0x33888888));
        b.setTextColor(selected ? Color.WHITE : sub.getCurrentTextColor());
        b.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
    }

    private void askAppKey(boolean thenConnect) {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setText(Prefs.sp(this).getString("dbx_key", ""));
        input.setHint(BuildConfig.DROPBOX_APP_KEY.isEmpty() ? "App key" : BuildConfig.DROPBOX_APP_KEY);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(input, lp(0, 0));
        new AlertDialog.Builder(this)
                .setTitle(R.string.own_key)
                .setMessage(R.string.own_key_why)
                .setView(box)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    String k = input.getText().toString().trim();
                    if (!k.equals(Prefs.appKey(this)) && Dropbox.linked(this)) Dropbox.unlink(this);
                    Prefs.setAppKey(this, k);
                    if (thenConnect && !Prefs.appKey(this).isEmpty()) connectDropbox();
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void confirmDisconnect() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.disconnect_title)
                .setMessage(R.string.disconnect_msg)
                .setPositiveButton(R.string.disconnect, (d, w) -> {
                    Dropbox.unlink(this);
                    HopService.apply(this);
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void confirmNewCode() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.new_code)
                .setMessage(R.string.new_code_msg)
                .setPositiveButton(R.string.new_code, (d, w) -> { Prefs.newToken(this); refresh(); })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void askBattery() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    private void addTile() {
        if (Build.VERSION.SDK_INT >= 33) {
            StatusBarManager sbm = getSystemService(StatusBarManager.class);
            sbm.requestAddTileService(new ComponentName(this, HopTileService.class),
                    getString(R.string.tile_label), Icon.createWithResource(this, R.drawable.ic_tile),
                    getMainExecutor(), result -> runOnUiThread(() -> {
                        int msg = (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED)
                                ? R.string.tile_already : (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED)
                                ? R.string.tile_added : R.string.tile_manual;
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                    }));
        } else {
            Toast.makeText(this, R.string.tile_manual, Toast.LENGTH_LONG).show();
        }
    }

    // ---------------- Little view helpers ----------------

    private static Bitmap qrBitmap(String text) {
        QrCode code = QrCode.encodeText(text, QrCode.Ecc.MEDIUM);
        int border = 3, scale = 8;
        int size = (code.size + border * 2) * scale;
        int[] px = new int[size * size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                boolean dark = code.getModule(x / scale - border, y / scale - border);
                px[y * size + x] = dark ? INK : Color.WHITE;
            }
        }
        return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888);
    }

    private LinearLayout lastBox;

    private Switch modeSwitch(LinearLayout parent, int label, int why) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(10), dp(14), dp(10));
        box.setBackground(rounded(0x14888888, dp(14)));
        Switch sw = new Switch(this);
        sw.setText(label);
        sw.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        sw.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        sw.setMinHeight(dp(48));
        sw.setThumbTintList(ColorStateList.valueOf(ACCENT));
        box.addView(sw);
        TextView w = text(getString(why), 13, false);
        w.setAlpha(0.7f);
        box.addView(w);
        parent.addView(box, lp(0, dp(8)));
        lastBox = box;
        return sw;
    }

    private void setChecked(Switch s, boolean v) {
        if (s.isChecked() == v) return;
        updating = true; // change the switch without running its listener
        s.setChecked(v);
        updating = false;
    }

    /** One line of the setup checklist: label + why + status button. */
    private final class Row {
        final Button button;

        Row(LinearLayout parent, String label, String why, Runnable action) {
            LinearLayout row = new LinearLayout(MainActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(12), dp(10), dp(12));
            row.setBackground(rounded(0x14888888, dp(14)));
            LinearLayout texts = new LinearLayout(MainActivity.this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(text(label, 16, true));
            TextView w = text(why, 13, false);
            w.setAlpha(0.7f);
            texts.addView(w);
            row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            button = new Button(MainActivity.this);
            button.setAllCaps(false);
            button.setMinWidth(dp(96));
            button.setOnClickListener(v -> action.run());
            row.addView(button);
            parent.addView(row, lp(0, dp(8)));
        }

        void set(boolean granted) {
            button.setText(granted ? getString(R.string.done) : getString(R.string.allow));
            button.setTextColor(Color.WHITE);
            button.setBackgroundTintList(ColorStateList.valueOf(granted ? OK : WARN));
        }

        void setNeutral(String label) {
            button.setText(label);
            button.setTextColor(Color.WHITE);
            button.setBackgroundTintList(ColorStateList.valueOf(ACCENT));
        }
    }

    private TextView text(String s, int sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private TextView section(String s) {
        TextView t = text(s, 14, true);
        t.setTextColor(ACCENT);
        t.setPadding(0, dp(28), 0, dp(6));
        return t;
    }

    private LinearLayout.LayoutParams lp(int left, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(left, top, 0, 0);
        return p;
    }

    private LinearLayout.LayoutParams lpSize(int size, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(size, size);
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.topMargin = top;
        return p;
    }

    private LinearLayout.LayoutParams lpWrap(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.topMargin = top;
        return p;
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
