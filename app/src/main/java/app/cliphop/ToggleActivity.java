package app.cliphop;

import android.app.Activity;
import android.os.Bundle;

/** Invisible, instantly-closing activity used by the tile when Android blocks a direct start. */
public class ToggleActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Prefs.isOn(this)) {
            HopService.stop(this);
        } else {
            Prefs.setOn(this, true);
            HopService.start(this);
        }
        finish();
        overridePendingTransition(0, 0);
    }
}
