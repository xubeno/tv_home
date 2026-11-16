package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class StaticAppBannersTest {
    @Test public void nativeArtIsOnlyOverriddenByExplicitOptIn() throws Exception {
        StaticAppBanners off = new StaticAppBanners(new JSONObject("{\"static_banner_overrides\":[\"app.test\"]}"));
        assertFalse(off.enabled);
        assertFalse(off.replaceNative("app.test"));
        StaticAppBanners on = new StaticAppBanners(new JSONObject("{\"static_banner_fallback\":true,\"static_banner_overrides\":[\"app.test\"]}"));
        assertTrue(on.replaceNative("app.test"));
        assertFalse(on.replaceNative("native.banner.app"));
    }

    @Test public void coverIsBoundedStaticBitmapAndDoesNotChangeSourceIconBounds() {
        ColorDrawable icon = new ColorDrawable(Color.RED);
        Rect original = new Rect(2, 3, 8, 9); icon.setBounds(original);
        StaticAppBanners style = new StaticAppBanners(null);
        BitmapDrawable result = (BitmapDrawable) style.render(RuntimeEnvironment.getApplication(), "app.example", "电视应用", icon);
        Bitmap image = result.getBitmap();
        assertEquals(480, image.getWidth());
        assertEquals(270, image.getHeight());
        assertTrue(image.getAllocationByteCount() <= 520000);
        assertEquals(original, icon.getBounds());
    }
}
