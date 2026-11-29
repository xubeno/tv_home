package com.gathin.tvhome;

import android.graphics.Bitmap;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class FilmCatalogRepositoryTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();
    private File dir; private byte[] image;
    private final Map<RecommendationPlatform, String> mango = Collections.singletonMap(RecommendationPlatform.MANGO, "7.1");
    @Before public void setup() throws Exception {
        dir = folder.getRoot(); ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        Bitmap.createBitmap(4, 6, Bitmap.Config.RGB_565).compress(Bitmap.CompressFormat.PNG, 100, buffer); image = buffer.toByteArray();
    }
    private byte[] bytes(JSONObject value) { return value.toString().getBytes(StandardCharsets.UTF_8); }
    private byte[] response(String url, String body, int max, long deadline) throws Exception {
        if (RecommendationHttp.artworkUrl(url)) return image;
        if (url.startsWith(PlatformRecommendations.MANGO_DETAIL)) {
            String id = url.substring(url.lastIndexOf('=') + 1);
            return bytes(new JSONObject().put("code",200).put("data",new JSONObject().put("info",new JSONObject()
                    .put("clipId",id).put("title","片目"+id).put("detail",new JSONObject().put("story","平台完整剧情"+id)))));
        }
        assertTrue("No uninstalled platform request: " + url, url.startsWith(PlatformRecommendations.MANGO_OTT));
        JSONArray list = new JSONArray();
        for (int category : new int[]{3,2,1}) {
            String id = category + "11";
            list.put(new JSONObject().put("clipId",id).put("fstlvlId",String.valueOf(category)).put("fstlvlName","类型"+category)
                    .put("playPartId",id).put("contentType",0).put("jumpKind","0").put("title","片目"+id)
                    .put("img","http://1img.hitv.com/"+id+".png").put("imgUrlH","http://1img.hitv.com/"+id+"-wide.png"));
        }
        return bytes(new JSONObject().put("code",200).put("data",new JSONObject().put("hitDocs",list)));
    }
    private byte[] cache() throws Exception { return Files.readAllBytes(new File(dir, FilmCatalog.FILE).toPath()); }
    @Test public void onlyInstalledPlatformsAreFetchedAndPngArtworkIsAccepted() throws Exception {
        FilmCatalogRepository.refresh(dir, mango, this::response);
        JSONObject root = new JSONObject(new String(cache(), StandardCharsets.UTF_8));
        assertEquals(3, FilmCatalog.parse(root).size());
        assertEquals("mango", root.getJSONArray("items").getJSONObject(0).getString("platform"));
        assertEquals("平台完整剧情311",root.getJSONArray("items").getJSONObject(0).getString("overview"));
        assertEquals(FilmCatalogRepository.METADATA_REVISION,root.getInt("metadata_revision"));
        assertTrue(new File(dir, FilmCatalog.ARTWORK + "/mango_311-poster.jpg").isFile());
        assertTrue(new File(dir, FilmCatalog.ARTWORK + "/mango_311-hero.jpg").isFile());
        assertTrue(new File(dir, FilmCatalog.ARTWORK + "/mango_211-hero.jpg").isFile());
        assertFalse(new File(dir, FilmCatalog.ARTWORK + "/mango_111-hero.jpg").exists());
    }
    @Test public void pendingRefreshDoesNotReplaceCacheAndOfflineKeepsLastGoodBytes() throws Exception {
        FilmCatalogRepository.refresh(dir, mango, this::response); byte[] before = cache();
        CountDownLatch started = new CountDownLatch(1), release = new CountDownLatch(1);
        java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newSingleThreadExecutor();
        java.util.concurrent.Future<?> job = executor.submit(() -> {
            try { FilmCatalogRepository.refresh(dir, mango, (u,b,m,d) -> {
                started.countDown(); if (!release.await(5, TimeUnit.SECONDS)) throw new IOException("Timeout"); return response(u,b,m,d);
            }); } catch (Exception e) { throw new RuntimeException(e); }
        });
        try { assertTrue(started.await(5, TimeUnit.SECONDS)); assertArrayEquals(before, cache()); release.countDown(); job.get(10, TimeUnit.SECONDS); }
        finally { release.countDown(); executor.shutdownNow(); }
        before = cache();
        try { FilmCatalogRepository.refresh(dir, mango, (u,b,m,d) -> { throw new IOException("Offline"); }); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, cache());
    }
    @Test public void uninstallingAllPlatformsClearsCacheWithoutNetwork() throws Exception {
        FilmCatalogRepository.refresh(dir, mango, this::response);
        FilmCatalogRepository.refresh(dir, Collections.emptyMap(), (u,b,m,d) -> { fail("No network without installed apps"); return null; });
        assertTrue(FilmCatalog.parse(new JSONObject(new String(cache(), StandardCharsets.UTF_8))).isEmpty());
        assertFalse(new File(dir, FilmCatalog.ARTWORK + "/mango_311-poster.jpg").exists());
    }
    @Test public void explicitlyRejectedBiliVideoDoesNotSurviveFromOldCache() throws Exception {
        Map<RecommendationPlatform,String> installed = Collections.singletonMap(RecommendationPlatform.BILIBILI, "1.8.9");
        JSONObject old = new JSONObject().put("schema", 2).put("platforms", FilmCatalogRepository.fingerprint(installed))
                .put("items", new JSONArray().put(FilmCatalogTest.item("bilibili", "117691952209292", "狗熊岭决战", "tv")));
        Files.write(new File(dir, FilmCatalog.FILE).toPath(), bytes(old));
        FilmCatalogRepository.refresh(dir, installed, (u,b,m,d) -> {
            if (RecommendationHttp.artworkUrl(u)) return image;
            if (u.contains("/pgc/web/rank/")) return bytes(new JSONObject().put("code",0).put("result",new JSONObject().put("list",new JSONArray())));
            if (u.equals(PlatformRecommendations.BILI_POPULAR)) return bytes(new JSONObject().put("code",0).put("data",new JSONObject().put("list", new JSONArray()
                    .put(new JSONObject().put("aid","117691952209292").put("title","狗熊岭决战").put("pic","https://i0.hdslb.com/a.jpg"))
                    .put(new JSONObject().put("aid","117684452728667").put("title","可用片目").put("pic","https://i0.hdslb.com/b.jpg")))));
            if (u.endsWith("117691952209292")) return bytes(new JSONObject().put("code",-689));
            return bytes(new JSONObject().put("code",0).put("data",new JSONObject().put("aid","117684452728667").put("title","可用片目").put("state",0)));
        });
        assertEquals(1, FilmCatalog.parse(new JSONObject(new String(cache(), StandardCharsets.UTF_8))).size());
        assertFalse(new String(cache(), StandardCharsets.UTF_8).contains("狗熊岭决战"));
    }
    @Test public void sourceMatchingRejectsExternalResultsAndAnonymousUnknownShows() throws Exception {
        JSONObject cell = new JSONObject().put("cell_type",0).put("outside_type",0).put("id","samplemovie").put("title","八仙！");
        JSONObject match = new JSONObject().put("cell_info",cell).put("action",new JSONObject().put("actionId",1)
                .put("actionArgs",new JSONObject().put("cover_id",new JSONObject().put("strVal","samplemovie"))));
        assertTrue(PlatformRecommendations.tencentMatches(match,"samplemovie","八仙!",0));
        cell.put("outside_type",1); assertFalse(PlatformRecommendations.tencentMatches(match,"samplemovie","八仙!",0));
        String html = "window.__INITIAL_DATA__={\"moduleList\":[{\"components\":[{\"itemList\":[{\"action_type\":\"JUMP_TO_SHOW\","
                + "\"action_value\":\"adcf514e1f7b412a91e3\",\"title\":\"十万狂花入梦来\",\"img\":\"https://a.alicdn.com/a.jpg\",\"desc\":\"literal undefined\",\"unused\":undefined}]}]}]};";
        assertEquals("literal undefined",PlatformRecommendations.parseYouku(html,"14.0.1.15").get(0).getString("overview"));
        String longField = new String(new char[200_000]).replace('\0', 'x');
        assertEquals(1,PlatformRecommendations.parseYouku(html.replace("\"unused\":undefined", "\"unused\":undefined,\"long\":\""+longField+"\""),"14.0.1.15").size());
        assertTrue(PlatformRecommendations.parseYouku(html,"new-version").isEmpty());
        assertFalse(RecommendationHttp.artworkUrl("https://alicdn.com.evil.example/a.jpg"));
        assertFalse(RecommendationHttp.artworkUrl("https://user@a.alicdn.com/a.jpg"));
    }
    @Test public void refreshThrottleKeepsOneHourMinimum() {
        assertFalse(FilmCatalogRepository.refreshDue(4_599_999,1_000_000));
        assertTrue(FilmCatalogRepository.refreshDue(4_600_000,1_000_000));
        assertFalse(FilmCatalogRepository.refreshDue(999_999,1_000_000));
    }
    @Test public void platformDetailsFillMissingMovieSeriesAndSeasonOverviews() throws Exception {
        JSONObject tencent=FilmCatalogTest.item("tencent","samplemovie","电影测试","movie");
        PlatformRecommendations.enrichOverview(tencent,(u,b,m,d)->{
            assertEquals(PlatformRecommendations.TENCENT_DETAIL+"samplemovie",u);
            return bytes(new JSONObject().put("c",new JSONObject().put("title","电影测试").put("description","电影的真实剧情")));
        },Long.MAX_VALUE);
        assertEquals("电影的真实剧情",tencent.getString("overview"));
        JSONObject bili=FilmCatalogTest.item("bilibili","46585","灵笼 第二季","tv").put("content_type","pgc");
        PlatformRecommendations.enrichOverview(bili,(u,b,m,d)->bytes(new JSONObject().put("code",0).put("result",new JSONObject()
                .put("season_id",46585).put("season_title","灵笼 第二季").put("evaluate","第二季的真实故事"))),Long.MAX_VALUE);
        assertEquals("第二季的真实故事",bili.getString("overview"));
        JSONObject mango=FilmCatalogTest.item("mango","841794","八仙！","movie").put("part_id","24769816");
        PlatformRecommendations.enrichOverview(mango,(u,b,m,d)->bytes(new JSONObject().put("code",200).put("data",new JSONObject()
                .put("info",new JSONObject().put("title","八仙！").put("clipId","841794")
                        .put("detail",new JSONObject().put("story","八仙的完整剧情"))))),Long.MAX_VALUE);
        assertEquals("八仙的完整剧情",mango.getString("overview"));
        JSONObject existing=FilmCatalogTest.item("youku","adcf514e1f7b412a91e3","十万狂花入梦来","tv").put("overview","现有简介");
        PlatformRecommendations.enrichOverview(existing,(u,b,m,d)->{fail("Existing overview must not trigger another request");return null;},Long.MAX_VALUE);
        assertEquals("现有简介",existing.getString("overview"));
    }
    @Test public void wrongProgrammeOrFailedDetailCannotInjectSynopsis() throws Exception {
        JSONObject item=FilmCatalogTest.item("tencent","samplemovie","电影测试","movie");
        PlatformRecommendations.enrichOverview(item,(u,b,m,d)->bytes(new JSONObject().put("c",new JSONObject()
                .put("title","其他电影").put("description","不应使用的简介"))),Long.MAX_VALUE);
        assertTrue(item.optString("overview").isEmpty());
        JSONObject mango=FilmCatalogTest.item("mango","841794","八仙！","movie").put("part_id","24769816");
        PlatformRecommendations.enrichOverview(mango,(u,b,m,d)->bytes(new JSONObject().put("code",200).put("data",new JSONObject().put("info",new JSONObject()
                .put("title","八仙！").put("clipId","999").put("detail",new JSONObject().put("story","错误节目ID"))))),Long.MAX_VALUE);
        assertTrue(mango.optString("overview").isEmpty());
        PlatformRecommendations.enrichOverview(item,(u,b,m,d)->{throw new IOException("Offline");},Long.MAX_VALUE);
        assertTrue(item.optString("overview").isEmpty());
        assertEquals(1,FilmCatalog.parse(new JSONObject().put("schema",2).put("items",new JSONArray().put(item))).size());
    }
    @Test public void descriptionOutageKeepsLastRealOverviewAndEligibleCards() throws Exception {
        FilmCatalogRepository.refresh(dir,mango,this::response);
        FilmCatalogRepository.refresh(dir,mango,(u,b,m,d)->{
            if (u.startsWith(PlatformRecommendations.MANGO_DETAIL)) throw new IOException("Description unavailable");
            return response(u,b,m,d);
        });
        JSONObject root=new JSONObject(new String(cache(),StandardCharsets.UTF_8));
        assertEquals(3,root.getJSONArray("items").length());
        for(int i=0;i<3;i++) assertTrue(root.getJSONArray("items").getJSONObject(i).getString("overview").startsWith("平台完整剧情"));
    }
}
