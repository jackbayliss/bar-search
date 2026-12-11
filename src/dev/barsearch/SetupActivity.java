package dev.barsearch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;

/** Launcher icon: jumps straight to Accessibility settings, where "Bar Search" can be switched on. */
public class SetupActivity extends Activity {

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));

        finish();
    }
}
