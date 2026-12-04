package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ScrollView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** A local, native TV desktop. Cached public film information, with no account, Play services or Google APK resources. */
public class TvStyleActivity extends Activity {
    private static final int HOME = 0, APPS = 1, LIVE = 3; // 2 was the removed search page.
    private static final int WHITE = 0xfff1f3f4, MUTED = 0xffa1a5ab, BG = 0xff0b0c0f;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private final List<App> apps = new ArrayList<>();
    private final Map<String, App> byPackage = new HashMap<>();
    private final TextView[] tabs = new TextView[4];
    private LiveTvPage live;
    private final List<String> favoriteOrder = new ArrayList<>();
    private final Set<String> selectedFavorites = new HashSet<>();
    private SharedPreferences state;
    private Config config;
    private FrameLayout root, pageHost;
    private LinearLayout main, homePage, appsPage;
    private View navigation, headerTools, settingsButton;
    private TvVpnEntry vpnEntry;
    private AlertDialog settingsDialog;
    private ScrollView homeScroll;
    private FilmPanels films;
    private FilmPanels.CornerArtwork homeArtwork;
    private FilmCatalogRepository catalogRepository;
    private final FilmCatalogRepository.Callback filmRefresh = updated -> {
        if (this.destroyed) return;
        films.refreshState(false, !updated);
        if (updated) loadApps();
    };
    private RecyclerView favorites, recent, allApps;
    private Tiles favoriteTiles, recentTiles, appTiles;
    private TextView clock, appsTitle, recentTitle;
    private WallpaperPlayer wallpaper;
    private int page = HOME;
    private boolean switchingPage;
    private boolean managing, resumed, destroyed, registered, loaded, catalogCheckPending, loadingApps, reloadAppsPending;
    private long revision;
    private String returnPackage;
    private boolean restoreTileFocus;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            clock.setText(DateFormat.getTimeFormat(TvStyleActivity.this).format(new java.util.Date()));
            if (wallpaper != null) wallpaper.update();
            if (resumed) handler.postDelayed(this, 60_000);
        }
    };
    private final Runnable idle = () -> {
        if (resumed && hasWindowFocus()) open(new Intent(this, ClockActivity.class));
    };
    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (i.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                    && Intent.ACTION_PACKAGE_REMOVED.equals(i.getAction())) return;
            loadApps();
        }
    };

    protected boolean usesTvStyleHome() { return true; }

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(LauncherLocale.wrap(base)); }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (!usesTvStyleHome()) return;
        config = Config.load(this);
        state = getSharedPreferences("tv_style", MODE_PRIVATE);
        revision = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE).getLong(Config.SETTINGS_REVISION_KEY, 0);
        // Older versions could save the removed search page; resume those sessions on Home.
        int restored = saved == null ? HOME : saved.getInt("page", HOME);
        page = restored == APPS || restored == LIVE ? restored : HOME;
        managing = saved != null && saved.getBoolean("managing");
        returnPackage = saved == null ? null : saved.getString("focus");
        readOrder();
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        getWindow().setBackgroundDrawable(null);
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        setContentView(root);
        live = LiveTvPage.create(this, root, this::restartIdle);
        if (page == LIVE && live == null) page = HOME;
        wallpaper = new WallpaperPlayer(this, root, config);
        if (config.wallpaperEnabled) {
            View shade = new View(this); shade.setBackgroundColor(0x70080a0e);
            root.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        }
        homeArtwork = new FilmPanels.CornerArtwork(this); homeArtwork.setId(R.id.ts_corner_artwork);
        FrameLayout.LayoutParams artParams = new FrameLayout.LayoutParams(0, 0, Gravity.TOP | Gravity.END);
        root.addView(homeArtwork, artParams);
        root.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int width = Math.round((right - left) * .58f), height = Math.round((right - left) * .31f);
            if (artParams.width != width || artParams.height != height) {
                artParams.width = width; artParams.height = height; homeArtwork.setLayoutParams(artParams);
            }
        });
        main = vertical();
        main.setPadding(dp(48), dp(25), dp(48), dp(12));
        root.addView(main, new FrameLayout.LayoutParams(-1, -1));
        navigation = header();
        main.addView(navigation, new LinearLayout.LayoutParams(-1, dp(49)));
        if (live != null) live.bindNavigation(navigation, () -> tabs[LIVE].requestFocus());
        pageHost = new FrameLayout(this);
        LinearLayout.LayoutParams pageParams = new LinearLayout.LayoutParams(-1, 0, 1);
        pageParams.topMargin = dp(20); main.addView(pageHost, pageParams);
        buildPages();
        showPage(page);
        long cachedStart = android.os.SystemClock.elapsedRealtime();
        List<App> cachedApps = TvStyleCache.read(this);
        if (!cachedApps.isEmpty()) applyApps(cachedApps, false);
        FilmCatalog cachedFilms = FilmCatalog.readPreview(this);
        displayCatalog(cachedFilms);
        Log.i("TvHome.Load", "Cached home apps=" + cachedApps.size() + ", films=" + cachedFilms.entries.size()
                + ", elapsed=" + (android.os.SystemClock.elapsedRealtime() - cachedStart) + "ms");
        tabs[page].requestFocus();
    }

    private View header() {
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL); row.setId(R.id.ts_navigation);
        row.setClipChildren(false); row.setClipToPadding(false);
        int[] order = live == null ? new int[]{HOME, APPS} : new int[]{LIVE, HOME, APPS};
        for (int position = 0; position < order.length; position++) {
            final int index = position, key = order[position];
            TextView tab = text(key == HOME ? R.string.ts_home : key == LIVE ? R.string.ts_live : R.string.ts_apps, 19, MUTED);
            tab.setId(key == HOME ? R.id.ts_tab_home : key == LIVE ? R.id.ts_tab_live : R.id.ts_tab_apps); tab.setGravity(Gravity.CENTER_VERTICAL);
            tab.setPadding(dp(13), dp(2), dp(13), dp(8)); tab.setFocusableInTouchMode(true);
            tab.setOnFocusChangeListener((v, focused) -> {
                tab.setTextColor(focused ? WHITE : key == page ? WHITE : MUTED);
                if (focused && !switchingPage) {
                    if (page == LIVE && live != null) live.navigationFocused();
                    else if (live == null && key != page) { managing = false; showPage(key); }
                }
                tab.setBackground(new TabMark(key == page, focused));
            });
            tab.setOnClickListener(v -> { managing = false; showPage(key); focusPage(); });
            tab.setOnKeyListener((v, code, event) -> {
                if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                        if (code == KeyEvent.KEYCODE_DPAD_RIGHT && index == order.length - 1 && headerTools.isShown()) {
                            vpnEntry.view().requestFocus();
                        } else {
                            int next = Math.max(0, Math.min(order.length - 1, index + (code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1)));
                            tabs[order[next]].requestFocus();
                        }
                    }
                    return true;
                }
                if (code != KeyEvent.KEYCODE_DPAD_DOWN && code != KeyEvent.KEYCODE_DPAD_UP) return false;
                if (code == KeyEvent.KEYCODE_DPAD_DOWN && key == page && event.getAction() == KeyEvent.ACTION_DOWN) focusPage();
                return true;
            });
            tabs[key] = tab;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -1); lp.setMarginEnd(dp(13)); row.addView(tab, lp);
        }
        View spacer = new View(this); row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
        LinearLayout tools = new LinearLayout(this); tools.setGravity(Gravity.CENTER_VERTICAL); tools.setId(R.id.ts_header_tools); headerTools = tools;
        row.addView(tools, new LinearLayout.LayoutParams(-2, -1));
        vpnEntry = new TvVpnEntry(this);
        vpnEntry.view().setOnKeyListener((v, code, event) -> {
            if (code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT
                    && code != KeyEvent.KEYCODE_DPAD_UP && code != KeyEvent.KEYCODE_DPAD_DOWN) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                if (code == KeyEvent.KEYCODE_DPAD_LEFT) tabs[APPS].requestFocus();
                else if (code == KeyEvent.KEYCODE_DPAD_RIGHT) settingsButton.requestFocus();
                else if (code == KeyEvent.KEYCODE_DPAD_DOWN) focusPage();
            }
            return true;
        });
        LinearLayout.LayoutParams vpnPosition = new LinearLayout.LayoutParams(dp(37), dp(37));
        vpnPosition.setMarginEnd(dp(8)); tools.addView(vpnEntry.view(), vpnPosition);
        settingsButton = iconButton(1, R.string.ts_settings, this::showSettings);
        settingsButton.setId(R.id.ts_settings_button);
        settingsButton.setOnKeyListener((v, code, event) -> {
            if (code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT
                    && code != KeyEvent.KEYCODE_DPAD_UP && code != KeyEvent.KEYCODE_DPAD_DOWN) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                if (code == KeyEvent.KEYCODE_DPAD_LEFT) vpnEntry.view().requestFocus();
                else if (code == KeyEvent.KEYCODE_DPAD_DOWN) focusPage();
            }
            return true;
        });
        tools.addView(settingsButton, new LinearLayout.LayoutParams(dp(37), dp(37)));
        clock = text("", 19, MUTED); clock.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        LinearLayout.LayoutParams time = new LinearLayout.LayoutParams(dp(78), -1); time.setMarginStart(dp(13)); tools.addView(clock, time);
        return row;
    }

    private View iconButton(int type, int label, Runnable action) {
        ImageView button = new ImageView(this); button.setId(View.generateViewId());
        button.setPadding(dp(7), dp(7), dp(7), dp(7)); button.setImageDrawable(new Icon(type, MUTED));
        button.setContentDescription(getString(label)); button.setFocusable(true);
        button.setOnFocusChangeListener((v, focus) -> {
            button.setImageDrawable(new Icon(type, focus ? WHITE : MUTED));
            button.setBackground(background(focus ? 0xff303540 : 0, 22, 0));
        });
        button.setOnClickListener(v -> action.run()); return button;
    }

    private void buildPages() {
        homePage = vertical();
        homeScroll = new ScrollView(this); homeScroll.setFillViewport(true);
        homeScroll.setVerticalScrollBarEnabled(false); homeScroll.setClipChildren(false);
        homeScroll.addView(homePage, new ScrollView.LayoutParams(-1, -2));
        homeScroll.setOnScrollChangeListener((v, x, y, oldX, oldY) -> homeArtwork.setTranslationY(-y));
        films = new FilmPanels(this, homePage, homeArtwork, () -> tabs[HOME].requestFocus(), () -> focusFirst(favorites), this::launchFilm);
        TextView favoritesHeading = text(R.string.ts_favorites, 14, WHITE);
        favoritesHeading.setPadding(dp(3), dp(5), 0, dp(5));
        homePage.addView(favoritesHeading, new LinearLayout.LayoutParams(-1, dp(29)));
        favoriteTiles = new Tiles(true); favorites = tiles(favoriteTiles, true); favorites.setId(R.id.ts_favorites);
        homePage.addView(favorites, new LinearLayout.LayoutParams(-1, dp(94)));
        films.appendRecommendations();
        // Keep the existing recent-app model available without making Home another app-list page.
        recentTitle = text(R.string.ts_recent, 13, MUTED);
        recentTiles = new Tiles(false); recent = tiles(recentTiles, true);
        pageHost.addView(homeScroll, new FrameLayout.LayoutParams(-1, -1));

        appsPage = vertical(); appsTitle = text(R.string.ts_installed, 13, MUTED);
        appsPage.addView(appsTitle, new LinearLayout.LayoutParams(-1, dp(28)));
        appTiles = new Tiles(false); allApps = tiles(appTiles, false); allApps.setId(R.id.ts_all_apps);
        appsPage.addView(allApps, new LinearLayout.LayoutParams(-1, 0, 1));
        pageHost.addView(appsPage, new FrameLayout.LayoutParams(-1, -1));
        if (live != null) root.addView(live.view(), root.indexOfChild(main), new FrameLayout.LayoutParams(-1, -1));

    }

    private View customize() {
        LinearLayout panel = new LinearLayout(this); panel.setGravity(Gravity.CENTER_VERTICAL);
        panel.setPadding(dp(25), dp(10), dp(22), dp(10)); panel.setBackground(background(0x7a12161c, 14, 0xff343941));
        LinearLayout copy = vertical(); copy.addView(text(R.string.ts_customize, 24, WHITE));
        TextView hint = text(R.string.ts_customize_hint, 12, MUTED); hint.setPadding(0, dp(7), dp(12), 0); copy.addView(hint);
        panel.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        TextView button = text(R.string.ts_manage, 13, BG); button.setGravity(Gravity.CENTER); button.setFocusable(true);
        button.setId(View.generateViewId()); button.setBackground(background(WHITE, 25, 0));
        button.setOnFocusChangeListener((v, focused) -> {
            button.setBackground(background(focused ? 0xffb7d5ff : WHITE, 25, 0));
            button.setScaleX(focused ? 1.04f : 1f); button.setScaleY(focused ? 1.04f : 1f);
        });
        button.setOnClickListener(v -> manage());
        panel.addView(button, new LinearLayout.LayoutParams(dp(123), dp(45))); return panel;
    }

    private RecyclerView tiles(Tiles adapter, boolean horizontal) {
        RecyclerView list = new RecyclerView(this); list.setId(View.generateViewId());
        list.setClipChildren(false); list.setClipToPadding(false); list.setPadding(dp(3), dp(8), dp(8), dp(4));
        list.setLayoutManager(horizontal ? new LinearLayoutManager(this, RecyclerView.HORIZONTAL, false)
                : new GridLayoutManager(this, 6));
        list.setItemAnimator(null); adapter.owner = list; list.setAdapter(adapter); list.setHasFixedSize(true); return list;
    }

    private void showPage(int next) {
        switchingPage = true;
        try {
        page = next; homeScroll.setVisibility(next == HOME ? View.VISIBLE : View.GONE);
        homeArtwork.setVisibility(next == HOME ? View.VISIBLE : View.GONE);
        appsPage.setVisibility(next == APPS ? View.VISIBLE : View.GONE);
        headerTools.setVisibility(next == LIVE ? View.INVISIBLE : View.VISIBLE);
        if (next != LIVE) navigation.setVisibility(View.VISIBLE);
        if (resumed && next == LIVE) wallpaper.stop();
        if (live != null) { live.view().setVisibility(next == LIVE ? View.VISIBLE : View.GONE); live.setActive(next == LIVE && resumed); }
        if (resumed) { if (next != LIVE) wallpaper.start(); restartIdle(); }
        for (int i = 0; i < tabs.length; i++) if (tabs[i] != null) {
            tabs[i].setTextColor(i == next || tabs[i].hasFocus() ? WHITE : MUTED);
            tabs[i].setTypeface(Typeface.create("sans-serif", i == next ? Typeface.BOLD : Typeface.NORMAL));
            tabs[i].setBackground(new TabMark(i == next, tabs[i].hasFocus()));
        }
        if (appTiles != null) render();
        } finally { switchingPage = false; }
        if (next == HOME) activateHome();
    }

    private void manage() { managing = true; showPage(APPS); focusPage(); }
    private void focusPage() {
        if (page == HOME) films.focusStart(); else if (page == LIVE && live != null) live.focus(); else focusFirst(allApps);
    }
    private void focusFirst(RecyclerView list) {
        if (list.getAdapter().getItemCount() == 0) { tabs[page].requestFocus(); return; }
        list.scrollToPosition(0);
        list.post(() -> { RecyclerView.ViewHolder h = list.findViewHolderForAdapterPosition(0); if (h != null) h.itemView.requestFocus(); });
    }

    private void loadApps() {
        if (destroyed) return;
        if (loadingApps) { reloadAppsPending = true; return; }
        loadingApps = true;
        Map<String, App> previous = new HashMap<>(byPackage);
        loader.execute(() -> {
            long start = android.os.SystemClock.elapsedRealtime();
            try {
                List<App> found = discover(previous);
                long appsReady = android.os.SystemClock.elapsedRealtime();
                if (found.isEmpty() && !previous.isEmpty()) throw new IllegalStateException("Applications temporarily unavailable");
                handler.post(() -> {
                    if (destroyed) return;
                    applyApps(found, true);
                    if (restoreTileFocus && returnPackage != null) restoreFocus(returnPackage);
                    requestCatalog(false);
                });
                FilmCatalog.removeLegacy(this);
                FilmCatalog catalog = FilmCatalog.read(this);
                long filmsReady = android.os.SystemClock.elapsedRealtime();
                handler.post(() -> { if (!destroyed) displayCatalog(catalog); });
                if (!Thread.currentThread().isInterrupted()) {
                    TvStyleCache.write(this, found);
                    TvStyleCache.writeFilms(this, catalog);
                }
                Log.i("TvHome.Load", "Validated home apps=" + found.size() + ", films=" + catalog.entries.size()
                        + ", scan=" + (appsReady - start) + "ms, films=" + (filmsReady - appsReady)
                        + "ms, snapshot=" + (android.os.SystemClock.elapsedRealtime() - filmsReady) + "ms");
            } catch (Exception failure) { Log.i("TvHome.Load", "Keeping home cache: " + failure.getClass().getSimpleName()); }
            finally {
                handler.post(() -> {
                    loadingApps = false;
                    if (!destroyed && reloadAppsPending) { reloadAppsPending = false; loadApps(); }
                });
            }
        });
    }

    private void applyApps(List<App> found, boolean seed) {
        apps.clear(); apps.addAll(found); byPackage.clear();
        for (App app : apps) byPackage.put(app.pkg, app);
        if (seed) seedFavorites();
        loaded = true; render();
    }

    // Cache decoding and network fetching use separate workers: slow HTTP never blocks app discovery.
    private void activateHome() {
        catalogCheckPending = true;
        requestCatalog(false);
    }
    private void requestCatalog(boolean manual) {
        if (!manual && (page != HOME || !catalogCheckPending)) return;
        if (!resumed || !loaded || checkSelfPermission(android.Manifest.permission.INTERNET) != PackageManager.PERMISSION_GRANTED) return;
        catalogCheckPending = false;
        if (catalogRepository == null) catalogRepository = FilmCatalogRepository.get(this);
        if (catalogRepository.request(filmRefresh, manual)) films.refreshState(true, false);
    }

    void displayCatalog(FilmCatalog catalog) {
        String focus = films.focusToken();
        View previous = getCurrentFocus(); int scroll = homeScroll.getScrollY();
        switchingPage = true;
        try {
            films.setCatalog(catalog); render();
            if (focus != null && !films.restoreFocus(focus)) tabs[page].requestFocus();
            else if (focus == null && previous != null && previous.isAttachedToWindow()) previous.requestFocus();
            homeScroll.scrollTo(0, scroll);
        } finally { switchingPage = false; }
    }

    private List<App> discover(Map<String, App> previous) {
        PackageManager pm = getPackageManager(); Map<String, ResolveInfo> found = new LinkedHashMap<>();
        // Prefer real TV entry points, then include side-loaded apps that expose only a normal launcher.
        for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            for (ResolveInfo ri : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category), 0)) {
                String pkg = ri.activityInfo.packageName;
                if (pkg.equals(getPackageName()) || !ri.activityInfo.exported || !ri.activityInfo.enabled) continue;
                if (!found.containsKey(pkg)) found.put(pkg, ri);
            }
        }
        Set<String> homes = new HashSet<>();
        for (ResolveInfo ri : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0))
            homes.add(ri.activityInfo.packageName);
        List<App> result = new ArrayList<>();
        for (Map.Entry<String, ResolveInfo> entry : found.entrySet()) {
            String pkg = entry.getKey(); ResolveInfo ri = entry.getValue();
            if (homes.contains(pkg) || config.hiddenApps.contains(pkg)
                    || pkg.equals("com.android.vending") || pkg.equals("com.google.android.gms")
                    || pkg.equals("com.google.android.gsf")) continue;
            try {
                String label = Cards.cleanLabel(ri.loadLabel(pm).toString(), pkg);
                String stamp = ri.activityInfo.applicationInfo.sourceDir;
                if (stamp == null) stamp = "";
                App cached = previous.get(pkg);
                Drawable art = cached != null && stamp.equals(cached.stamp) ? cached.art
                        : TvAppArtwork.create(this, pkg, ri.activityInfo.loadBanner(pm), ri.loadIcon(pm));
                result.add(new App(pkg, label, new ComponentName(pkg, ri.activityInfo.name), art, stamp));
            } catch (RuntimeException ignored) { /* A package can be replaced during this read. */ }
        }
        Collator collator = Collator.getInstance(); result.sort((a, b) -> collator.compare(a.label, b.label)); return result;
    }

    private void seedFavorites() {
        if (state.getBoolean("seeded", false) || apps.isEmpty()) return;
        Set<String> selected = LibraryApps.load(this), removed = LibraryApps.loadRemoved(this);
        if (selected.isEmpty() && config.dockApps.isEmpty() && removed.isEmpty()) {
            int count = 0;
            for (App app : apps) {
                if (count++ >= 5) break;
                if (!LibraryApps.save(this, app.pkg, true)) return;
            }
        }
        state.edit().putBoolean("seeded", true).apply();
    }

    private List<App> favoriteApps() {
        Set<String> selected = new HashSet<>(selectedFavorites);
        List<String> available = new ArrayList<>();
        for (App app : apps) if (selected.contains(app.pkg)) available.add(app.pkg);
        List<App> result = new ArrayList<>();
        for (String pkg : TvStyleModel.ordered(favoriteOrder, available)) result.add(byPackage.get(pkg));
        return result;
    }

    private void render() {
        if (favoriteTiles == null) return;
        selectedFavorites.clear(); selectedFavorites.addAll(config.dockApps);
        selectedFavorites.addAll(LibraryApps.load(this)); selectedFavorites.removeAll(LibraryApps.loadRemoved(this));
        favoriteTiles.set(favoriteApps()); appTiles.set(apps);
        appsTitle.setText(managing ? R.string.ts_manage : loaded ? R.string.ts_installed : R.string.ts_loading);
        List<App> history = new ArrayList<>();
        for (App app : apps) if (LastOpened.get(this, app.pkg) > 0) history.add(app);
        history.sort((a, b) -> Long.compare(LastOpened.get(this, b.pkg), LastOpened.get(this, a.pkg)));
        if (history.size() > 8) history = new ArrayList<>(history.subList(0, 8));
        recentTiles.set(history); recent.setVisibility(history.isEmpty() ? View.GONE : View.VISIBLE);
        recentTitle.setVisibility(history.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void toggleFavorite(App app) {
        boolean selected = isFavorite(app.pkg);
        if (!LibraryApps.save(this, app.pkg, !selected)) { toast(R.string.ts_save_failed); return; }
        if (!selected && !favoriteOrder.contains(app.pkg)) { favoriteOrder.add(app.pkg); saveOrder(); }
        returnPackage = app.pkg; render(); restoreFocus(app.pkg);
        Toast.makeText(this, getString(selected ? R.string.ts_unpin : R.string.ts_pin) + " · " + app.label, Toast.LENGTH_SHORT).show();
    }
    private boolean isFavorite(String pkg) {
        return selectedFavorites.contains(pkg);
    }
    private void menu(App app) {
        List<String> labels = new ArrayList<>(); List<Runnable> actions = new ArrayList<>();
        labels.add(getString(R.string.ts_open)); actions.add(() -> launch(app));
        labels.add(getString(isFavorite(app.pkg) ? R.string.ts_unpin : R.string.ts_pin)); actions.add(() -> toggleFavorite(app));
        List<App> favs = favoriteApps(); List<String> order = new ArrayList<>(); for (App a : favs) order.add(a.pkg);
        int position = order.indexOf(app.pkg);
        if (position > 0) { labels.add(getString(R.string.ts_move_left)); actions.add(() -> move(app.pkg, order, -1)); }
        if (position >= 0 && position < order.size() - 1) { labels.add(getString(R.string.ts_move_right)); actions.add(() -> move(app.pkg, order, 1)); }
        Intent info = SystemSettings.appInfo(this, app.pkg);
        if (info != null) { labels.add(getString(R.string.ts_details)); actions.add(() -> open(info)); }
        new AlertDialog.Builder(this).setTitle(app.label).setItems(labels.toArray(new String[0]), (d, i) -> actions.get(i).run()).show();
    }
    private void move(String key, List<String> order, int direction) {
        favoriteOrder.clear(); favoriteOrder.addAll(TvStyleModel.move(order, key, direction)); saveOrder(); render(); restoreFocus(key);
    }
    private void readOrder() {
        try {
            JSONArray a = new JSONArray(state.getString("favorite_order", "[]"));
            for (int i = 0; i < Math.min(128, a.length()); i++) { String key = a.optString(i); if (!key.isEmpty() && !favoriteOrder.contains(key)) favoriteOrder.add(key); }
        } catch (org.json.JSONException ignored) { }
        if (favoriteOrder.isEmpty()) favoriteOrder.addAll(config.dockApps);
    }
    private void saveOrder() { state.edit().putString("favorite_order", new JSONArray(favoriteOrder).toString()).apply(); }

    private void restoreFocus(String key) {
        RecyclerView list = page == HOME ? favorites : allApps;
        Tiles adapter = (Tiles) list.getAdapter(); int position = -1;
        for (int i = 0; i < adapter.items.size(); i++) if (adapter.items.get(i).pkg.equals(key)) { position = i; break; }
        if (position < 0) return;
        final int target = position; list.scrollToPosition(target);
        list.post(() -> { if (!resumed) return; RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(target); if (holder != null) holder.itemView.requestFocus(); });
    }
    private void launch(App app) {
        returnPackage = app.pkg; restoreTileFocus = true;
        // Keep a normal app launch in this desktop task, so Back returns here even while the
        // preview is not the system HOME owner. Single-task apps may still choose their own task.
        Intent intent = new Intent(Intent.ACTION_MAIN).setComponent(app.component);
        if ("com.android.tv.settings".equals(app.pkg)) intent = tvSettingsIntent();
        try { startActivity(intent); LastOpened.record(this, app.pkg); }
        catch (RuntimeException e) { toast(R.string.ts_unavailable); }
    }
    private void open(Intent intent) { try { startActivity(intent); } catch (RuntimeException e) { toast(R.string.ts_unavailable); } }
    private void launchFilm(FilmCatalog.Entry entry) {
        Intent intent = entry.intent();
        if (intent == null || !RecommendationPlatform.installed(this).containsKey(entry.platform)
                || getPackageManager().resolveActivity(intent, 0) == null) {
            toast(R.string.ts_unavailable); loadApps(); return;
        }
        restoreTileFocus = false; returnPackage = entry.platform.packageName;
        try { startActivity(intent); LastOpened.record(this, entry.platform.packageName); }
        catch (RuntimeException failure) { toast(R.string.ts_unavailable); }
    }

    private Intent tvSettingsIntent() {
        Intent nativeSettings = SystemSettings.vendorIntent(this);
        return nativeSettings != null ? nativeSettings : SystemSettings.intent(this, Settings.ACTION_SETTINGS);
    }
    private void showSettings() {
        if (settingsDialog != null && settingsDialog.isShowing()) return;
        String[] names = {getString(R.string.ts_wallpaper), getString(R.string.ts_system), getString(R.string.ts_manage), getString(R.string.ts_refresh_films)};
        settingsDialog = new AlertDialog.Builder(this).setTitle(R.string.ts_settings).setItems(names, (d, i) -> {
            if (i == 0) open(new Intent(this, WallpaperActivity.class));
            else if (i == 1) open(tvSettingsIntent());
            else if (i == 2) manage();
            else requestCatalog(true);
        }).show();
        settingsDialog.setOnDismissListener(dialog -> { if (settingsDialog == dialog) settingsDialog = null; });
    }
    private RecyclerView parentList(View tile) { return tile.getParent() instanceof RecyclerView ? (RecyclerView) tile.getParent() : null; }

    private void toast(int message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }

    @Override protected void onResume() {
        super.onResume();
        if (!usesTvStyleHome()) return; resumed = true;
        if (vpnEntry != null) vpnEntry.resume();
        long current = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE).getLong(Config.SETTINGS_REVISION_KEY, 0);
        if (current != revision) { recreate(); return; }
        if (page != LIVE) wallpaper.start();
        if (live != null) live.setActive(page == LIVE);
        if (page == HOME) activateHome();
        handler.removeCallbacks(tick); tick.run(); restartIdle(); loadApps();
    }
    @Override protected void onStart() {
        super.onStart();
        if (!usesTvStyleHome()) return; IntentFilter filter = new IntentFilter(); filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED); filter.addAction(Intent.ACTION_PACKAGE_CHANGED); filter.addDataScheme("package");
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(packages, filter, Context.RECEIVER_NOT_EXPORTED); else registerReceiver(packages, filter);
        registered = true;
    }
    @Override protected void onPause() {
        super.onPause();
        if (!usesTvStyleHome()) return; resumed = false; if (live != null) live.setActive(false); wallpaper.stop(); handler.removeCallbacks(tick); handler.removeCallbacks(idle);
    }
    @Override protected void onStop() { super.onStop(); if (!usesTvStyleHome()) return; if (registered) { unregisterReceiver(packages); registered = false; } }
    @Override protected void onDestroy() { destroyed = true; super.onDestroy(); if (!usesTvStyleHome()) return; if (vpnEntry != null) vpnEntry.close(); if (live != null) live.close(); wallpaper.close(); films.close(); if (catalogRepository != null) catalogRepository.remove(filmRefresh); loader.shutdownNow(); handler.removeCallbacksAndMessages(null); }
    @Override public void onUserInteraction() { super.onUserInteraction(); if (usesTvStyleHome()) restartIdle(); }
    private void restartIdle() { handler.removeCallbacks(idle); if (resumed && config.homeIdleClockMinutes > 0 && !(live != null && live.isWatching())) handler.postDelayed(idle, config.homeIdleClockMinutes * 60_000L); }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out); if (!usesTvStyleHome()) return; out.putInt("page", page); out.putBoolean("managing", managing);
        out.putString("focus", returnPackage);
    }
    @Override protected void onNewIntent(Intent intent) { super.onNewIntent(intent); if (!usesTvStyleHome()) return; managing = false; returnPackage = null; restoreTileFocus = false; showPage(HOME); homeScroll.scrollTo(0, 0); tabs[HOME].requestFocus(); }
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (usesTvStyleHome() && (page == HOME || page == APPS) && event.getKeyCode() == KeyEvent.KEYCODE_MENU) {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) showSettings();
            return true;
        }
        if (usesTvStyleHome() && live != null && live.dispatchKey(event)) return true;
        return super.dispatchKeyEvent(event);
    }
    @Override public void onBackPressed() {
        if (!usesTvStyleHome()) { super.onBackPressed(); return; }
        if (page == LIVE && live != null && live.back()) return;
        if (page != HOME || managing) { managing = false; showPage(HOME); tabs[HOME].requestFocus(); return; }
        homeScroll.smoothScrollTo(0, 0);
        tabs[HOME].requestFocus();
    }

    static Drawable tileArtwork(Drawable art, android.content.res.Resources resources) {
        return art.getConstantState() == null ? art : art.getConstantState().newDrawable(resources).mutate();
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private TextView text(int resource, float size, int color) { return text(getString(resource), size, color); }
    private TextView text(String value, float size, int color) {
        TextView label = new TextView(this); label.setText(value); label.setTextSize(size); label.setTextColor(color);
        label.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL)); label.setIncludeFontPadding(false); return label;
    }
    private LinearLayout vertical() { LinearLayout layout = new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL); layout.setClipChildren(false); layout.setClipToPadding(false); return layout; }
    private GradientDrawable background(int color, float radius, int stroke) {
        GradientDrawable shape = new GradientDrawable(); shape.setColor(color); shape.setCornerRadius(dp(radius));
        if (stroke != 0) shape.setStroke(dp(1.5f), stroke); return shape;
    }
    static final class App {
        final String pkg, label, stamp; final ComponentName component; final Drawable art;
        App(String pkg, String label, ComponentName component, Drawable art, String stamp) {
            this.pkg = pkg; this.label = label; this.component = component; this.art = art; this.stamp = stamp;
        }
    }

    private final class Tiles extends RecyclerView.Adapter<Tile> {
        final List<App> items = new ArrayList<>(); final boolean add;
        RecyclerView owner;
        List<App> pending;
        List<String> rendered = Collections.emptyList();
        boolean updatePosted;
        Tiles(boolean add) { this.add = add; setHasStableIds(true); }
        void set(List<App> next) {
            pending = new ArrayList<>(next);
            if (!updatePosted) applyPending();
        }
        private void applyPending() {
            if (destroyed || pending == null) return;
            // Focus can move to a header tab during RecyclerView's own layout/restore pass.
            // Never mutate or notify an adapter from that callback; coalesce for the next frame.
            if (owner != null && owner.isComputingLayout()) {
                updatePosted = true;
                owner.postOnAnimation(() -> { updatePosted = false; applyPending(); });
                return;
            }
            List<String> signature = new ArrayList<>();
            for (App app : pending) signature.add(app.pkg + "\n" + app.label + "\n" + isFavorite(app.pkg));
            if (!rendered.equals(signature)) {
                items.clear(); items.addAll(pending); rendered = signature;
                notifyDataSetChanged();
            }
            pending = null;
        }
        @Override public long getItemId(int position) {
            if (position >= items.size()) return Long.MIN_VALUE;
            long id = 0xcbf29ce484222325L;
            for (char c : items.get(position).pkg.toCharArray()) { id ^= c; id *= 0x100000001b3L; }
            return id;
        }
        @Override public int getItemCount() { return items.size() + (add ? 1 : 0); }
        @Override public Tile onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            LinearLayout tile = vertical(); tile.setId(View.generateViewId()); tile.setFocusable(true); tile.setClickable(true);
            tile.setPadding(dp(5), dp(4), dp(10), dp(2));
            boolean horizontal = ((RecyclerView) parent).getLayoutManager() instanceof LinearLayoutManager
                    && !(((RecyclerView) parent).getLayoutManager() instanceof GridLayoutManager);
            boolean favoriteRow = add && horizontal;
            int width = horizontal ? dp(145) : Math.max(dp(100), (parent.getMeasuredWidth() - dp(8)) / 6);
            tile.setLayoutParams(new RecyclerView.LayoutParams(width, dp(favoriteRow ? 86 : 116)));
            FrameLayout card = new FrameLayout(TvStyleActivity.this);
            card.setBackground(background(0xff202731, 5, 0)); card.setClipToOutline(true);
            tile.addView(card, new LinearLayout.LayoutParams(-1, dp(74)));
            ImageView image = new ImageView(TvStyleActivity.this); image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            card.addView(image, new FrameLayout.LayoutParams(-1, -1));
            TextView badge = text("★", 11, WHITE); badge.setGravity(Gravity.CENTER);
            badge.setBackground(background(0xd9202630, 11, 0));
            FrameLayout.LayoutParams mark = new FrameLayout.LayoutParams(dp(21), dp(21), Gravity.TOP | Gravity.END);
            mark.topMargin = dp(5); mark.setMarginEnd(dp(5)); card.addView(badge, mark);
            TextView name = text("", 12, MUTED); name.setGravity(Gravity.CENTER); name.setSingleLine(true); name.setEllipsize(TextUtils.TruncateAt.END);
            name.setVisibility(add ? View.GONE : View.VISIBLE);
            LinearLayout.LayoutParams caption = new LinearLayout.LayoutParams(-1, dp(favoriteRow ? 20 : 24));
            caption.topMargin = dp(favoriteRow ? 5 : 7); tile.addView(name, caption);
            return new Tile(tile, card, image, name, badge);
        }
        @Override public void onBindViewHolder(@NonNull Tile holder, int position) {
            App app = position < items.size() ? items.get(position) : null;
            // Each ImageView needs its own Drawable bounds/callback. The same app is visible
            // in favourites, recents and all apps; only the immutable bitmap may be shared.
            Drawable art = app == null ? new Icon(3, MUTED) : app.art;
            if (app != null) art = tileArtwork(art, getResources());
            holder.image.setImageDrawable(art);
            holder.image.setScaleType(app == null ? ImageView.ScaleType.CENTER_INSIDE : ImageView.ScaleType.FIT_CENTER);
            holder.name.setText(app == null ? getString(R.string.ts_add) : app.label);
            holder.badge.setVisibility(app != null && isFavorite(app.pkg) && !add ? View.VISIBLE : View.GONE);
            holder.itemView.setContentDescription(app == null ? getString(R.string.ts_add)
                    : isFavorite(app.pkg) ? getString(R.string.ts_favorite_description, app.label) : app.label);
            holder.itemView.setOnClickListener(v -> { if (app == null) manage(); else if (managing && page == APPS) toggleFavorite(app); else launch(app); });
            holder.itemView.setOnLongClickListener(v -> { if (app == null) manage(); else menu(app); return true; });
            holder.itemView.setOnFocusChangeListener((v, focused) -> {
                holder.card.animate().cancel(); holder.card.setScaleX(focused ? 1.075f : 1); holder.card.setScaleY(focused ? 1.075f : 1);
                holder.card.setElevation(focused ? dp(8) : 0); holder.name.setTextColor(focused ? WHITE : MUTED);
                holder.card.setForeground(focused ? background(0, 5, 0xffe8eef8) : null);
                if (focused) { returnPackage = app == null ? null : app.pkg; restoreTileFocus = true; }
            });
            boolean focused = holder.itemView.hasFocus();
            holder.card.setScaleX(focused ? 1.075f : 1); holder.card.setScaleY(focused ? 1.075f : 1);
            holder.card.setForeground(focused ? background(0, 5, 0xffe8eef8) : null);
            holder.name.setTextColor(focused ? WHITE : MUTED);
            holder.itemView.setOnKeyListener((v, code, event) -> {
                if (page == HOME && parentList(holder.itemView) == favorites
                        && (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN)) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN) {
                        if (code == KeyEvent.KEYCODE_DPAD_UP) films.focusStart(); else films.focusMovies();
                    }
                    return true;
                }
                if (code != KeyEvent.KEYCODE_DPAD_UP) return false;
                int pos = holder.getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return false;
                if (page == HOME) return false;
                if (pos < 6) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN) {
                        tabs[page].requestFocus();
                    }
                    return true;
                }
                return false;
            });
        }
    }
    private static final class Tile extends RecyclerView.ViewHolder {
        final FrameLayout card; final ImageView image; final TextView name, badge;
        Tile(View view, FrameLayout card, ImageView image, TextView name, TextView badge) { super(view); this.card = card; this.image = image; this.name = name; this.badge = badge; }
    }

    private final class TabMark extends Drawable {
        private final boolean selected, focused;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        TabMark(boolean selected, boolean focused) { this.selected = selected; this.focused = focused; }
        @Override public void draw(@NonNull Canvas canvas) {
            Rect r = getBounds();
            if (focused && !selected) {
                paint.setColor(0x603e5265);
                canvas.drawRoundRect(r.left, r.top, r.right, r.bottom - dp(6), dp(9), dp(9), paint);
            }
            if (!selected) return;
            paint.setColor(WHITE);
            float middle = r.exactCenterX();
            canvas.drawRoundRect(middle - dp(12), r.bottom - dp(3), middle + dp(12), r.bottom,
                    dp(2), dp(2), paint);
        }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** Small original vector marks; independent of Google fonts, icons and launcher resources. */
    private static final class Icon extends Drawable {
        final int type, color; final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Icon(int type, int color) { this.type = type; this.color = color; }
        @Override public int getIntrinsicWidth() { return type == 3 ? 88 : 24; }
        @Override public int getIntrinsicHeight() { return type == 3 ? 88 : 24; }
        @Override public void draw(@NonNull Canvas canvas) {
            Rect b = getBounds(); int save = canvas.save(); canvas.translate(b.left, b.top); canvas.scale(b.width() / 24f, b.height() / 24f);
            paint.setColor(color); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1.8f); paint.setStrokeCap(Paint.Cap.ROUND);
            if (type == 0) { canvas.drawCircle(10, 10, 6, paint); canvas.drawLine(14.5f, 14.5f, 21, 21, paint); }
            else if (type == 1) {
                Path gear = new Path();
                for (int i = 0; i < 32; i++) {
                    double a = Math.PI * i / 16; float r = (i % 4 == 0 || i % 4 == 3) ? 10 : 8;
                    float x = 12 + (float)Math.cos(a) * r, y = 12 + (float)Math.sin(a) * r;
                    if (i == 0) gear.moveTo(x, y); else gear.lineTo(x, y);
                }
                gear.close(); canvas.drawPath(gear, paint); canvas.drawCircle(12, 12, 3.2f, paint);
            } else { canvas.drawLine(12, 6, 12, 18, paint); canvas.drawLine(6, 12, 18, 12, paint); }
            canvas.restoreToCount(save);
        }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }
}
