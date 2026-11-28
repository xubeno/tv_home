package com.gathin.tvhome;

import android.content.Intent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.Assume;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.robolectric.Shadows.shadowOf;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class TvStyleRoutingTest {
    @org.junit.Before public void disableLiveNetworkInUiTests() {
        org.robolectric.Shadows.shadowOf(org.robolectric.RuntimeEnvironment.getApplication())
                .denyPermissions(android.Manifest.permission.INTERNET);
    }

    @Test public void ordinaryBuildKeepsLegacyDesktopLifecycle() {
        Assume.assumeFalse(RuntimeEnvironment.getApplication().getResources().getBoolean(R.bool.tv_style_home_enabled));
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            assertNotNull(controller.get().findViewById(R.id.root));
            assertNull(controller.get().findViewById(R.id.ts_favorites));
            assertFalse(controller.get().isFinishing());
        }
    }

    @Test public void previewEntryCanCompleteLifecycleWithoutLegacyViews() {
        Assume.assumeTrue(RuntimeEnvironment.getApplication().getResources().getBoolean(R.bool.tv_style_home_enabled));
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        assertNotNull(activity.findViewById(R.id.ts_favorites));
        assertNull(shadowOf(activity).getNextStartedActivity());
        assertFalse(activity.isFinishing());
        controller.pause().stop().destroy();
    }
}
