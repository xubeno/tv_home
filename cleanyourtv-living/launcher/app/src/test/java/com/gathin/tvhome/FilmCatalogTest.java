package com.gathin.tvhome;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.util.List;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class FilmCatalogTest {
    static JSONObject item(String platform, String id, String title, String kind) throws Exception {
        String type = platform.equals("bilibili") ? "ugc" : "show";
        return new JSONObject().put("id", platform + "_" + (platform.equals("bilibili") ? "ugc_" : "") + id)
                .put("platform", platform).put("content_id", id).put("content_type", type).put("part_id", "777")
                .put("title", title).put("kind", kind).put("checked_at", System.currentTimeMillis())
                .put("tv_check", platform.equals("tencent") ? "tencent_tv_catalog" : platform.equals("mango") ? "mango_ott_catalog"
                        : platform.equals("bilibili") ? "bilibili_tv_detail" : "native_verified")
                .put("verified_version", "14.0.1.15");
    }
    static JSONObject sample() throws Exception {
        return new JSONObject().put("schema", 2).put("items", new JSONArray()
                .put(item("tencent", "samplemovie", "电影测试", "movie").put("subtitle", "演员甲").put("genres", new JSONArray().put("剧情")))
                .put(item("tencent", "sampletv00", "剧集测试", "tv").put("genres", new JSONArray().put("悬疑"))));
    }
    @Test public void categoriesSearchAndSourceSearchWork() throws Exception {
        FilmCatalog catalog = new FilmCatalog(FilmCatalog.parse(sample()), "2026-11-29");
        assertEquals(1, catalog.select("movie", "", "").size());
        assertEquals("tencent_sampletv00", catalog.select("", "悬疑", "").get(0).id);
        assertEquals(1, catalog.select("", "", "演员甲").size());
        assertEquals(2, catalog.select("", "", "腾讯").size());
    }
    @Test public void duplicatePreferenceIsTencentThenYoukuThenBiliThenMango() throws Exception {
        JSONArray items = new JSONArray()
                .put(item("mango", "321", "欢迎来龙餐馆", "movie"))
                .put(item("bilibili", "117684452728667", "欢迎来龙餐馆", "movie"))
                .put(item("youku", "defb2de92bf046259ffb", "欢迎来龙餐馆", "movie"))
                .put(item("tencent", "samplemovie", "欢迎来龙餐馆", "movie"));
        JSONObject root = new JSONObject().put("schema", 2).put("items", items);
        List<FilmCatalog.Entry> raw = FilmCatalog.parseCandidates(root);
        assertEquals(4, raw.size());
        for (RecommendationPlatform expected : RecommendationPlatform.values()) {
            assertEquals(1, FilmCatalog.merge(raw).size()); assertEquals(expected, FilmCatalog.merge(raw).get(0).platform);
            raw.removeIf(entry -> entry.platform == expected);
        }
    }
    @Test public void punctuationMergesButSeasonsAndKnownRemakesStaySeparate() throws Exception {
        JSONArray items = new JSONArray().put(item("mango", "321", "八仙！", "movie"))
                .put(item("tencent", "samplemovie", "八仙!", "movie"))
                .put(item("tencent", "sampleseas1", "剧集 第1季", "tv"))
                .put(item("mango", "123", "剧集 第2季", "tv"))
                .put(item("tencent", "sampleremak1", "同名电影", "movie").put("year", 2000))
                .put(item("mango", "456", "同名电影", "movie").put("year", 2026));
        assertEquals(5, FilmCatalog.parse(new JSONObject().put("schema", 2).put("items", items)).size());
    }
    @Test public void legacyDataUnverifiedContentAndUnsafePathsAreRejected() throws Exception {
        JSONObject root = sample(); root.getJSONArray("items")
                .put(item("tencent", "badpath123", "bad", "tv").put("id", "../config"))
                .put(item("youku", "unknownshow000", "未知影片", "tv"))
                .put(item("bilibili", "123", "未检查", "tv").put("tv_check", "web_only"));
        assertEquals(2, FilmCatalog.parse(root).size());
        root.put("schema", 1); assertTrue(FilmCatalog.parse(root).isEmpty());
    }
    @Test public void linksKeepPlatformIdentityAndLargeVideoIds() throws Exception {
        FilmCatalog.Entry entry = new FilmCatalog.Entry(item("bilibili", "117684452728667", "测试", "tv"));
        assertEquals("com.xiaodianshi.tv.yst", entry.intent().getPackage());
        assertEquals("117684452728667", entry.intent().getData().getQueryParameter("avId"));
        assertNull(RecommendationPlatform.TENCENT.uri("../escape", "show", ""));
        assertNull(RecommendationPlatform.MANGO.uri("123", "show", "0"));
    }
    @Test public void legacyCleanupPreservesWallpaperConfigAndNewCache() throws Exception {
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        java.io.File dir = com.gathin.tvhome.Config.dir(context); assertNotNull(dir); dir.mkdirs();
        java.nio.file.Files.write(new java.io.File(dir,"config.json").toPath(),new byte[]{1,2,3});
        java.nio.file.Files.write(new java.io.File(dir,"wallpaper.jpg").toPath(),new byte[]{4,5,6});
        java.nio.file.Files.write(new java.io.File(dir,FilmCatalog.FILE).toPath(),sample().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        for (String suffix : new String[]{"", ".bak", ".new"}) java.nio.file.Files.write(new java.io.File(dir,"film_catalog.json"+suffix).toPath(),new byte[]{7});
        java.io.File images = new java.io.File(dir,"recommendations"); images.mkdir();
        java.nio.file.Files.write(new java.io.File(images,"123-poster.jpg").toPath(),new byte[]{8});
        FilmCatalog.removeLegacy(context);
        assertFalse(new java.io.File(dir,"film_catalog.json").exists()); assertFalse(images.exists());
        assertArrayEquals(new byte[]{1,2,3},java.nio.file.Files.readAllBytes(new java.io.File(dir,"config.json").toPath()));
        assertArrayEquals(new byte[]{4,5,6},java.nio.file.Files.readAllBytes(new java.io.File(dir,"wallpaper.jpg").toPath()));
        assertEquals(2,FilmCatalog.parse(FilmCatalog.readRoot(dir)).size());
    }
    @Test public void installationDetectionIgnoresUninstalledAndDisabledApps() throws Exception {
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.pm.PackageManager pm = context.getPackageManager();
        assertTrue(RecommendationPlatform.installed(context).isEmpty());
        String pkg = RecommendationPlatform.TENCENT.packageName;
        android.content.pm.PackageInfo info = new android.content.pm.PackageInfo(); info.packageName=pkg; info.versionName="20.4.0.2013";
        info.applicationInfo=new android.content.pm.ApplicationInfo(); info.applicationInfo.packageName=pkg; info.applicationInfo.enabled=true;
        org.robolectric.Shadows.shadowOf(pm).installPackage(info);
        android.content.pm.ResolveInfo resolve = new android.content.pm.ResolveInfo(); resolve.activityInfo = new android.content.pm.ActivityInfo();
        resolve.activityInfo.packageName=pkg; resolve.activityInfo.name=pkg+".Main"; resolve.activityInfo.applicationInfo=info.applicationInfo;
        org.robolectric.Shadows.shadowOf(pm).addResolveInfoForIntent(new android.content.Intent(android.content.Intent.ACTION_MAIN)
                .addCategory(android.content.Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage(pkg),resolve);
        assertTrue(RecommendationPlatform.installed(context).containsKey(RecommendationPlatform.TENCENT));
        pm.setApplicationEnabledSetting(pkg,android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,0);
        assertFalse(RecommendationPlatform.installed(context).containsKey(RecommendationPlatform.TENCENT));
    }
    @Test public void staleMoviesRemainInFullAndFirstFrameCachesWithoutBypassingInstallationChecks() throws Exception {
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.pm.PackageManager pm = context.getPackageManager(); String pkg = RecommendationPlatform.MANGO.packageName;
        android.content.pm.PackageInfo info = new android.content.pm.PackageInfo(); info.packageName = pkg; info.versionName = "7.1";
        info.applicationInfo = new android.content.pm.ApplicationInfo(); info.applicationInfo.packageName = pkg; info.applicationInfo.enabled = true;
        org.robolectric.Shadows.shadowOf(pm).installPackage(info);
        android.content.pm.ResolveInfo resolve = new android.content.pm.ResolveInfo(); resolve.activityInfo = new android.content.pm.ActivityInfo();
        resolve.activityInfo.packageName = pkg; resolve.activityInfo.name = pkg + ".Main"; resolve.activityInfo.applicationInfo = info.applicationInfo;
        org.robolectric.Shadows.shadowOf(pm).addResolveInfoForIntent(new android.content.Intent(android.content.Intent.ACTION_MAIN)
                .addCategory(android.content.Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage(pkg), resolve);
        java.io.File dir = com.gathin.tvhome.Config.dir(context), images = new java.io.File(dir, FilmCatalog.ARTWORK);
        assertTrue(images.isDirectory() || images.mkdirs());
        JSONArray items = new JSONArray(); android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(2, 3, android.graphics.Bitmap.Config.ARGB_8888);
        for (int i = 0; i < 12; i++) {
            org.json.JSONObject movie = item("mango", "" + (300 + i), "电影" + i, "movie")
                    .put("checked_at", System.currentTimeMillis() - java.util.concurrent.TimeUnit.DAYS.toMillis(90)); items.put(movie);
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(images, movie.getString("id") + "-poster.jpg"))) {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
            }
        }
        java.nio.file.Files.write(new java.io.File(dir, FilmCatalog.FILE).toPath(), new JSONObject().put("schema", 2).put("items", items).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        FilmCatalog full = FilmCatalog.read(context);
        assertEquals(12, full.entries.size());
        TvStyleCache.writeFilms(context, full);
        FilmCatalog preview = FilmCatalog.readPreview(context);
        assertEquals(12, preview.select("movie", "", "").size());
        assertEquals(8, preview.entries.stream().filter(entry -> entry.poster != null).count());
        assertEquals(12, FilmCatalog.read(context).entries.stream().filter(entry -> entry.poster != null).count());
        // Eligibility/order can change without changing the source file's update timestamp.
        items.remove(0);
        java.nio.file.Files.write(new java.io.File(dir, FilmCatalog.FILE).toPath(), new JSONObject().put("schema", 2).put("items", items).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        TvStyleCache.writeFilms(context, FilmCatalog.read(context));
        assertEquals(8, FilmCatalog.readPreview(context).entries.stream().filter(entry -> entry.poster != null).count());
        pm.setApplicationEnabledSetting(pkg, android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER, 0);
        assertTrue(FilmCatalog.readPreview(context).entries.isEmpty());
    }
    @Test public void missingAndFutureCheckTimesRemainInvalidButAgeAloneDoesNotExpireContent() throws Exception {
        long now = System.currentTimeMillis();
        JSONObject movie = item("mango", "321", "电影", "movie");
        assertTrue(new FilmCatalog.Entry(movie.put("checked_at", now - java.util.concurrent.TimeUnit.DAYS.toMillis(365))).hasValidCheckTime(now));
        assertFalse(new FilmCatalog.Entry(movie.put("checked_at", 0)).hasValidCheckTime(now));
        assertFalse(new FilmCatalog.Entry(movie.put("checked_at", now + java.util.concurrent.TimeUnit.HOURS.toMillis(1))).hasValidCheckTime(now));
    }
}
