package app.cliphop;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Toast;

import java.util.List;

/**
 * Invisible activity behind the notification's "Copy again" button. Copying from a
 * visible activity always works, even on devices that are strict about background apps.
 */
public class CopyActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        List<Prefs.Clip> h = Prefs.history(this);
        if (!h.isEmpty() && Clips.copy(this, h.get(0).text)) {
            Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
        }
        finish();
        overridePendingTransition(0, 0);
    }
}
