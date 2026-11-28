package com.gathin.tvhome;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class FilmCatalogTest {
    static JSONObject sample() throws Exception {
        return new JSONObject("{\"schema\":1,\"items\":["
                + "{\"id\":\"123\",\"kind\":\"movie\",\"title\":\"电影测试\",\"subtitle\":\"演员甲\",\"genres\":[\"剧情\"],\"overview\":\"测试简介\"},"
                + "{\"id\":\"456\",\"kind\":\"tv\",\"title\":\"剧集测试\",\"genres\":[\"悬疑\"]}]}");
    }
    @Test public void categoriesSearchAndMovieSeriesRemainDistinct() throws Exception {
        FilmCatalog catalog = new FilmCatalog(FilmCatalog.parse(sample()), "2026-11-28");
        assertEquals(1, catalog.select("movie", "", "").size());
        assertEquals("456", catalog.select("", "悬疑", "").get(0).id);
        assertEquals(1, catalog.select("", "", "演员甲").size());
        assertTrue(catalog.select("tv", "剧情", "").isEmpty());
    }
    @Test public void catalogueCannotInjectArtworkPathsOrDuplicateCards() throws Exception {
        JSONObject value = sample();
        value.getJSONArray("items").put(new JSONObject("{\"id\":\"../config\",\"kind\":\"movie\",\"title\":\"bad\"}"));
        value.getJSONArray("items").put(value.getJSONArray("items").getJSONObject(0));
        value.getJSONArray("items").put(new JSONObject("{\"id\":\"789\",\"kind\":\"app\",\"title\":\"bad\"}"));
        assertEquals(2, FilmCatalog.parse(value).size());
        value.put("schema", 99); assertTrue(FilmCatalog.parse(value).isEmpty());
    }
}
