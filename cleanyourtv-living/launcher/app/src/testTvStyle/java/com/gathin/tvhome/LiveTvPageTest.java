package com.gathin.tvhome;

import android.app.Activity;
import android.content.Context;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

@RunWith(org.robolectric.RobolectricTestRunner.class)
@Config(sdk=28, qualifiers="zh-rCN-w960dp-h540dp-land-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
public class LiveTvPageTest {
    @Before public void reset() {
        RuntimeEnvironment.getApplication().getSharedPreferences(LiveTvSources.PREFS, 0).edit().clear().commit();
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.INTERNET);
    }
    @Test public void sourceConfigurationStaysInsideSameActivityAndBackDoesNotLoop() {
        try (ActivityController<TvStyleActivity> c = activity()) {
            TvStyleActivity a = c.get(); a.findViewById(R.id.ts_tab_live).performClick();
            a.findViewById(R.id.ts_live_settings).performClick();
            android.app.AlertDialog dialog = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
            assertTrue(dialog.isShowing()); assertEquals(4, dialog.getListView().getCount()); dialog.dismiss();
            a.onBackPressed(); a.onBackPressed(); a.onBackPressed();
            assertTrue(a.findViewById(R.id.ts_film_hero).isShown()); assertFalse(a.isFinishing());
            assertNull(Shadows.shadowOf(a).getNextStartedActivity());
        }
    }
    @Test public void recreatingActivityRestoresTelevisionPage() {
        try (ActivityController<TvStyleActivity> c = activity()) {
            c.get().findViewById(R.id.ts_tab_live).performClick(); c.recreate();
            assertTrue(c.get().findViewById(R.id.ts_live_page).isShown());
        }
    }
    @Test public void fiveSecondsOfInactivityHidesBothNavigationAndDirectory() throws Exception {
        try (ActivityController<TvStyleActivity> c = activity()) {
            List<FakePlayer> players = new ArrayList<>(); TvStyleActivity a = c.get(); NativeLiveTvPage page = replacePage(a, players);
            open(a, players); players.get(0).events.state(LiveTvPlayback.READY); idle(4999);
            assertTrue("navigation before five seconds", a.findViewById(R.id.ts_navigation).isShown()); assertTrue("directory before five seconds", a.findViewById(R.id.ts_live_directory).isShown());
            idle(1);
            assertFalse(a.findViewById(R.id.ts_navigation).isShown()); assertFalse(a.findViewById(R.id.ts_live_directory).isShown());
            assertTrue(a.findViewById(R.id.ts_live_player).hasFocus()); assertTrue(page.isWatching());
            assertEquals(1, players.size()); assertFalse(players.get(0).closed);
            assertFalse(a.findViewById(R.id.ts_header_tools).isShown());
        }
    }
    @Test public void remoteInputResetsTimerAndBufferingDoesNotStartHideCountdown() throws Exception {
        try (ActivityController<TvStyleActivity> c = activity()) {
            List<FakePlayer> players = new ArrayList<>(); TvStyleActivity a = c.get(); replacePage(a, players); open(a, players);
            idle(4000); press(a, KeyEvent.KEYCODE_DPAD_RIGHT); idle(4999);
            assertTrue(a.findViewById(R.id.ts_live_directory).isShown()); idle(1); assertFalse(a.findViewById(R.id.ts_live_directory).isShown());
            press(a, KeyEvent.KEYCODE_DPAD_CENTER); players.get(0).events.state(LiveTvPlayback.BUFFERING);
            idle(6000); assertTrue(a.findViewById(R.id.ts_live_directory).isShown());
            players.get(0).events.state(LiveTvPlayback.READY); idle(4999); assertTrue(a.findViewById(R.id.ts_navigation).isShown());
            idle(1); assertFalse(a.findViewById(R.id.ts_navigation).isShown());
        }
    }
    @Test public void upDownTunesImmediatelyAndTripleUpNeverOpensNavigation() throws Exception {
        try (ActivityController<TvStyleActivity> c = activity()) {
            List<FakePlayer> players = new ArrayList<>(); TvStyleActivity a = c.get(); replacePage(a, players); open(a, players); idle(5000);
            a.findViewById(R.id.ts_tab_home).requestFocus();
            assertFalse(a.findViewById(R.id.ts_navigation).isShown());
            press(a, KeyEvent.KEYCODE_DPAD_DOWN); assertEquals("https://example.test/2", players.get(1).url);
            press(a, KeyEvent.KEYCODE_DPAD_UP); assertEquals("https://example.test/1", players.get(2).url);
            for (int i=0; i<3; i++) press(a, KeyEvent.KEYCODE_DPAD_UP);
            assertEquals(6, players.size()); assertEquals("https://example.test/6", players.get(5).url);
            assertFalse(a.findViewById(R.id.ts_navigation).isShown()); assertFalse(a.findViewById(R.id.ts_live_directory).isShown());
            a.dispatchKeyEvent(new KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, 0));
            a.dispatchKeyEvent(new KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, 1));
            a.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_DOWN)); assertEquals(7, players.size());
        }
    }
    @Test public void backShowsTelevisionTabAndArrowFocusDoesNotLeavePlaybackUntilConfirmed() throws Exception {
        try (ActivityController<TvStyleActivity> c = activity()) {
            List<FakePlayer> players = new ArrayList<>(); TvStyleActivity a = c.get(); replacePage(a, players); open(a, players); idle(5000);
            press(a, KeyEvent.KEYCODE_BACK);
            assertTrue(a.findViewById(R.id.ts_navigation).isShown()); assertTrue(a.findViewById(R.id.ts_tab_live).hasFocus());
            assertFalse(a.findViewById(R.id.ts_live_directory).isShown());
            press(a, KeyEvent.KEYCODE_DPAD_RIGHT);
            assertTrue(a.findViewById(R.id.ts_tab_home).hasFocus()); assertTrue(a.findViewById(R.id.ts_live_page).isShown());
            assertFalse(players.get(0).closed); assertFalse(a.findViewById(R.id.ts_header_tools).isShown());
            press(a, KeyEvent.KEYCODE_DPAD_CENTER);
            assertTrue(a.findViewById(R.id.ts_film_hero).isShown()); assertFalse(a.findViewById(R.id.ts_live_page).isShown());
            assertTrue(players.get(0).closed); assertTrue(a.findViewById(R.id.ts_header_tools).isShown());
            assertTrue(a.findViewById(R.id.ts_navigation).isShown()); assertNull(Shadows.shadowOf(a).getNextStartedActivity());
        }
    }
    @Test public void repeatedBackGoesDirectoryThenPlayerThenTabsThenHome() throws Exception {
        try (ActivityController<TvStyleActivity> c = activity()) {
            List<FakePlayer> players = new ArrayList<>(); TvStyleActivity a = c.get(); replacePage(a, players); open(a, players);
            press(a, KeyEvent.KEYCODE_BACK); assertFalse(a.findViewById(R.id.ts_navigation).isShown());
            press(a, KeyEvent.KEYCODE_BACK); assertTrue(a.findViewById(R.id.ts_tab_live).hasFocus());
            press(a, KeyEvent.KEYCODE_BACK); assertTrue(a.findViewById(R.id.ts_film_hero).isShown());
            assertFalse(a.isFinishing()); assertTrue(players.get(0).closed);
        }
    }
    @Test public void channelMenuBrowsesWithoutTuningAndRetainsGroupsWithoutFavorites() throws Exception {
        try (ActivityController<TvStyleActivity> c = activity()) {
            List<FakePlayer> players = new ArrayList<>(); TvStyleActivity a = c.get(); replacePage(a, players); open(a, players); idle(5000);
            press(a, KeyEvent.KEYCODE_DPAD_CENTER); layout(a);
            assertTrue(a.findViewById(R.id.ts_live_directory).isShown());
            View groups = a.findViewById(R.id.ts_live_groups);
            assertNotNull(findText(groups, "全部")); assertNotNull(findText(groups, "央视")); assertNotNull(findText(groups, "卫视")); assertNotNull(findText(groups, "地方"));
            assertNull(findText(groups, "收藏")); assertNull(findText(groups, "央视IPV4"));
            findText(groups, "央视").requestFocus(); assertEquals(1, players.size());
            RecyclerView channels = a.findViewById(R.id.ts_live_channels); assertEquals(6, channels.getAdapter().getItemCount());
            press(a, KeyEvent.KEYCODE_DPAD_RIGHT); layout(a);
            assertTrue(channels.findViewHolderForAdapterPosition(0).itemView.hasFocus());
            press(a, KeyEvent.KEYCODE_DPAD_DOWN); assertEquals(1, players.size());
            assertTrue(channels.findViewHolderForAdapterPosition(1).itemView.hasFocus());
            assertFalse(channels.findViewHolderForAdapterPosition(1).itemView.isLongClickable());
            press(a, KeyEvent.KEYCODE_DPAD_CENTER); assertEquals(2, players.size()); assertEquals("https://example.test/2", players.get(1).url);
        }
    }
    @Test public void configurationDialogPausesHideTimerAndDismissRestartsIt() throws Exception {
        try (ActivityController<TvStyleActivity> c = activity()) {
            List<FakePlayer> players = new ArrayList<>(); TvStyleActivity a = c.get(); replacePage(a, players); open(a, players);
            press(a, KeyEvent.KEYCODE_MENU);
            android.app.AlertDialog dialog = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
            assertTrue(dialog.isShowing()); assertEquals(5, dialog.getListView().getCount());
            idle(20000); assertTrue("directory while dialog is open", a.findViewById(R.id.ts_live_directory).isShown());
            dialog.dismiss(); idle(0);
            // Window dismissal also advances the simulated clock for its animation frames.
            idle(4000);
            assertTrue("navigation after dismissal", a.findViewById(R.id.ts_navigation).isShown());
            idle(1100); assertFalse(a.findViewById(R.id.ts_navigation).isShown());
        }
    }
    @Test public void pageExitReleasesPlaybackAndIgnoresOldFailureCallbacks() throws Exception {
        try (ActivityController<Activity> c = Robolectric.buildActivity(Activity.class).setup().visible()) {
            Activity a = c.get(); FrameLayout root = new FrameLayout(a); a.setContentView(root);
            LiveTvSources repo = new LiveTvSources(a); repo.save(null, "测试", "", "A,https://example.test/a#https://example.test/b");
            List<FakePlayer> players = new ArrayList<>(); NativeLiveTvPage page = new NativeLiveTvPage(a, root, () -> {}, repo, context -> addPlayer(context, players));
            try {
                root.addView(page.view()); page.setActive(true); await(() -> !players.isEmpty());
                FakePlayer first = players.get(0); first.events.state(LiveTvPlayback.FAILED);
                assertEquals(2, players.size()); assertTrue(first.closed); first.events.state(LiveTvPlayback.FAILED); assertEquals(2, players.size());
                players.get(1).events.state(LiveTvPlayback.FAILED); assertFalse(page.isWatching()); assertEquals(2, players.size());
                page.setActive(false); assertTrue(players.get(1).closed); assertFalse(page.view().getKeepScreenOn());
                idle(5000); assertNull(Shadows.shadowOf(a).getNextStartedActivity());
            } finally { page.close(); }
        }
    }
    @Test public void switchingSourceIgnoresLatePlaylistResponse() throws Exception {
        try (ActivityController<Activity> c = Robolectric.buildActivity(Activity.class).setup()) {
            Activity a = c.get(); FrameLayout root = new FrameLayout(a); a.setContentView(root);
            java.util.concurrent.CountDownLatch started = new java.util.concurrent.CountDownLatch(1), release = new java.util.concurrent.CountDownLatch(1);
            LiveTvSources repo = new LiveTvSources(a, url -> { started.countDown(); while (release.getCount()!=0) { try { release.await(); } catch (InterruptedException ignored) {} } return "旧频道,https://example.test/old"; });
            LiveTvSources.Source old = repo.save(null, "旧源", "https://example.test/list", "");
            LiveTvSources.Source fresh = repo.save(null, "新源", "", "新频道,https://example.test/new"); repo.select(old);
            List<FakePlayer> players = new ArrayList<>(); NativeLiveTvPage page = new NativeLiveTvPage(a, root, () -> {}, repo, context -> addPlayer(context, players));
            try {
                root.addView(page.view()); page.setActive(true); assertTrue(started.await(3, java.util.concurrent.TimeUnit.SECONDS));
                ReflectionHelpers.callInstanceMethod(page,"selectSource",ReflectionHelpers.ClassParameter.from(LiveTvSources.Source.class,fresh));
                release.countDown(); await(() -> !players.isEmpty()); assertEquals(1, players.size()); assertEquals("https://example.test/new",players.get(0).url);
            } finally { release.countDown(); page.close(); }
        }
    }
    @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void nativeLayoutUsesFullPageVideoAndTelevisionHomeAppsOrder() throws Exception {
        try (ActivityController<TvStyleActivity> c = activity()) {
            List<FakePlayer> players = new ArrayList<>(); TvStyleActivity a = c.get(); replacePage(a, players); open(a, players);
            View root = a.findViewById(R.id.ts_live_page).getRootView(); layout(a);
            View video = a.findViewById(R.id.ts_live_player); assertEquals(1920, video.getWidth()); assertEquals(1080, video.getHeight());
            assertEquals("电视", ((TextView)a.findViewById(R.id.ts_tab_live)).getText().toString());
            int[] tv = new int[2], home = new int[2], apps = new int[2];
            a.findViewById(R.id.ts_tab_live).getLocationOnScreen(tv); a.findViewById(R.id.ts_tab_home).getLocationOnScreen(home); a.findViewById(R.id.ts_tab_apps).getLocationOnScreen(apps);
            assertTrue(tv[0]<home[0]); assertTrue(home[0]<apps[0]); assertFalse(a.findViewById(R.id.ts_header_tools).isShown());
            assertFalse(a.findViewById(R.id.ts_live_status_panel).isShown());
            RecyclerView channels = a.findViewById(R.id.ts_live_channels);
            assertEquals(RecyclerView.VERTICAL, ((androidx.recyclerview.widget.LinearLayoutManager)channels.getLayoutManager()).getOrientation());
            assertTrue(a.findViewById(R.id.ts_live_directory).getWidth() < video.getWidth()/2);
            screenshot(root, "live-tv-layout.png");
            idle(5000); layout(a); screenshot(root,"live-tv-clean.png");
            assertEquals(1, players.size()); assertEquals(1920,video.getWidth()); assertEquals(1080,video.getHeight());
        }
    }
    private static ActivityController<TvStyleActivity> activity() { return Robolectric.buildActivity(TvStyleActivity.class).setup().visible(); }
    private static void open(TvStyleActivity a, List<FakePlayer> players) throws Exception {
        a.findViewById(R.id.ts_tab_live).performClick(); await(() -> !players.isEmpty()); layout(a);
    }
    private static NativeLiveTvPage replacePage(TvStyleActivity a, List<FakePlayer> players) throws Exception {
        LiveTvPage previous = ReflectionHelpers.getField(a, "live"); previous.close();
        FrameLayout root = ReflectionHelpers.getField(a, "root"); int index=root.indexOfChild(previous.view()); root.removeView(previous.view());
        LiveTvSources repo = new LiveTvSources(a);
        StringBuilder list = new StringBuilder("央视IPV4,#genre#\n");
        for (int i=1;i<=6;i++) list.append("CCTV").append(i).append(" ").append(new String[]{"综合","财经","综艺","中文国际","体育","电影"}[i-1]).append(",https://example.test/").append(i).append('\n');
        list.append("卫视IPV4,#genre#\n湖南卫视,https://example.test/satellite\n地方,#genre#\n地方综合,https://example.test/local");
        repo.save(null, "测试源", "", list.toString());
        NativeLiveTvPage page = new NativeLiveTvPage(a, root, () -> {}, repo, context -> addPlayer(context, players));
        page.bindNavigation(a.findViewById(R.id.ts_navigation), () -> a.findViewById(R.id.ts_tab_live).requestFocus());
        root.addView(page.view(),index,new FrameLayout.LayoutParams(-1,-1)); ReflectionHelpers.setField(a,"live",page); return page;
    }
    private static FakePlayer addPlayer(Context context, List<FakePlayer> players) { FakePlayer player=new FakePlayer(context); players.add(player); return player; }
    private static void press(Activity a, int key) { a.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,key)); a.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,key)); }
    private static void idle(long ms) { Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)); }
    private static void layout(TvStyleActivity a) {
        FrameLayout root=ReflectionHelpers.getField(a,"root");
        root.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY)); root.layout(0,0,1920,1080); idle(0);
    }
    private static TextView findText(View view, String text) {
        if (view instanceof TextView && text.contentEquals(((TextView)view).getText())) return (TextView)view;
        if (view instanceof android.view.ViewGroup) for (int i=0;i<((android.view.ViewGroup)view).getChildCount();i++) {
            TextView found=findText(((android.view.ViewGroup)view).getChildAt(i),text); if(found!=null)return found;
        }
        return null;
    }
    private static void await(java.util.function.BooleanSupplier condition) throws Exception {
        long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(3);
        while(!condition.getAsBoolean() && System.nanoTime()<deadline) { Thread.sleep(10); idle(0); } assertTrue(condition.getAsBoolean());
    }
    private static void screenshot(View view,String name) throws Exception {
        android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(1920,1080,android.graphics.Bitmap.Config.ARGB_8888); view.draw(new android.graphics.Canvas(bitmap));
        java.io.File output=new java.io.File("build/reports/"+name); output.getParentFile().mkdirs();
        try(java.io.OutputStream out=new java.io.FileOutputStream(output)) { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out); } bitmap.recycle();
    }
    private static final class FakePlayer implements LiveTvPlayback {
        final View view; Events events; boolean closed; String url;
        FakePlayer(Context context) {
            TextView label=new TextView(context); label.setText("测试播放器 · 非电视实播"); label.setTextColor(0xffe6ecef); label.setTextSize(18); label.setGravity(android.view.Gravity.CENTER);
            label.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{0xff183c4d,0xff456973,0xffa0b5a6})); view=label;
        }
        @Override public View view() { return view; }
        @Override public void play(LivePlaylist.Line line,Events events) { url=line.url; this.events=events; events.state(READY); }
        @Override public void close() { closed=true; }
    }
}
