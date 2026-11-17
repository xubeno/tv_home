package com.gathin.tvhome;

import android.content.SharedPreferences;
import android.view.View;
import android.widget.ViewFlipper;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class LauncherSettingsActivityTest {
    @Test public void categoriesAndRecreationPreservePreferencesAndWallpaperEntry() {
        try (ActivityController<LauncherSettingsActivity> controller =
                     Robolectric.buildActivity(LauncherSettingsActivity.class).setup()) {
            LauncherSettingsActivity activity = controller.get();
            SharedPreferences prefs = activity.getSharedPreferences(com.gathin.tvhome.Config.SETTINGS_NAME, 0);
            Map<String, ?> before = new HashMap<>(prefs.getAll());
            activity.findViewById(R.id.settingsAppearanceTab).requestFocus();
            assertEquals(1, ((ViewFlipper) activity.findViewById(R.id.settingsPages)).getDisplayedChild());
            activity.findViewById(R.id.settingsAppearanceTab).performClick();
            assertTrue(activity.findViewById(R.id.wallpaperChoice).hasFocus());
            activity.findViewById(R.id.wallpaperChoice).performClick();
            assertEquals(WallpaperActivity.class.getName(),
                    Shadows.shadowOf(activity).getNextStartedActivity().getComponent().getClassName());
            activity.findViewById(R.id.settingsSystemTab).requestFocus();
            controller.recreate();
            activity = controller.get();
            assertEquals(2, ((ViewFlipper) activity.findViewById(R.id.settingsPages)).getDisplayedChild());
            assertEquals(before, prefs.getAll());
            assertEquals(View.VISIBLE, activity.findViewById(R.id.tvSettingsChoice).getVisibility());
        }
    }
}
