package com.gathin.tvhome;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.AtomicFile;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Cache candidates before merging, so uninstalling the winner reveals an installed alternative. */
final class FilmCatalog {
    static final Object CACHE_LOCK = new Object();
    static final String FILE = "platform_recommendations.json", ARTWORK = "platform_artwork";
    private static final Pattern HTML = Pattern.compile("<[^>]*>"), PUNCTUATION = Pattern.compile("[^\\p{L}\\p{N}]");
    final List<Entry> entries;
    final String updated;
    FilmCatalog(List<Entry> entries, String updated) { this.entries = Collections.unmodifiableList(new ArrayList<>(entries)); this.updated = updated; }
    static FilmCatalog empty() { return new FilmCatalog(new ArrayList<>(), ""); }
    static final class Entry {
        final String id, kind, title, subtitle, overview, contentId, contentType, partId, tvCheck, verifiedVersion;
        final RecommendationPlatform platform;
        final List<String> genres;
        final int year;
        final long checkedAt;
        Drawable poster, hero;
        Entry(JSONObject value) {
            id = value.optString("id"); platform = RecommendationPlatform.from(value.optString("platform"));
            kind = value.optString("kind"); title = bounded(value.optString("title"), 100);
            subtitle = bounded(value.optString("subtitle"), 220); overview = bounded(value.optString("overview"), 600);
            contentId = value.optString("content_id"); contentType = value.optString("content_type"); partId = value.optString("part_id");
            tvCheck = value.optString("tv_check"); verifiedVersion = value.optString("verified_version"); checkedAt = value.optLong("checked_at");
            int date = value.optInt("year"); year = date >= 1900 && date <= 2100 ? date : 0;
            List<String> tags = new ArrayList<>(); JSONArray values = value.optJSONArray("genres");
            if (values != null) for (int i = 0; i < Math.min(values.length(), 8); i++) {
                String tag = bounded(values.optString(i), 12); if (!tag.isEmpty() && !tags.contains(tag)) tags.add(tag);
            }
            genres = Collections.unmodifiableList(tags);
        }
        boolean matches(String query) {
            String q = query.trim().toLowerCase(Locale.ROOT);
            return (title + " " + subtitle + " " + platform.label + " " + String.join(" ", genres)).toLowerCase(Locale.ROOT).contains(q);
        }
        Intent intent() { return platform.intent(contentId, contentType, partId); }
        // A missed refresh must not blank the home screen; age alone never invalidates cached content.
        boolean hasValidCheckTime(long now) { return checkedAt > 0 && now >= checkedAt - TimeUnit.MINUTES.toMillis(5); }
    }
    static FilmCatalog read(Context context) {
        return read(context, false);
    }
    /** Bound first-frame work to the visible shelf art; full decoding stays on the worker. */
    static FilmCatalog readPreview(Context context) {
        return read(context, true);
    }
    private static FilmCatalog read(Context context, boolean preview) {
        File dir = Config.dir(context); if (dir == null) return empty();
        JSONObject root;
        synchronized (CACHE_LOCK) { root = readRoot(dir); }
        Map<RecommendationPlatform, String> installed = RecommendationPlatform.installed(context);
        List<Entry> candidates = parseCandidates(root); long now = System.currentTimeMillis();
        candidates.removeIf(entry -> !installed.containsKey(entry.platform) || !entry.hasValidCheckTime(now)
                || entry.tvCheck.equals("native_verified") && !entry.verifiedVersion.equals(installed.get(entry.platform)));
        List<Entry> entries = merge(candidates);
        FilmCatalog catalog = new FilmCatalog(entries, bounded(root.optString("updated_at"), 40));
        if (preview) TvStyleCache.readFilms(context, catalog);
        else for (Entry entry : entries) {
            entry.poster = decode(context, new File(dir, ARTWORK + "/" + entry.id + "-poster.jpg"), 240, 360);
            entry.hero = decode(context, new File(dir, ARTWORK + "/" + entry.id + "-hero.jpg"), 1280, 720);
        }
        return catalog;
    }
    static JSONObject readRoot(File directory) {
        try {
            AtomicFile stored = new AtomicFile(new File(directory, FILE));
            try (java.io.FileInputStream input = stored.openRead()) { if (input.getChannel().size() > 512 * 1024) return new JSONObject(); }
            return new JSONObject(new String(stored.readFully(), StandardCharsets.UTF_8));
        } catch (Exception ignored) { return new JSONObject(); }
    }
    static List<Entry> parseCandidates(JSONObject root) {
        List<Entry> result = new ArrayList<>(); Set<String> ids = new HashSet<>();
        JSONArray items = root.optJSONArray("items");
        if (root.optInt("schema") != 2 || items == null) return result;
        for (int i = 0; i < Math.min(80, items.length()); i++) {
            JSONObject item = items.optJSONObject(i); if (item == null) continue;
            Entry entry = new Entry(item);
            if (entry.platform == null || !entry.id.matches("[A-Za-z0-9_]{1,96}") || !entry.id.startsWith(entry.platform.key + "_")
                    || entry.title.isEmpty() || !(entry.kind.equals("movie") || entry.kind.equals("tv"))
                    || !TvContentEligibility.proof(entry.platform, entry.contentType, entry.tvCheck)
                    || entry.intent() == null || !ids.add(entry.id)) continue;
            if (entry.tvCheck.equals("native_verified") && !TvContentEligibility.verified(entry.platform,
                    entry.verifiedVersion, entry.contentId, entry.title)) continue;
            result.add(entry);
        }
        return result;
    }
    static List<Entry> parse(JSONObject root) { return merge(parseCandidates(root)); }
    static List<Entry> merge(List<Entry> candidates) {
        List<Entry> ordered = new ArrayList<>(candidates), result = new ArrayList<>();
        Map<String, List<Entry>> titles = new java.util.HashMap<>();
        ordered.sort(Comparator.comparingInt(entry -> entry.platform.ordinal()));
        for (Entry entry : ordered) {
            String key = entry.kind + ":" + titleKey(entry.title); boolean duplicate = false;
            List<Entry> sameTitle = titles.computeIfAbsent(key, ignored -> new ArrayList<>());
            for (Entry existing : sameTitle) if (existing.year == 0 || entry.year == 0 || existing.year == entry.year) { duplicate = true; break; }
            if (!duplicate) { result.add(entry); sameTitle.add(entry); }
        }
        return result;
    }
    static String titleKey(String title) {
        return PUNCTUATION.matcher(Normalizer.normalize(HTML.matcher(title).replaceAll(""), Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)).replaceAll("");
    }
    List<Entry> select(String kind, String genre, String query) {
        List<Entry> result = new ArrayList<>();
        for (Entry entry : entries) if ((kind.isEmpty() || entry.kind.equals(kind))
                && (genre.isEmpty() || entry.genres.contains(genre)) && entry.matches(query)) result.add(entry);
        return result;
    }
    /** Delete only the retired module's own data, never wallpapers, config or apps. */
    static void removeLegacy(Context context) {
        synchronized (CACHE_LOCK) {
            File dir = Config.dir(context); if (dir == null) return;
            for (String suffix : new String[]{"", ".bak", ".new"}) new File(dir, "film_catalog.json" + suffix).delete();
            File legacy = new File(dir, "recommendations"); File[] files = legacy.listFiles();
            if (files != null) for (File file : files) if (file.isFile()) file.delete();
            legacy.delete(); context.deleteSharedPreferences("film_catalog_sync");
        }
    }
    private static String bounded(String value, int limit) { return value.length() <= limit ? value : value.substring(0, limit); }
    private static Drawable decode(Context context, File file, int width, int height) {
        if (!file.isFile() || file.length() > 5 * 1024 * 1024) return null;
        BitmapFactory.Options options = new BitmapFactory.Options(); options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), options);
        if (options.outWidth <= 0 || options.outHeight <= 0 || options.outWidth > 12000 || options.outHeight > 12000) return null;
        int sample = 1;
        while (options.outWidth / sample > width * 2 || options.outHeight / sample > height * 2) sample *= 2;
        options.inJustDecodeBounds = false; options.inSampleSize = sample; options.inPreferredConfig = Bitmap.Config.RGB_565;
        Bitmap bitmap = BitmapFactory.decodeFile(file.getPath(), options);
        return bitmap == null ? null : new BitmapDrawable(context.getResources(), bitmap);
    }
}
