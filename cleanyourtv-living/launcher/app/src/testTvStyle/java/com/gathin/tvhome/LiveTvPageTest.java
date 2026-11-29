package com.gathin.tvhome;

import android.app.Activity;
import android.content.Context;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=28, qualifiers="zh-rCN")
public class LiveTvPageTest {
    @Before public void reset() {
        RuntimeEnvironment.getApplication().getSharedPreferences(LiveTvSources.PREFS, 0).edit().clear().commit();
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.INTERNET);
    }
    @Test public void liveTabUsesSameActivityAndSettingsStayInsideIt() {
        try (ActivityController<TvStyleActivity> c = Robolectric.buildActivity(TvStyleActivity.class).setup().visible()) {
            TvStyleActivity a = c.get();
            a.findViewById(R.id.ts_tab_live).performClick(); assertTrue(a.findViewById(R.id.ts_live_page).isShown());
            assertFalse(a.findViewById(R.id.ts_film_hero).isShown());
            a.findViewById(R.id.ts_live_settings).performClick();
            android.app.AlertDialog dialog = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
            assertTrue(dialog.isShowing()); assertEquals(4, dialog.getListView().getCount()); dialog.dismiss();
            assertNull(Shadows.shadowOf(a).getNextStartedActivity());
            a.onBackPressed(); assertTrue(a.findViewById(R.id.ts_film_hero).isShown()); assertFalse(a.isFinishing());
        }
    }
    @Test public void fullScreenBackAndPageExitReleasePlaybackAndIgnoreOldEvents() throws Exception {
        try (ActivityController<Activity> c = Robolectric.buildActivity(Activity.class).setup().visible()) {
            Activity a = c.get(); FrameLayout root = new FrameLayout(a); a.setContentView(root);
            LiveTvSources repo = new LiveTvSources(a); repo.save(null, "测试", "", "A,https://example.test/a#https://example.test/b");
            List<FakePlayer> players = new ArrayList<>();
            NativeLiveTvPage page = new NativeLiveTvPage(a, root, () -> {}, repo, context -> { FakePlayer p = new FakePlayer(context); players.add(p); return p; });
            root.addView(page.view()); page.setActive(true); await(() -> !players.isEmpty());
            assertTrue(page.isWatching()); View video = root.findViewById(R.id.ts_live_player);
            video.performClick(); assertTrue(page.back()); assertFalse(page.back());
            FakePlayer first = players.get(0); first.events.state(LiveTvPlayback.FAILED);
            assertEquals(2, players.size()); assertTrue(first.closed);
            first.events.state(LiveTvPlayback.FAILED); assertEquals(2, players.size());
            players.get(1).events.state(LiveTvPlayback.FAILED); assertFalse(page.isWatching());
            assertEquals(2, players.size());
            page.setActive(false); assertTrue(players.get(1).closed); assertFalse(page.view().getKeepScreenOn());
            assertNull(Shadows.shadowOf(a).getNextStartedActivity()); page.close();
        }
    }
    @Test public void recreatingActivityRestoresLiveTab() {
        try (ActivityController<TvStyleActivity> c = Robolectric.buildActivity(TvStyleActivity.class).setup()) {
            c.get().findViewById(R.id.ts_tab_live).requestFocus(); c.recreate();
            assertTrue(c.get().findViewById(R.id.ts_live_page).isShown());
        }
    }
    @Test public void switchingSourceIgnoresLatePlaylistResponse() throws Exception {
        try (ActivityController<Activity> c = Robolectric.buildActivity(Activity.class).setup()) {
            Activity a = c.get(); FrameLayout root = new FrameLayout(a); a.setContentView(root);
            java.util.concurrent.CountDownLatch started = new java.util.concurrent.CountDownLatch(1), release = new java.util.concurrent.CountDownLatch(1);
            LiveTvSources repo = new LiveTvSources(a, url -> {
                started.countDown();
                while (release.getCount() != 0) { try { release.await(); } catch (InterruptedException ignored) { } }
                return "旧频道,https://example.test/old";
            });
            LiveTvSources.Source old = repo.save(null, "旧源", "https://example.test/list", "");
            LiveTvSources.Source fresh = repo.save(null, "新源", "", "新频道,https://example.test/new"); repo.select(old);
            List<FakePlayer> players = new ArrayList<>();
            NativeLiveTvPage page = new NativeLiveTvPage(a, root, () -> {}, repo, context -> { FakePlayer p = new FakePlayer(context); players.add(p); return p; });
            try {
                root.addView(page.view()); page.setActive(true); assertTrue(started.await(3, java.util.concurrent.TimeUnit.SECONDS));
                org.robolectric.util.ReflectionHelpers.callInstanceMethod(page, "selectSource", org.robolectric.util.ReflectionHelpers.ClassParameter.from(LiveTvSources.Source.class, fresh));
                release.countDown(); await(() -> !players.isEmpty());
                assertEquals(1, players.size()); assertEquals("https://example.test/new", players.get(0).url);
            } finally { release.countDown(); page.close(); }
        }
    }
    @Test @Config(qualifiers="zh-rCN-w960dp-h540dp-land-xhdpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void nativeLayoutKeepsControlsVisibleAndFullScreenFillsHost() throws Exception {
        try (ActivityController<Activity> c = Robolectric.buildActivity(Activity.class).setup().visible()) {
            Activity a = c.get(); FrameLayout root = new FrameLayout(a); a.setContentView(root);
            LiveTvSources repo = new LiveTvSources(a);
            repo.save(null, "测试频道列表", "", "央视,#genre#\nCCTV-1 综合,https://example.test/a\nCCTV-13 新闻,https://example.test/b\n卫视,#genre#\n测试卫视,https://example.test/c");
            List<FakePlayer> players = new ArrayList<>();
            NativeLiveTvPage page = new NativeLiveTvPage(a, root, () -> {}, repo, context -> { FakePlayer p = new FakePlayer(context); players.add(p); return p; });
            try {
                FrameLayout.LayoutParams pageSize = new FrameLayout.LayoutParams(-1, -1); pageSize.setMargins(96, 140, 96, 24);
                root.addView(page.view(), pageSize); page.setActive(true); await(() -> !players.isEmpty());
                layout(root);
                View video = root.findViewById(R.id.ts_live_player);
                assertTrue(video.getWidth() > 800); assertTrue(video.getHeight() > 400);
                android.graphics.Rect controlBounds = new android.graphics.Rect();
                assertTrue(root.findViewById(R.id.ts_live_settings).getGlobalVisibleRect(controlBounds));
                assertTrue(controlBounds.right <= 1920);
                android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(1920, 1080, android.graphics.Bitmap.Config.ARGB_8888);
                root.draw(new android.graphics.Canvas(bitmap));
                java.io.File output = new java.io.File("build/reports/live-tv-layout.png"); output.getParentFile().mkdirs();
                try (java.io.OutputStream stream = new java.io.FileOutputStream(output)) { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream); }
                bitmap.recycle();
                video.performClick(); layout(root);
                assertEquals(1920, video.getWidth()); assertEquals(1080, video.getHeight());
                assertTrue(page.back()); layout(root); assertTrue(video.getWidth() < 1920);
            } finally { page.close(); }
        }
    }
    private static void layout(View view) {
        view.measure(View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 1920, 1080);
    }
    private static void await(java.util.function.BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(3);
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) { Thread.sleep(10); Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); }
        assertTrue(condition.getAsBoolean());
    }
    private static final class FakePlayer implements LiveTvPlayback {
        final View view; Events events; boolean closed; String url;
        FakePlayer(Context context) { android.widget.TextView label = new android.widget.TextView(context); label.setText("播放器区域（测试画面，非电视实播）"); label.setTextColor(0xffa1a5ab); label.setGravity(android.view.Gravity.CENTER); label.setBackgroundColor(0xff101820); view = label; }
        @Override public View view() { return view; }
        @Override public void play(LivePlaylist.Line line, Events events) { this.url = line.url; this.events = events; events.state(READY); }
        @Override public void close() { closed = true; }
    }
}
