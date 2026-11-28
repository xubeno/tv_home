package com.gathin.tvhome;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import static org.junit.Assert.*;

public class TvStyleModelTest {
    @Test public void uninstallAndReinstallPreserveFavoritePosition() {
        List<String> saved = Arrays.asList("video.a", "video.b", "video.c");
        assertEquals(Arrays.asList("video.a", "video.c", "video.new"),
                TvStyleModel.ordered(saved, Arrays.asList("video.c", "video.a", "video.new")));
        assertEquals(saved, TvStyleModel.ordered(saved, Arrays.asList("video.c", "video.b", "video.a")));
    }
    @Test public void duplicateEntriesNeverProduceDuplicateCards() {
        assertEquals(Arrays.asList("a", "b", "c"), TvStyleModel.ordered(
                Arrays.asList("a", "a", "b"), Arrays.asList("b", "a", "a", "c")));
    }
    @Test public void moveAtBoundaryDoesNotLoseOtherFavorites() {
        List<String> saved = Arrays.asList("a", "b", "c");
        assertEquals(saved, TvStyleModel.move(saved, "a", -1));
        assertEquals(saved, TvStyleModel.move(saved, "c", 1));
        assertEquals(Arrays.asList("a", "c", "b"), TvStyleModel.move(saved, "b", 1));
        assertEquals(Arrays.asList("a", "b", "c"), saved);
    }
    @Test public void localSearchHandlesChinesePackageNamesAndWhitespace() {
        assertTrue(TvStyleModel.matches("腾讯视频", "com.tencent.video", "  腾讯 "));
        assertTrue(TvStyleModel.matches("腾讯视频", "com.tencent.video", "TENCENT"));
        assertFalse(TvStyleModel.matches("腾讯视频", "com.tencent.video", "哔哩"));
        assertTrue(TvStyleModel.matches("腾讯视频", "com.tencent.video", ""));
    }
    @Test public void searchDoesNotDependOnSystemTurkishCasing() {
        Locale old = Locale.getDefault();
        try { Locale.setDefault(new Locale("tr")); assertTrue(TvStyleModel.matches("FILM", "video.app", "film")); }
        finally { Locale.setDefault(old); }
    }
}
