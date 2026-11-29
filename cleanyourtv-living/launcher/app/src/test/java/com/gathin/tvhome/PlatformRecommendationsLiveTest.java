package com.gathin.tvhome;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

/** Explicitly opted-in first-party network smoke check; ordinary CI/unit tests never request live data. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class PlatformRecommendationsLiveTest {
    @Test public void realPublicSourcesProduceTvEligibleCandidates() throws Exception {
        org.junit.Assume.assumeTrue("true".equals(System.getenv("CYT_VIDEO_LIVE")));
        String directory = System.getenv("CYT_VIDEO_LIVE_DIR"); assertNotNull("Set an evidence directory",directory);
        Path output = java.nio.file.Paths.get(directory); Files.createDirectories(output); JSONArray all = new JSONArray();
        for (RecommendationPlatform platform : RecommendationPlatform.values()) {
            String version = platform == RecommendationPlatform.YOUKU ? "14.0.1.15" : platform == RecommendationPlatform.BILIBILI ? "1.8.9" : "";
            List<JSONObject> items = PlatformRecommendations.fetch(platform,version,RecommendationHttp::request,
                    System.nanoTime()+TimeUnit.SECONDS.toNanos(45));
            JSONArray array = new JSONArray();
            long overviewDeadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(20); int overviews=0;
            for (JSONObject item : items) {
                PlatformRecommendations.enrichOverview(item,RecommendationHttp::request,overviewDeadline);
                if(!item.optString("overview").isEmpty()) overviews++;
                item.put("checked_at",System.currentTimeMillis()); array.put(item); all.put(item);
            }
            Files.write(output.resolve(platform.key+".json"),array.toString(2).getBytes(StandardCharsets.UTF_8));
            System.out.println("Live eligible "+platform.key+"="+items.size()+", overviews="+overviews);
            assertFalse("No eligible candidates from "+platform.key,items.isEmpty());
            assertTrue("No real overviews from "+platform.key,overviews>0);
        }
        JSONObject root=new JSONObject().put("schema",2).put("items",all);
        assertEquals(all.length(),FilmCatalog.parseCandidates(root).size());
        long movies=FilmCatalog.parse(root).stream().filter(entry -> entry.kind.equals("movie")).count();
        System.out.println("Live distinct movies="+movies);
        assertTrue("Expected at least ten TV-eligible movies after merging",movies>=10);
        Files.write(output.resolve("candidates.json"),root.toString(2).getBytes(StandardCharsets.UTF_8));
    }
}
