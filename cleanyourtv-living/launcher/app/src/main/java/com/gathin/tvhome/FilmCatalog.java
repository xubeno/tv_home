package com.gathin.tvhome;

import android.content.Context;
import android.util.AtomicFile;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Bounded, local catalogue. Film metadata is separate from apps and never represents a playback entitlement. */
final class FilmCatalog {
    static final Object CACHE_LOCK = new Object();
    static final String FILE = "film_catalog.json";
    final List<Entry> entries;
    final String updated;
    FilmCatalog(List<Entry> entries, String updated) { this.entries = Collections.unmodifiableList(entries); this.updated = updated; }
    static FilmCatalog empty() { return new FilmCatalog(new ArrayList<>(), ""); }

    static final class Entry {
        final String id, kind, title, subtitle, overview, rating, source;
        final List<String> genres;
        Drawable poster, hero;
        Entry(JSONObject value) {
            id = value.optString("id"); kind = value.optString("kind"); title = bounded(value.optString("title"), 100);
            subtitle = bounded(value.optString("subtitle"), 220); overview = bounded(value.optString("overview"), 600);
            rating = bounded(value.optString("rating"), 6); source = value.optString("source_url");
            List<String> tags = new ArrayList<>(); JSONArray values = value.optJSONArray("genres");
            if (values != null) for (int i = 0; i < Math.min(values.length(), 8); i++) {
                String tag = bounded(values.optString(i), 12); if (!tag.isEmpty() && !tags.contains(tag)) tags.add(tag);
            }
            genres = Collections.unmodifiableList(tags);
        }
        boolean matches(String query) {
            String q = query.trim().toLowerCase(Locale.ROOT);
            return (title + " " + subtitle + " " + String.join(" ", genres)).toLowerCase(Locale.ROOT).contains(q);
        }
    }

    static FilmCatalog read(Context context) {
        synchronized (CACHE_LOCK) { return readLocked(context); }
    }
    private static FilmCatalog readLocked(Context context) {
        File dir = Config.dir(context); if (dir == null) return empty();
        File file = new File(dir, FILE);
        try {
            AtomicFile stored = new AtomicFile(file);
            // openRead also recovers an interrupted AtomicFile write on older Android versions.
            try (java.io.FileInputStream input = stored.openRead()) {
                if (input.getChannel().size() > 256 * 1024) return empty();
            }
            JSONObject root = new JSONObject(new String(stored.readFully(), StandardCharsets.UTF_8));
            List<Entry> entries = parse(root);
            for (int i = 0; i < entries.size(); i++) {
                Entry entry = entries.get(i);
                entry.poster = decode(context, new File(dir, "recommendations/" + entry.id + "-poster.jpg"), 240, 360);
                // Only a few entries carry landscape artwork; the rest use their own poster in detail views.
                if (i < 24) entry.hero = decode(context, new File(dir, "recommendations/" + entry.id + "-hero.jpg"), 1280, 720);
            }
            return new FilmCatalog(entries, bounded(root.optString("updated_at"), 40));
        } catch (Exception ignored) { return empty(); }
    }

    static List<Entry> parse(JSONObject root) {
        List<Entry> result = new ArrayList<>(); java.util.Set<String> ids = new java.util.HashSet<>();
        JSONArray items = root.optJSONArray("items");
        if (root.optInt("schema") != 1 || items == null) return result;
        for (int i = 0; i < Math.min(40, items.length()); i++) {
            JSONObject item = items.optJSONObject(i); if (item == null) continue;
            Entry entry = new Entry(item);
            if (!entry.id.matches("[0-9]{1,12}") || entry.title.isEmpty()
                    || !(entry.kind.equals("movie") || entry.kind.equals("tv")) || !ids.add(entry.id)) continue;
            result.add(entry);
        }
        return result;
    }

    List<Entry> select(String kind, String genre, String query) {
        List<Entry> result = new ArrayList<>();
        for (Entry entry : entries) if ((kind.isEmpty() || entry.kind.equals(kind))
                && (genre.isEmpty() || entry.genres.contains(genre)) && entry.matches(query)) result.add(entry);
        return result;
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
