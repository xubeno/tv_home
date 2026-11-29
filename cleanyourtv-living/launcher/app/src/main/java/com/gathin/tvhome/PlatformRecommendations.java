package com.gathin.tvhome;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Discovery is separate from TV eligibility. Only eligible candidates reach the cache/merge. */
final class PlatformRecommendations {
    static final int PER_PLATFORM = 12;
    static final int MOVIE_TARGET = 12;
    static final String TENCENT_API = "https://pbaccess.video.qq.com/trpc.vector_layout.page_view.PageService/getPage?video_appid=3000010&vversion_platform=2";
    static final String TENCENT_SEARCH = "https://tv6.aiseet.atianqi.com/i-tvbin/qtv_video/search/get_search_all_type?format=json&page_size=10&page_num=0&tv_cgi_ver=2.1&Q-UA=QV%3D1%26PR%3DVIDEO%26PT%3DSNMAPP%26VN%3D20.4.0%26VN_CODE%3D1278008&key=";
    static final String YOUKU_PAGE = "https://www.youku.com/ku/webhome";
    static final String BILI_POPULAR = "https://api.bilibili.com/x/web-interface/popular?pn=1&ps=20";
    static final String BILI_TV = "https://api.bilibili.com/x/tv/ugc/view?aid=";
    static final String MANGO_OTT = "https://pianku.api.mgtv.com/rider/list/ott?platform=ott&pn=1&pc=30&sort=c2";
    static final String TENCENT_DETAIL = "https://node.video.qq.com/x/api/float_vinfo2?cid=";
    static final String BILI_SEASON = "https://api.bilibili.com/pgc/view/web/season?season_id=";
    static final String MANGO_DETAIL = "https://pcweb.api.mgtv.com/video/info?vid=";
    private static final int DATA_LIMIT = 5 * 1024 * 1024;
    private static final Pattern INITIAL = Pattern.compile("window\\.__INITIAL_DATA__\\s*=\\s*");
    private PlatformRecommendations() { }

    static List<JSONObject> fetch(RecommendationPlatform platform, String version, RecommendationHttp.Fetcher http, long deadline) throws Exception {
        if (platform == RecommendationPlatform.TENCENT) return tencent(http, deadline);
        if (platform == RecommendationPlatform.YOUKU) return youku(version, http, deadline);
        if (platform == RecommendationPlatform.BILIBILI) return bilibili(version, http, deadline);
        return mango(http, deadline);
    }
    private static JSONObject json(RecommendationHttp.Fetcher http, String url, String body, long deadline) throws Exception {
        byte[] data = http.request(url, body, DATA_LIMIT, deadline);
        if (data.length > DATA_LIMIT) throw new IOException("Response too large");
        return new JSONObject(new String(data, StandardCharsets.UTF_8));
    }
    /** Optional programme metadata, after TV eligibility. Failure never removes a usable card. */
    static void enrichOverview(JSONObject item, RecommendationHttp.Fetcher http, long deadline) {
        if (!item.optString("overview").trim().isEmpty() || System.nanoTime() >= deadline) return;
        try {
            String platform = item.optString("platform"), id = item.optString("content_id"), overview = "";
            JSONObject info = null;
            if (platform.equals("tencent") && id.matches("[A-Za-z0-9]{8,40}")) {
                info = json(http, TENCENT_DETAIL + id, null, deadline).optJSONObject("c");
                if (sameTitle(item, info)) overview = info.optString("description");
            } else if (platform.equals("bilibili") && item.optString("content_type").equals("pgc") && id.matches("[1-9][0-9]{0,17}")) {
                JSONObject root = json(http, BILI_SEASON + id, null, deadline);
                info = root.optJSONObject("result");
                if (root.optInt("code", -1) == 0 && info != null && id.equals(info.optString("season_id"))
                        && (sameTitle(item, info) || FilmCatalog.titleKey(item.optString("title")).equals(FilmCatalog.titleKey(info.optString("season_title")))))
                    overview = info.optString("evaluate");
            } else if (platform.equals("mango") && id.matches("[1-9][0-9]{0,11}") && item.optString("part_id").matches("[1-9][0-9]{0,11}")) {
                JSONObject root = json(http, MANGO_DETAIL + item.optString("part_id"), null, deadline), data = root.optJSONObject("data");
                info = data == null ? null : data.optJSONObject("info");
                JSONObject detail = info == null ? null : info.optJSONObject("detail");
                if (root.optInt("code", -1) == 200 && sameTitle(item, info) && id.equals(info.optString("clipId")) && detail != null)
                    overview = detail.optString("story");
            }
            overview = overview.trim();
            if (!overview.isEmpty()) item.put("overview", text(overview, 600));
        } catch (Exception ignored) { /* Keep list metadata and any existing description on detail outages. */ }
    }
    private static boolean sameTitle(JSONObject item, JSONObject info) {
        return info != null && FilmCatalog.titleKey(item.optString("title")).equals(FilmCatalog.titleKey(info.optString("title")));
    }
    static String tencentBody() throws Exception {
        return tencentBody("100101");
    }
    private static String tencentBody(String channel) throws Exception {
        JSONObject page = new JSONObject().put("page_type", "channel").put("page_id", channel).put("scene", "channel").put("new_mark_label_enabled", "1");
        JSONObject params = new JSONObject(page.toString()).put("vl_to_mvl", "").put("ad_exp_ids", "").put("ams_cookies", "")
                .put("skip_privacy_types", "0").put("support_click_scan", "1");
        JSONObject bypass = new JSONObject(page.toString()).put("platform_id", "2").put("caller_id", "3000010")
                .put("data_mode", "default").put("user_mode", "default").put("specified_strategy", "");
        return new JSONObject().put("page_params", params).put("page_bypass_params", new JSONObject().put("params", bypass)
                .put("scene", "channel").put("app_version", "").put("abtest_bypass_id", "")).put("page_context", JSONObject.NULL).toString();
    }
    private static List<JSONObject> tencent(RecommendationHttp.Fetcher http, long deadline) throws Exception {
        JSONObject root = json(http, TENCENT_API, tencentBody(), deadline);
        if (root.optInt("ret", -1) != 0 || root.optJSONObject("data") == null) throw new IOException("Invalid Tencent list");
        List<JSONObject> candidates = new ArrayList<>(); collectTencent(root.getJSONObject("data").opt("CardList"), candidates, new HashSet<>(), 0);
        List<JSONObject> result = new ArrayList<>();
        Set<String> checked = new HashSet<>(), movies = new HashSet<>();
        for (JSONObject item : candidates) {
            // Check the full bounded homepage pool before cross-platform merging; a late Tencent
            // duplicate must still outrank an early Mango card for the same film.
            if (System.nanoTime() >= deadline) break;
            checked.add(item.getString("content_id"));
            if (checkTencent(item, http, deadline)) {
                result.add(item);
                if (item.optString("kind").equals("movie")) movies.add(FilmCatalog.titleKey(item.getString("title")));
            }
        }
        // The mixed homepage often has only a handful of films. Top up from the actual
        // movie channel, counting distinct titles after the same TV catalogue check.
        if (movies.size() < MOVIE_TARGET && System.nanoTime() < deadline) try {
            JSONObject movieRoot = json(http, TENCENT_API, tencentBody("100173"), deadline);
            if (movieRoot.optInt("ret", -1) == 0 && movieRoot.optJSONObject("data") != null) {
                List<JSONObject> extra = new ArrayList<>();
                collectTencent(movieRoot.getJSONObject("data").opt("CardList"), extra, new HashSet<>(), 0);
                for (JSONObject item : extra) {
                    if (movies.size() >= MOVIE_TARGET || System.nanoTime() >= deadline) break;
                    if (!item.optString("kind").equals("movie") || !checked.add(item.getString("content_id"))) continue;
                    if (movies.contains(FilmCatalog.titleKey(item.getString("title")))) continue;
                    if (checkTencent(item, http, deadline) && item.optString("kind").equals("movie")) {
                        result.add(item); movies.add(FilmCatalog.titleKey(item.getString("title")));
                    }
                }
            }
        } catch (Exception ignored) { /* An optional channel outage must preserve the usable homepage. */ }
        return result;
    }
    private static boolean checkTencent(JSONObject item, RecommendationHttp.Fetcher http, long deadline) {
        try {
            JSONObject tv = json(http, TENCENT_SEARCH + encode(item.getString("title")), null, deadline);
            JSONObject status = tv.optJSONObject("result");
            JSONObject cell = tencentCell(tv.opt("data"), item.getString("content_id"), item.getString("title"), 0);
            if (status == null || status.optInt("ret", -1) != 0 || status.optInt("code", -1) != 0 || cell == null) return false;
            String descriptions = String.valueOf(cell.opt("descs"));
            if (descriptions.contains("电影")) item.put("kind", "movie");
            Matcher year = Pattern.compile("(?<![0-9])(?:19|20)[0-9]{2}(?![0-9])").matcher(descriptions);
            if (year.find()) item.put("year", Integer.parseInt(year.group()));
            item.put("tv_check", "tencent_tv_catalog"); return true;
        } catch (Exception ignored) { return false; }
    }
    static void collectTencent(Object value, List<JSONObject> result, Set<String> ids, int depth) throws Exception {
        if (depth > 24 || result.size() >= 30) return;
        if (value instanceof JSONObject) {
            JSONObject object = (JSONObject)value;
            String id = object.optString("cid"), title = object.optString("title");
            if (id.matches("[A-Za-z0-9]{8,40}") && !title.isEmpty() && ids.add(id)
                    && (!object.has("playing_status") || object.optInt("playing_status") == 1)) {
                String type = object.optString("type"), genre = object.optString("main_genre");
                JSONObject item = candidate(RecommendationPlatform.TENCENT, id, "show", title,
                        type.equals("1") || type.contains("电影") || type.equals("movie") ? "movie" : "tv",
                        object.optString("image_url_vertical", object.optString("image_url")), object.optString("image_url"),
                        object.optString("sub_title"), "", genre);
                if (item != null) result.add(item);
            }
            java.util.Iterator<String> keys = object.keys();
            while (keys.hasNext()) { String key = keys.next(); if (!key.equals("ad_list")) collectTencent(object.opt(key), result, ids, depth + 1); }
        } else if (value instanceof JSONArray) {
            JSONArray array = (JSONArray)value;
            for (int i = 0; i < array.length(); i++) collectTencent(array.opt(i), result, ids, depth + 1);
        }
    }
    static boolean tencentMatches(Object value, String id, String title, int depth) {
        return tencentCell(value, id, title, depth) != null;
    }
    private static JSONObject tencentCell(Object value, String id, String title, int depth) {
        if (depth > 24) return null;
        if (value instanceof JSONObject) {
            JSONObject object = (JSONObject)value, cell = object.optJSONObject("cell_info"), action = object.optJSONObject("action");
            if (cell != null && action != null && cell.optInt("cell_type", -1) == 0 && cell.optInt("outside_type", -1) == 0
                    && action.optInt("actionId", -1) == 1 && id.equals(cell.optString("id"))
                    && FilmCatalog.titleKey(title).equals(FilmCatalog.titleKey(cell.optString("title")))) {
                JSONObject args = action.optJSONObject("actionArgs"), cover = args == null ? null : args.optJSONObject("cover_id");
                if (cover != null && id.equals(cover.optString("strVal"))) return cell;
            }
            java.util.Iterator<String> keys = object.keys();
            while (keys.hasNext()) { JSONObject cellResult = tencentCell(object.opt(keys.next()), id, title, depth + 1); if (cellResult != null) return cellResult; }
        } else if (value instanceof JSONArray) {
            JSONArray array = (JSONArray)value;
            for (int i = 0; i < array.length(); i++) { JSONObject cellResult = tencentCell(array.opt(i), id, title, depth + 1); if (cellResult != null) return cellResult; }
        }
        return null;
    }
    private static List<JSONObject> youku(String version, RecommendationHttp.Fetcher http, long deadline) throws Exception {
        String html = new String(http.request(YOUKU_PAGE, null, DATA_LIMIT, deadline), StandardCharsets.UTF_8);
        return parseYouku(html, version);
    }
    static List<JSONObject> parseYouku(String html, String version) throws Exception {
        Matcher marker = INITIAL.matcher(html); if (!marker.find()) throw new IOException("Missing Youku data");
        // Scan strings iteratively: recursive regexp repetition over large website fields can
        // exhaust the much smaller TV thread stack. Never execute trailing website JavaScript.
        Object decoded = new JSONTokener(initialObject(html, marker.end())).nextValue();
        if (!(decoded instanceof JSONObject)) throw new IOException("Invalid Youku data");
        List<JSONObject> result = new ArrayList<>(); JSONArray modules = ((JSONObject)decoded).optJSONArray("moduleList");
        if (modules == null) throw new IOException("Missing Youku modules");
        Set<String> seen = new HashSet<>();
        for (int m = 0; m < modules.length(); m++) {
            JSONObject module = modules.optJSONObject(m); JSONArray components = module == null ? null : module.optJSONArray("components");
            if (components == null) continue;
            for (int c = 0; c < components.length(); c++) {
                JSONObject component = components.optJSONObject(c); JSONArray cards = component == null ? null : component.optJSONArray("itemList");
                if (cards == null) continue;
                for (int i = 0; i < cards.length(); i++) {
                    JSONObject card = cards.optJSONObject(i); if (card == null || !card.optString("action_type").equals("JUMP_TO_SHOW")) continue;
                    String id = card.optString("action_value"), title = card.optString("title");
                    if (!seen.add(id) || !TvContentEligibility.verified(RecommendationPlatform.YOUKU, version, id, title)) continue;
                    JSONObject reserve = card.optJSONObject("reserve"); if (reserve != null && reserve.optBoolean("isReserve")) continue;
                    String label = card.optString("lbTexts");
                    JSONObject item = candidate(RecommendationPlatform.YOUKU, id, "show", title,
                            label.contains("电影") || label.startsWith("影") || title.equals("欢迎来龙餐馆") ? "movie" : "tv",
                            card.optString("img"), card.optString("hImg"), label, card.optString("desc"), label.contains("漫") ? "动画" : "");
                    if (item != null) { item.put("tv_check", "native_verified"); item.put("verified_version", version); result.add(item); }
                }
            }
        }
        return result;
    }
    private static String initialObject(String page, int offset) throws IOException {
        int start = offset; while (start < page.length() && Character.isWhitespace(page.charAt(start))) start++;
        if (start >= page.length() || page.charAt(start) != '{') throw new IOException("Invalid initial object");
        StringBuilder result = new StringBuilder(); int depth = 0; boolean quoted = false, escaped = false;
        for (int i = start; i < page.length() && result.length() <= DATA_LIMIT; i++) {
            char ch = page.charAt(i);
            if (quoted) {
                result.append(ch);
                if (escaped) escaped = false;
                else if (ch == '\\') escaped = true;
                else if (ch == '"') quoted = false;
                continue;
            }
            if (ch == '"') quoted = true;
            else if (ch == '{' || ch == '[') depth++;
            else if (ch == '}' || ch == ']') depth--;
            if (page.startsWith("undefined", i) && (i == start || !identifier(page.charAt(i - 1)))
                    && (i + 9 >= page.length() || !identifier(page.charAt(i + 9)))) { result.append("null"); i += 8; }
            else result.append(ch);
            if (depth == 0) return result.toString();
        }
        throw new IOException("Incomplete or oversized initial object");
    }
    private static boolean identifier(char value) { return Character.isLetterOrDigit(value) || value == '_' || value == '$'; }
    private static List<JSONObject> bilibili(String version, RecommendationHttp.Fetcher http, long deadline) throws Exception {
        List<JSONObject> result = new ArrayList<>();
        // PGC and UGC use different identifiers and eligibility paths.
        for (int type : new int[]{4, 1}) try {
            JSONObject root = json(http, "https://api.bilibili.com/pgc/web/rank/list?day=3&season_type=" + type, null, deadline);
            JSONArray list = root.optInt("code", -1) == 0 && root.optJSONObject("result") != null ? root.getJSONObject("result").optJSONArray("list") : null;
            if (list == null) continue;
            for (int i = 0; i < Math.min(20, list.length()); i++) {
                JSONObject card = list.optJSONObject(i); if (card == null) continue;
                String id = card.optString("season_id"), title = card.optString("title");
                if (!TvContentEligibility.verified(RecommendationPlatform.BILIBILI, version, id, title)) continue;
                JSONObject ep = card.optJSONObject("new_ep");
                JSONObject item = candidate(RecommendationPlatform.BILIBILI, id, "pgc", title, "tv", card.optString("cover"),
                        ep == null ? "" : ep.optString("cover"), ep == null ? "" : ep.optString("index_show"), "", "动画");
                if (item != null) { item.put("tv_check", "native_verified"); item.put("verified_version", version); result.add(item); }
            }
        } catch (Exception ignored) { }
        JSONObject root = json(http, BILI_POPULAR, null, deadline);
        JSONArray list = root.optInt("code", -1) == 0 && root.optJSONObject("data") != null ? root.getJSONObject("data").optJSONArray("list") : null;
        if (list == null) throw new IOException("Invalid Bilibili list");
        for (int i = 0; i < Math.min(20, list.length()) && result.size() < PER_PLATFORM; i++) try {
            JSONObject card = list.getJSONObject(i); String id = card.optString("aid");
            if (!id.matches("[1-9][0-9]{0,17}")) continue;
            JSONObject tv = json(http, BILI_TV + id, null, deadline), detail = tv.optJSONObject("data");
            if (tv.optInt("code", -1) != 0 || detail == null || !id.equals(detail.optString("aid"))
                    || !FilmCatalog.titleKey(card.optString("title")).equals(FilmCatalog.titleKey(detail.optString("title")))
                    || detail.optInt("state", -1) != 0) continue;
            JSONObject owner = card.optJSONObject("owner");
            JSONObject item = candidate(RecommendationPlatform.BILIBILI, id, "ugc", card.optString("title"), "tv",
                    card.optString("pic"), card.optString("pic"), owner == null ? "" : owner.optString("name"), detail.optString("desc"), "视频");
            if (item != null) { item.put("tv_check", "bilibili_tv_detail"); result.add(item); }
        } catch (Exception ignored) { }
        return result;
    }
    private static List<JSONObject> mango(RecommendationHttp.Fetcher http, long deadline) throws Exception {
        JSONObject root = json(http, MANGO_OTT, null, deadline);
        JSONArray list = root.optInt("code") == 200 && root.optJSONObject("data") != null ? root.getJSONObject("data").optJSONArray("hitDocs") : null;
        if (list == null) throw new IOException("Invalid Mango OTT list");
        List<List<JSONObject>> groups = java.util.Arrays.asList(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < Math.min(30, list.length()); i++) {
                JSONObject card = list.optJSONObject(i); if (card == null) continue;
                String part = card.optString("playPartId"), update = card.optString("updateInfo"), category = card.optString("fstlvlId");
                if (card.optInt("contentType", -1) != 0 || !card.optString("jumpKind").equals("0")
                        || !part.matches("[1-9][0-9]{0,11}") || update.matches(".*(即将上线|即将上映|敬请期待|预约).*")) continue;
                if (!category.matches("[0-9]{1,4}") || !seen.add(card.optString("clipId"))) continue;
                String subtitle = card.optString("subtitle"); if (subtitle.isEmpty()) subtitle = update;
                JSONObject item = candidate(RecommendationPlatform.MANGO, card.optString("clipId"), "show", card.optString("title"),
                        category.equals("3") ? "movie" : "tv", card.optString("img"), card.optString("imgUrlH"),
                        subtitle, card.optString("story"), card.optString("fstlvlName"));
                if (item != null) {
                    item.put("part_id", part).put("tv_check", "mango_ott_catalog").put("year", card.optInt("year"));
                    groups.get(category.equals("3") ? 0 : category.equals("1") ? 2 : 1).add(item);
                }
        }
        List<JSONObject> result = new ArrayList<>();
        for (int position = 0; result.size() < PER_PLATFORM; position++) {
            boolean added = false;
            for (List<JSONObject> group : groups) if (position < group.size() && result.size() < PER_PLATFORM) { result.add(group.get(position)); added = true; }
            if (!added) break;
        }
        return result;
    }
    private static JSONObject candidate(RecommendationPlatform platform, String id, String type, String title, String kind,
                                        String poster, String hero, String subtitle, String overview, String tags) throws Exception {
        poster = image(poster); hero = image(hero);
        if (id.isEmpty() || title.trim().isEmpty() || poster.isEmpty()) return null;
        String key = platform.key + "_" + (platform == RecommendationPlatform.BILIBILI ? type + "_" : "") + id;
        if (!key.matches("[A-Za-z0-9_]{1,96}")) return null;
        JSONArray genres = new JSONArray();
        for (String tag : tags.split("[,，、/| ]+")) if (!tag.isEmpty() && tag.length() <= 12 && genres.length() < 8) genres.put(tag);
        return new JSONObject().put("id", key).put("platform", platform.key).put("content_id", id).put("content_type", type)
                .put("kind", kind).put("title", text(title, 100)).put("subtitle", text(subtitle, 220)).put("overview", text(overview, 600))
                .put("genres", genres).put("poster_url", poster).put("hero_url", hero).put("part_id", "");
    }
    static String image(String value) {
        if (value.startsWith("//")) value = "https:" + value;
        else if (value.startsWith("http://")) value = "https://" + value.substring(7);
        return RecommendationHttp.artworkUrl(value) ? value : "";
    }
    private static String text(String value, int max) { return value.length() <= max ? value : value.substring(0, max); }
    private static String encode(String value) throws Exception { return URLEncoder.encode(value, "UTF-8"); }
}
