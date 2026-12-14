package app.cliphop;

import android.app.PendingIntent;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.util.Log;

/** Quick Settings tile: tap to start or stop listening, long-press to open the app. */
public class HopTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        refresh();
    }

    @Override
    public void onTileAdded() {
        super.onTileAdded();
        refresh();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (Prefs.isOn(this)) {
            HopService.stop(this);
            refresh();
            return;
        }
        if (isLocked()) unlockAndRun(this::turnOn);
        else turnOn();
    }

    private void turnOn() {
        try {
            Prefs.setOn(this, true);
            HopService.start(this);
            refresh();
        } catch (Exception e) {
            // Some Android versions block starting the service from the tile.
            Log.i("ClipHop", "Direct start blocked, using helper activity", e);
            Prefs.setOn(this, false);
            Intent i = new Intent(this, ToggleActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this, 0, i,
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            } else {
                //noinspection deprecation
                startActivityAndCollapse(i);
            }
        }
    }

    private void refresh() {
        Tile t = getQsTile();
        if (t == null) return;
        boolean on = Prefs.isOn(this);
        t.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setLabel(getString(R.string.tile_label));
        t.setIcon(Icon.createWithResource(this, R.drawable.ic_tile));
        t.setSubtitle(getString(on ? R.string.tile_on : R.string.off));
        if (Build.VERSION.SDK_INT >= 30) {
            t.setStateDescription(getString(on ? R.string.on : R.string.off));
        }
        t.updateTile();
    }
}
