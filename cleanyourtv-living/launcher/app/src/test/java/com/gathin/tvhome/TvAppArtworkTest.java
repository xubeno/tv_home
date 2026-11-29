package com.gathin.tvhome;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class TvAppArtworkTest {
    private static final String[] ORIGINAL_BANNER_PACKAGES = {
            "com.hunantv.license", "com.android.tv.settings", "top.yogiczy.slcs.tv",
            "com.netease.filmlytv", "com.newtv.cboxtv", "com.ktcp.video",
            "com.xiaodianshi.tv.yst", "com.cibn.tv", "com.google.android.youtube.tv",
            "com.google.android.youtube.tvkids"
    };
    private static final String[] ADAPTED_PACKAGES = {
            "com.xiaomi.mitv.tvmanager", "com.quark.yun.tv", "com.xiaomi.mitv.calendar",
            "com.duokan.videodaily", "com.xiaomi.tweather", "com.xiaomi.mitv.smartshare",
            "com.mitv.gallery", "com.xiaomi.voicecontrol"
    };

    @Test public void originalTvBannerIsPreserved() {
        Mark banner = new Mark(320, 180);
        assertSame(banner, create(banner, new Mark(64, 64)));
    }

    @Test public void allTenExistingTvBannersAreReturnedUnchanged() {
        for (String pkg : ORIGINAL_BANNER_PACKAGES) {
            Mark banner = new Mark(320, 180);
            Rect original = new Rect(2, 3, 322, 183); banner.setBounds(original);
            Mark icon = new Mark(64, 64);
            assertSame(pkg, banner, create(pkg, banner, icon));
            assertEquals(pkg, original, banner.getBounds());
            assertNull(pkg + " should not redraw the native banner", banner.drawn);
            assertNull(pkg + " should not substitute its launcher icon", icon.drawn);
        }
    }

    @Test public void allEightAdaptationsReplaceEvenAnAvailableWideBanner() {
        for (String pkg : ADAPTED_PACKAGES) {
            Mark banner = new Mark(320, 180);
            Drawable result = create(pkg, banner, new Mark(192, 192));
            assertNotSame(pkg, banner, result);
            assertCardSize(pkg, result);
        }
    }

    @Test public void adaptationsWorkWithMissingBannerOrIcon() {
        for (String pkg : ADAPTED_PACKAGES) {
            assertCardSize(pkg, create(pkg, null, new Mark(192, 192)));
            assertCardSize(pkg + " without icon", create(pkg, null, null));
        }
    }

    @Test public void adaptationsKeepSourceDrawableBoundsAndReuseInstalledBrandMarks() {
        for (String pkg : ADAPTED_PACKAGES) {
            Mark banner = new Mark(320, 180), icon = new Mark(192, 192);
            Rect bannerBounds = new Rect(7, 11, 327, 191), iconBounds = new Rect(3, 5, 27, 29);
            banner.setBounds(bannerBounds); icon.setBounds(iconBounds);
            create(pkg, banner, icon);
            assertEquals(pkg + " banner bounds", bannerBounds, banner.getBounds());
            assertEquals(pkg + " icon bounds", iconBounds, icon.getBounds());
            if (pkg.equals("com.quark.yun.tv") || pkg.equals("com.xiaomi.voicecontrol"))
                assertNotNull(pkg + " must use the installed brand icon", icon.drawn);
        }
    }

    @Test public void packageNameLookalikesKeepTheirOriginalBanners() {
        for (String pkg : ADAPTED_PACKAGES) {
            Mark banner = new Mark(320, 180);
            assertSame(pkg, banner, create(pkg + ".other", banner, new Mark(64, 64)));
            assertSame(pkg, banner, create("other." + pkg, banner, new Mark(64, 64)));
        }
        Mark settings = new Mark(320, 180);
        assertSame(settings, create("com.xiaomi.mitv.settings", settings, new Mark(64, 64)));
    }

    @Test public void missingBannerGetsLargeCentredIconWithoutChangingItsBounds() {
        Mark icon = new Mark(192, 192);
        Rect original = new Rect(3, 5, 27, 29); icon.setBounds(original);
        BitmapDrawable result = (BitmapDrawable) create(null, icon);
        assertEquals(480, result.getBitmap().getWidth());
        assertEquals(270, result.getBitmap().getHeight());
        assertEquals(new Rect(153, 48, 327, 222), icon.drawn);
        assertEquals(original, icon.getBounds());
    }

    @Test public void squareBannerAndTallIconAreNeverStretchedToSixteenByNine() {
        Mark square = new Mark(64, 64);
        assertTrue(create(square, new Mark(128, 128)) instanceof BitmapDrawable);
        assertEquals(174, square.drawn.width()); assertEquals(174, square.drawn.height());
        Mark tall = new Mark(100, 200); create(null, tall);
        assertEquals(87, tall.drawn.width()); assertEquals(174, tall.drawn.height());
        assertEquals(240, tall.drawn.centerX()); assertEquals(135, tall.drawn.centerY());
    }

    @Test public void missingOrUnsizedIconStillProducesBoundedArtwork() {
        assertTrue(create(null, null) instanceof BitmapDrawable);
        Mark unsized = new Mark(-1, -1); create(null, unsized);
        assertEquals(174, unsized.drawn.width()); assertEquals(174, unsized.drawn.height());
    }

    private Drawable create(Drawable banner, Drawable icon) {
        return create("app.example", banner, icon);
    }

    private Drawable create(String pkg, Drawable banner, Drawable icon) {
        return TvAppArtwork.create(RuntimeEnvironment.getApplication(), pkg, banner, icon);
    }

    private void assertCardSize(String label, Drawable result) {
        assertTrue(label, result instanceof BitmapDrawable);
        BitmapDrawable card = (BitmapDrawable) result;
        assertEquals(label, 480, card.getBitmap().getWidth());
        assertEquals(label, 270, card.getBitmap().getHeight());
    }

    private static final class Mark extends ColorDrawable {
        final int width, height; Rect drawn;
        Mark(int width, int height) { super(Color.BLUE); this.width = width; this.height = height; }
        @Override public int getIntrinsicWidth() { return width; }
        @Override public int getIntrinsicHeight() { return height; }
        @Override public void draw(Canvas canvas) { drawn = new Rect(getBounds()); super.draw(canvas); }
    }
}
