package com.gathin.tvhome;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class WallpaperImagesActivityTest {
    @Test public void customBrowserDoesNotLaunchSystemGalleryAndCancelKeepsSavedWallpaper() {
        Context c=RuntimeEnvironment.getApplication();
        SharedPreferences prefs=c.getSharedPreferences(com.gathin.tvhome.Config.SETTINGS_NAME,0);
        prefs.edit().putString(com.gathin.tvhome.Config.WALLPAPER_CHOICE_KEY,"local:preset-mist-v1.jpg")
                .putInt(StaticWallpapers.DIM_KEY,15).commit();
        Map<String,?> before=new HashMap<>(prefs.getAll());
        try(ActivityController<WallpaperImagesActivity> controller=Robolectric.buildActivity(WallpaperImagesActivity.class).setup()) {
            WallpaperImagesActivity activity=controller.get();
            assertNotNull(activity.findViewById(R.id.wgPreview));
            assertNull(Shadows.shadowOf(activity).getNextStartedActivityForResult());
            activity.findViewById(R.id.wgBack).performClick();
            assertTrue(activity.isFinishing());
            assertEquals(Activity.RESULT_CANCELED,Shadows.shadowOf(activity).getResultCode());
            assertEquals(before,prefs.getAll());
        }
    }
}
