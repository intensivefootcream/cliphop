package app.cliphop;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** After a reboot or an app update: start listening again if it was on. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Prefs.isOn(context)) return;
        try {
            HopService.start(context);
        } catch (Exception e) {
            Log.w("ClipHop", "Could not restart after boot", e);
        }
    }
}
