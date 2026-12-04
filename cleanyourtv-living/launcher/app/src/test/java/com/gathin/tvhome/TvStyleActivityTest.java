package com.gathin.tvhome;

import android.view.View;
import android.view.KeyEvent;
import androidx.recyclerview.widget.RecyclerView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, qualifiers="zh-rCN")
public class TvStyleActivityTest {
    @org.junit.Before public void disableLiveNetworkInUiTests() {
        org.robolectric.Shadows.shadowOf(org.robolectric.RuntimeEnvironment.getApplication())
                .denyPermissions(android.Manifest.permission.INTERNET);
    }

    @Test public void tabsWorkWithoutGoogleServicesAndBackReturnsHome() {
        try (ActivityController<TvStyleActivity> c = Robolectric.buildActivity(TvStyleActivity.class).setup()) {
            TvStyleActivity a = c.get();
            assertEquals("首页", ((android.widget.TextView)a.findViewById(R.id.ts_tab_home)).getText().toString());
            assertEquals("应用", ((android.widget.TextView)a.findViewById(R.id.ts_tab_apps)).getText().toString());
            assertNull(a.findViewById(R.id.ts_tab_search));
            assertNull(a.findViewById(R.id.ts_query));
            a.findViewById(R.id.ts_tab_apps).performClick();
            assertTrue(a.findViewById(R.id.ts_all_apps).isShown());
            a.onBackPressed();
            assertTrue(a.findViewById(R.id.ts_favorites).isShown());
            assertFalse(a.isFinishing());
        }
    }
    @Test public void headerFocusDuringGridLayoutDoesNotNotifyOrCrash() {
        try (ActivityController<TvStyleActivity> c = Robolectric.buildActivity(TvStyleActivity.class).setup()) {
            RecyclerView grid = c.get().findViewById(R.id.ts_all_apps);
            org.robolectric.util.ReflectionHelpers.setField(grid, "mLayoutOrScrollCounter", 1);
            try {
                c.get().findViewById(R.id.ts_tab_apps).performClick();
                assertTrue(grid.isShown());
            } finally {
                org.robolectric.util.ReflectionHelpers.setField(grid, "mLayoutOrScrollCounter", 0);
            }
        }
    }
    @Test public void headerNavigationPassesThroughVpnAndReturnsWithoutLosingSettings() {
        try (ActivityController<TvStyleActivity> c = Robolectric.buildActivity(TvStyleActivity.class).setup().visible()) {
            TvStyleActivity a = c.get();
            View apps = a.findViewById(R.id.ts_tab_apps), vpn = a.findViewById(R.id.ts_vpn_button), settings = a.findViewById(R.id.ts_settings_button);
            assertTrue(apps.requestFocus());
            apps.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT));
            apps.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_RIGHT));
            assertTrue("The rightmost tab leads to the network entry", vpn.hasFocus());
            vpn.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT));
            vpn.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_RIGHT));
            assertTrue(settings.hasFocus());
            settings.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT));
            settings.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_LEFT));
            assertTrue(vpn.hasFocus());
            vpn.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT));
            vpn.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_LEFT));
            assertTrue(apps.hasFocus());
            assertEquals("Network and settings are actionable beside the clock", 2,
                    a.findViewById(R.id.ts_header_tools).getFocusables(View.FOCUS_FORWARD).size());
            settings.performClick();
            assertTrue(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().isShowing());
        }
    }
    @Test public void menuOpensSettingsOnHomeAndAppsWithoutDuplicateDialogs() {
        try (ActivityController<TvStyleActivity> c = Robolectric.buildActivity(TvStyleActivity.class).setup().visible()) {
            TvStyleActivity a = c.get();
            for (int tab : new int[]{R.id.ts_tab_home, R.id.ts_tab_apps}) {
                a.findViewById(tab).performClick();
                View previous = a.findViewById(tab == R.id.ts_tab_home ? R.id.ts_film_hero : tab);
                assertTrue(previous.requestFocus());
                assertTrue(a.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MENU)));
                android.app.AlertDialog dialog = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
                assertTrue(dialog.isShowing());
                assertEquals(4, dialog.getListView().getCount());
                assertEquals(a.getString(R.string.ts_wallpaper), dialog.getListView().getAdapter().getItem(0));
                assertEquals(a.getString(R.string.ts_refresh_films), dialog.getListView().getAdapter().getItem(3));
                a.dispatchKeyEvent(new KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MENU, 1));
                a.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MENU));
                assertSame(dialog, org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog());
                assertTrue(a.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MENU)));
                dialog.dismiss();
                assertTrue("Closing settings keeps the original page focus", previous.hasFocus());
            }
        }
    }

    @Test public void sameAppArtworkKeepsIndependentBoundsAcrossShelves() {
        android.content.res.Resources resources = org.robolectric.RuntimeEnvironment.getApplication().getResources();
        android.graphics.drawable.Drawable source = new android.graphics.drawable.BitmapDrawable(resources,
                android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888));
        android.graphics.drawable.Drawable home = TvStyleActivity.tileArtwork(source, resources);
        android.graphics.drawable.Drawable apps = TvStyleActivity.tileArtwork(source, resources);
        assertNotSame(home, apps);
        home.setBounds(0, 0, 260, 148);
        apps.setBounds(0, 0, 255, 148);
        assertEquals(260, home.getBounds().width());
        assertEquals(255, apps.getBounds().width());
    }

    @Test public void clickingTabsWithoutFocusSwitchesBetweenHomeAndApps() {
        try (ActivityController<TvStyleActivity> c = Robolectric.buildActivity(TvStyleActivity.class).setup()) {
            TvStyleActivity a = c.get();
            a.findViewById(R.id.ts_tab_apps).performClick();
            assertTrue(a.findViewById(R.id.ts_all_apps).isShown());
            assertFalse(a.findViewById(R.id.ts_corner_artwork).isShown());
            a.findViewById(R.id.ts_tab_home).performClick();
            assertTrue(a.findViewById(R.id.ts_film_hero).isShown());
            assertTrue(a.findViewById(R.id.ts_corner_artwork).isShown());
            assertFalse(a.findViewById(R.id.ts_all_apps).isShown());
        }
    }
    @Test public void expiredRecommendationsWaitForHomeActivation() throws Exception {
        try (ActivityController<TvStyleActivity> c = Robolectric.buildActivity(TvStyleActivity.class).setup()) {
            TvStyleActivity a = c.get();
            android.content.Context context = a.getApplicationContext();
            android.content.SharedPreferences prefs = context.getSharedPreferences("platform_recommendation_sync", 0);
            long previous = System.currentTimeMillis() - java.util.concurrent.TimeUnit.HOURS.toMillis(7);
            prefs.edit().clear().putLong("last_attempt", previous).putString("platforms", "")
                    .putInt("metadata_revision", FilmCatalogRepository.METADATA_REVISION).commit();
            FilmCatalogRepository repository = org.robolectric.util.ReflectionHelpers.callConstructor(FilmCatalogRepository.class,
                    org.robolectric.util.ReflectionHelpers.ClassParameter.from(android.content.Context.class, context));
            java.util.concurrent.ExecutorService worker = org.robolectric.util.ReflectionHelpers.getField(repository, "worker");
            try {
                org.robolectric.util.ReflectionHelpers.setField(a, "catalogRepository", repository);
                org.robolectric.util.ReflectionHelpers.setField(a, "loaded", true);
                org.robolectric.Shadows.shadowOf(org.robolectric.RuntimeEnvironment.getApplication())
                        .grantPermissions(android.Manifest.permission.INTERNET);
                a.findViewById(R.id.ts_tab_apps).performClick();
                c.pause().resume();
                java.util.concurrent.ExecutorService loader = org.robolectric.util.ReflectionHelpers.getField(a, "loader");
                loader.submit(() -> { }).get(5, java.util.concurrent.TimeUnit.SECONDS);
                org.robolectric.shadows.ShadowLooper.idleMainLooper();
                worker.submit(() -> { }).get(5, java.util.concurrent.TimeUnit.SECONDS);
                assertEquals("Apps must not refresh even an expired catalogue", previous, prefs.getLong("last_attempt", 0));
                a.findViewById(R.id.ts_tab_home).performClick();
                worker.submit(() -> { }).get(5, java.util.concurrent.TimeUnit.SECONDS);
                assertTrue("Entering Home starts the due refresh", prefs.getLong("last_attempt", 0) > previous);
            } finally { worker.shutdownNow(); }
        }
    }
    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void cornerArtworkMasksRevealTheRealWallpaper() {
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        FilmPanels.CornerArtwork view = new FilmPanels.CornerArtwork(context);
        android.graphics.Bitmap art = android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888);
        art.eraseColor(android.graphics.Color.WHITE); view.setImageBitmap(art);
        view.layout(0, 0, 160, 100);
        android.graphics.Bitmap frame = android.graphics.Bitmap.createBitmap(160, 100, android.graphics.Bitmap.Config.ARGB_8888);
        int wallpaper = 0xff542337; frame.eraseColor(wallpaper);
        view.draw(new android.graphics.Canvas(frame));
        // Gradient sampling at a pixel centre can leave 1-2 colour levels at the edge.
        for (int shift : new int[]{0, 8, 16})
            assertTrue(Math.abs(((frame.getPixel(0, 10) >> shift) & 255) - ((wallpaper >> shift) & 255)) <= 3);
        int navigation = android.graphics.Color.red(frame.getPixel(145, 10));
        assertTrue(navigation > android.graphics.Color.red(wallpaper) && navigation < 160);
        int middle = android.graphics.Color.red(frame.getPixel(120, 60));
        assertTrue(middle > android.graphics.Color.red(wallpaper) && middle < 255);
        int bottom = android.graphics.Color.red(frame.getPixel(120, 99));
        assertTrue(Math.abs(bottom - android.graphics.Color.red(wallpaper)) < 5);
    }
    @Test public void loadedFilmHasNativeDetailsAndSeparateShelves() throws Exception {
        try (ActivityController<TvStyleActivity> c = Robolectric.buildActivity(TvStyleActivity.class).setup()) {
            FilmPanels panels = org.robolectric.util.ReflectionHelpers.getField(c.get(), "films");
            org.json.JSONObject sample=FilmCatalogTest.sample();
            sample.getJSONArray("items").getJSONObject(0).put("overview","平台详情中的真实剧情简介");
            panels.setCatalog(new FilmCatalog(FilmCatalog.parse(sample), "2026-11-28"));
            assertTrue(c.get().findViewById(R.id.ts_movie_shelf).isShown());
            assertTrue(c.get().findViewById(R.id.ts_tv_shelf).isShown());
            c.get().findViewById(R.id.ts_film_hero).performClick();
            android.app.AlertDialog dialog = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
            assertNotNull(dialog); assertTrue(dialog.isShowing());
            assertEquals("腾讯视频 · 打开影片", dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).getText().toString());
            assertTrue(containsText(dialog.getWindow().getDecorView(),"平台详情中的真实剧情简介"));
            assertFalse(containsText(dialog.getWindow().getDecorView(),"暂无剧情简介"));
        }
    }
    private static boolean containsText(View view,String expected) {
        if(view instanceof android.widget.TextView && expected.contentEquals(((android.widget.TextView)view).getText())) return true;
        if(view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group=(android.view.ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++) if(containsText(group.getChildAt(i),expected)) return true;
        }
        return false;
    }

    @Test public void backgroundRefreshKeepsFilmFocusAndCurrentPage() throws Exception {
        try (ActivityController<TvStyleActivity> c = Robolectric.buildActivity(TvStyleActivity.class).setup().visible()) {
            TvStyleActivity activity = c.get();
            activity.displayCatalog(new FilmCatalog(FilmCatalog.parse(FilmCatalogTest.sample()), "2026-11-28T10:00"));
            View movie = activity.findViewById(R.id.ts_movie_shelf).findViewWithTag("film:tencent_samplemovie");
            assertTrue(movie.requestFocus());
            // ShadowActivity exposes a separate current-focus slot; native Views still track their own focus.
            org.robolectric.Shadows.shadowOf(activity).setCurrentFocus(movie);
            org.json.JSONObject update = FilmCatalogTest.sample();
            update.getJSONArray("items").getJSONObject(0).put("title", "电影测试更新");
            activity.displayCatalog(new FilmCatalog(FilmCatalog.parse(update), "2026-11-28T11:00"));
            View replacement = activity.findViewById(R.id.ts_movie_shelf).findViewWithTag("film:tencent_samplemovie");
            assertNotSame(movie, replacement);
            assertTrue(replacement.hasFocus());
            assertTrue(activity.findViewById(R.id.ts_film_hero).isShown());
            assertFalse(activity.findViewById(R.id.ts_all_apps).isShown());
            assertTrue(activity.findViewById(R.id.ts_film_hero).getContentDescription().toString().contains("电影测试更新"));
        }
    }

    @Test public void emptyHomeAlwaysHasAnAddAction() {
        try (ActivityController<TvStyleActivity> c = Robolectric.buildActivity(TvStyleActivity.class).setup()) {
            RecyclerView row = c.get().findViewById(R.id.ts_favorites);
            assertEquals(1, row.getAdapter().getItemCount());
        }
    }
    @Test public void cachedFavouritesArePresentBeforeTheDiscoveryWorkerCanRun() throws Exception {
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        TvStyleActivity.App cached = TvStyleCacheTest.app("test.saved.favourite", 0xff00ff00);
        TvStyleCache.write(context, java.util.Collections.singletonList(cached));
        assertTrue(LibraryApps.save(context, cached.pkg, true));
        java.util.concurrent.CountDownLatch entered = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
        try (ActivityController<TvStyleActivity> c = Robolectric.buildActivity(TvStyleActivity.class)) {
            java.util.concurrent.ExecutorService worker = org.robolectric.util.ReflectionHelpers.getField(c.get(), "loader");
            worker.submit(() -> { entered.countDown(); try { release.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } });
            assertTrue(entered.await(2, java.util.concurrent.TimeUnit.SECONDS));
            c.setup().visible();
            RecyclerView favourites = c.get().findViewById(R.id.ts_favorites);
            assertEquals("Saved favourite plus Add must exist in the first frame", 2, favourites.getAdapter().getItemCount());
            assertTrue(org.robolectric.util.ReflectionHelpers.<Boolean>getField(c.get(), "loaded"));
            assertEquals("The slow discovery is still blocked", 1, release.getCount());
        } finally { release.countDown(); }
    }
    @Test public void recreationKeepsAppsPage() {
        try (ActivityController<TvStyleActivity> c = Robolectric.buildActivity(TvStyleActivity.class).setup()) {
            c.get().findViewById(R.id.ts_tab_apps).performClick();
            c.recreate();
            assertTrue(c.get().findViewById(R.id.ts_all_apps).isShown());
            assertTrue(c.get().findViewById(R.id.ts_tab_apps).hasFocus());
        }
    }
    @Test public void removedSearchPageStateRestoresHome() {
        android.os.Bundle saved = new android.os.Bundle();
        saved.putInt("page", 2);
        saved.putString("query", "video");
        try (ActivityController<TvStyleActivity> c = Robolectric.buildActivity(TvStyleActivity.class).setup(saved)) {
            assertTrue(c.get().findViewById(R.id.ts_favorites).isShown());
            assertTrue(c.get().findViewById(R.id.ts_tab_home).hasFocus());
            assertNull(c.get().findViewById(R.id.ts_query));
        }
    }
}
