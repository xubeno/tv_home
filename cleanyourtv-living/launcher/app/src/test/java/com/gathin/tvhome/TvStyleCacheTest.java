package com.gathin.tvhome;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class TvStyleCacheTest {
    static TvStyleActivity.App app(String pkg, int color) {
        return new TvStyleActivity.App(pkg, "Saved " + pkg, new ComponentName(pkg, pkg + ".Main"), new ColorDrawable(color), "apk-version");
    }
    @Test public void privateSnapshotRestoresLaunchTargetsLabelsAndArtworkWithoutPackageScan() {
        Context c = RuntimeEnvironment.getApplication();
        TvStyleCache.write(c, Arrays.asList(app("test.saved.one", 0xffff0000), app("test.saved.two", 0xff00ff00)));
        List<TvStyleActivity.App> restored = TvStyleCache.read(c);
        assertEquals(2, restored.size());
        assertEquals("test.saved.one", restored.get(0).pkg);
        assertEquals("Saved test.saved.two", restored.get(1).label);
        assertEquals(new ComponentName("test.saved.two", "test.saved.two.Main"), restored.get(1).component);
        assertEquals("apk-version", restored.get(1).stamp);
        assertEquals(480, restored.get(0).art.getIntrinsicWidth());
        assertNotNull(restored.get(0).art.getConstantState());
    }
    @Test public void malformedSnapshotAndEscapingPackagesCannotReadUnrelatedFiles() throws Exception {
        Context c = RuntimeEnvironment.getApplication(); File file = new File(c.getFilesDir(), TvStyleCache.FILE);
        Files.write(file.toPath(), "broken".getBytes(StandardCharsets.UTF_8));
        assertTrue(TvStyleCache.read(c).isEmpty());
        TvStyleCache.write(c, Arrays.asList(app("../wallpaper", 0xffff0000), app("test.safe.app", 0xff00ff00)));
        assertEquals(1, TvStyleCache.read(c).size());
        new File(c.getFilesDir(), TvStyleCache.ART + "/test.safe.app.png").delete();
        assertTrue(TvStyleCache.read(c).isEmpty());
    }
    @Test public void freshEmptySnapshotReplacesOldAppsAndLeavesOwnerConfigurationAlone() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        File config = new File(c.getFilesDir(), "owner-settings.json"); Files.write(config.toPath(), new byte[]{7,8,9});
        TvStyleCache.write(c, Arrays.asList(app("test.saved.one", 0xffff0000)));
        TvStyleCache.write(c, java.util.Collections.emptyList());
        assertTrue(TvStyleCache.read(c).isEmpty());
        assertArrayEquals(new byte[]{7,8,9}, Files.readAllBytes(config.toPath()));
    }
}
