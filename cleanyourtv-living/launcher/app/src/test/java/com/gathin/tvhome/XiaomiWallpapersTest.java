package com.gathin.tvhome;

import android.content.Context;
import java.io.File;
import java.nio.file.Files;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class XiaomiWallpapersTest {
    @Test public void originalCollectionExcludesTheDuplicateLowResolutionCopies() {
        int originals=0;
        for(String name:new String[]{"wallpaper_1","wallpaper_1_720p","wallpaper_2","wallpaper_2_720p",
                "wallpaper_3","wallpaper_3_720p","wallpaper_4","wallpaper_4_720p","wallpaper_5","wallpaper_5_720p"})
            if(XiaomiWallpapers.wallpaperName(name)) originals++;
        assertEquals(5,originals);
        assertFalse(XiaomiWallpapers.wallpaperName("../wallpaper_1"));
        assertFalse(XiaomiWallpapers.wallpaperName("wallpaper_select_icon"));
    }
    @Test public void browsingACachedNativePictureDoesNotApplyItAndSavedChoiceSurvivesReload() throws Exception {
        Context context=RuntimeEnvironment.getApplication();
        com.gathin.tvhome.Config.load(context);
        File file=new File(StaticWallpapers.directory(context),"xiaomi-wallpaper_1.jpg");file.getParentFile().mkdirs();
        Files.write(file.toPath(),new byte[]{1,2,3});
        XiaomiWallpapers.Picture picture=new XiaomiWallpapers.Picture(file,"one","raw/wallpaper_1",1920,1080);
        assertNull(context.getSharedPreferences(com.gathin.tvhome.Config.SETTINGS_NAME,0).getString(com.gathin.tvhome.Config.WALLPAPER_CHOICE_KEY,null));
        assertEquals(file,StaticWallpapers.resolve(context,picture.choice()));
        assertTrue(StaticWallpapers.apply(context,picture.choice(),15));
        com.gathin.tvhome.Config loaded=com.gathin.tvhome.Config.load(context);
        assertEquals(file,loaded.wallpaper);assertEquals(15,loaded.wallpaperDim);
    }
}
