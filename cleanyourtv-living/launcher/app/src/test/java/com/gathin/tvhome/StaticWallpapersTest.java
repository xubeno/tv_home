package com.gathin.tvhome;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.ExifInterface;
import android.net.Uri;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import org.junit.Test;
import org.junit.Before;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class StaticWallpapersTest {
    @Before public void useRealImageValidation() {
        org.robolectric.shadows.ShadowBitmapFactory.setAllowInvalidImageData(false);
    }
    @Test public void folderBrowserAcceptsLocalPngButRejectsTraversalAndLowResolutionCacheDuplicates() throws Exception {
        Context c=RuntimeEnvironment.getApplication();File directory=StaticWallpapers.directory(c);directory.mkdirs();
        File picture=new File(directory,"my picture.png");
        Bitmap bitmap=Bitmap.createBitmap(32,18,Bitmap.Config.ARGB_8888);
        try(FileOutputStream output=new FileOutputStream(picture)){assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,output));}
        bitmap.recycle();
        Files.copy(picture.toPath(),new File(directory,"xiaomi-wallpaper_1_720p.jpg").toPath());
        assertEquals(picture,StaticWallpapers.resolve(c,"local:my picture.png"));
        assertNull(StaticWallpapers.resolve(c,"local:../my picture.png"));
        java.util.List<XiaomiWallpapers.Picture> listed=XiaomiWallpapers.localCollection(c);
        assertTrue(listed.stream().anyMatch(p->p.file.equals(picture)));
        assertFalse(listed.stream().anyMatch(p->p.file.getName().contains("_720p")));
    }
    @Test public void importedChoiceAndDimmingSurviveExternalStorageBeingUnavailable() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        // Sync the current theme before saving an on-TV choice, as the editor does.
        com.gathin.tvhome.Config.load(c);
        File file = new File(StaticWallpapers.directory(c), "import-test.jpg");
        file.getParentFile().mkdirs(); Files.write(file.toPath(), new byte[]{1, 2, 3});
        assertTrue(StaticWallpapers.apply(c, "local:import-test.jpg", 15));
        Context early = new ContextWrapper(c) { @Override public File getExternalFilesDir(String type) { return null; } };
        com.gathin.tvhome.Config loaded = com.gathin.tvhome.Config.load(early);
        assertEquals(file, loaded.wallpaper); assertTrue(loaded.wallpaperEnabled);
        assertEquals(15, loaded.wallpaperDim); assertEquals(1, loaded.wallpapers.size());
    }

    @Test public void invalidOrMissingLocalSelectionDoesNotOverwriteTheSavedWallpaper() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        SharedPreferences p = c.getSharedPreferences(com.gathin.tvhome.Config.SETTINGS_NAME, 0);
        p.edit().putString(com.gathin.tvhome.Config.WALLPAPER_CHOICE_KEY, "none").putInt(StaticWallpapers.DIM_KEY, 20).commit();
        assertNull(StaticWallpapers.resolve(c, "local:../outside.jpg"));
        assertFalse(StaticWallpapers.apply(c, "local:missing.jpg", 80));
        assertEquals("none", p.getString(com.gathin.tvhome.Config.WALLPAPER_CHOICE_KEY, null));
        assertEquals(20, p.getInt(StaticWallpapers.DIM_KEY, -1));
    }

    @Test public void decoderSampleCapsLargePhoneImages() {
        for (int[] size : new int[][]{{4032,3024},{12000,9000},{100,30000},{1920,1080},{3840,2160}}) {
            int s = StaticWallpapers.importSample(size[0], size[1]);
            assertTrue((long) ((size[0]+s-1)/s) * ((size[1]+s-1)/s) <= 8_400_000L);
            assertEquals(0, s & (s-1));
        }
    }

    @Test public void uhdPictureRetainsItsNativeResolutionOnImport() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        assertEquals(1, StaticWallpapers.importSample(3840,2160));
        File source = new File(c.getCacheDir(), "uhd-source.jpg");
        Bitmap original = Bitmap.createBitmap(3840,2160,Bitmap.Config.ARGB_8888);
        try (FileOutputStream output = new FileOutputStream(source)) { assertTrue(original.compress(Bitmap.CompressFormat.JPEG,90,output)); }
        original.recycle();
        File imported = StaticWallpapers.importImage(c,Uri.fromFile(source));
        BitmapFactory.Options bounds = new BitmapFactory.Options(); bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(imported.getPath(),bounds);
        assertEquals(3840,bounds.outWidth); assertEquals(2160,bounds.outHeight);
    }

    @Test public void badImageLeavesPreferencesAndPrivatePicturesAlone() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        File bad = new File(c.getCacheDir(), "bad-image.jpg"); Files.write(bad.toPath(), new byte[]{1,2,3});
        SharedPreferences p = c.getSharedPreferences(com.gathin.tvhome.Config.SETTINGS_NAME, 0);
        p.edit().putString(com.gathin.tvhome.Config.WALLPAPER_CHOICE_KEY, "none").commit();
        try { StaticWallpapers.importImage(c, Uri.fromFile(bad)); fail("Invalid image accepted"); }
        catch (java.io.IOException expected) { }
        assertEquals("none", p.getString(com.gathin.tvhome.Config.WALLPAPER_CHOICE_KEY, null));
        assertTrue(bad.exists());
    }

    @Test public void imageImportCopiesLocallyAndNormalizesOrientationWithoutApplying() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        File source = new File(c.getCacheDir(), "source.jpg");
        Bitmap original = Bitmap.createBitmap(240, 120, Bitmap.Config.ARGB_8888);
        try (FileOutputStream output = new FileOutputStream(source)) { assertTrue(original.compress(Bitmap.CompressFormat.JPEG, 90, output)); }
        original.recycle();
        ExifInterface exif = new ExifInterface(source.getPath());
        exif.setAttribute(ExifInterface.TAG_ORIENTATION, "6"); exif.saveAttributes();
        File imported = StaticWallpapers.importImage(c, Uri.fromFile(source));
        Bitmap result = BitmapFactory.decodeFile(imported.getPath());
        assertNotNull(result); assertEquals(120, result.getWidth()); assertEquals(68, result.getHeight()); result.recycle();
        assertTrue(source.delete()); assertTrue(imported.length() > 0);
        assertNull(c.getSharedPreferences(com.gathin.tvhome.Config.SETTINGS_NAME, 0).getString(com.gathin.tvhome.Config.WALLPAPER_CHOICE_KEY, null));
    }
}
