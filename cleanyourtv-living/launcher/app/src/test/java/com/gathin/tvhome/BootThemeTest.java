package com.gathin.tvhome;

import android.content.Context;
import android.content.ContextWrapper;
import android.os.Environment;
import java.io.File;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowEnvironment;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class BootThemeTest {
    @Test public void mountedWithoutAppDirectoryKeepsThemeChoicesWallpaperAndBanners() throws Exception {
        Context base = RuntimeEnvironment.getApplication();
        Context early = new ContextWrapper(base) {
            @Override public File getExternalFilesDir(String type) { return null; }
        };
        ShadowEnvironment.setExternalStorageState(Environment.MEDIA_MOUNTED);
        File overlay = new File(base.getFilesDir(), com.gathin.tvhome.Config.FILE_NAME);
        Files.write(overlay.toPath(), ("{\"columns\":5,\"animations\":false,\"early_boot_theme_cache\":true,"
                + "\"static_banner_fallback\":true}").getBytes(StandardCharsets.UTF_8));
        File wallpaper = new File(base.getFilesDir(), BootTheme.WALLPAPER);
        Files.write(wallpaper.toPath(), new byte[]{1, 2, 3});
        base.getSharedPreferences(com.gathin.tvhome.Config.SETTINGS_NAME, 0).edit().putInt("columns", 6).commit();
        com.gathin.tvhome.Config cfg = com.gathin.tvhome.Config.load(early);
        assertEquals(6, cfg.columns);
        assertFalse(cfg.animations);
        assertEquals(wallpaper, cfg.wallpaper);
        assertTrue(overlay.exists());
        assertTrue(StaticAppBanners.load(early).enabled);
        assertFalse(BootTheme.storageReady(null, true));
    }

    @Test public void cachesStaticWallpaperAndHonorsExplicitRemoval() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        File source = new File(c.getExternalFilesDir(null), "wallpaper.jpg");
        byte[] bytes = {9, 8, 7, 6}; Files.write(source.toPath(), bytes);
        assertEquals(source, BootTheme.wallpaper(c, source, true, true));
        File cached = BootTheme.wallpaper(c, null, false, true);
        assertNotNull(cached); assertArrayEquals(bytes, Files.readAllBytes(cached.toPath()));
        assertTrue(source.delete());
        assertNull(BootTheme.wallpaper(c, source, true, true));
        assertNull(BootTheme.wallpaper(c, null, false, true));
    }

    @Test public void wallpaperFallbackIsOptIn() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Files.write(new File(c.getFilesDir(), BootTheme.WALLPAPER).toPath(), new byte[]{1});
        assertNull(BootTheme.wallpaper(c, null, false, false));
    }
}
