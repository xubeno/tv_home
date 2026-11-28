package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.AtomicFile;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** Process-wide request coalescing and last-good storage; UI callbacks detach on destruction. */
final class FilmCatalogRepository {
    interface Fetcher { byte[] get(String url, int limit, long deadline) throws Exception; }
    interface Callback { void completed(boolean updated); }
    private static FilmCatalogRepository instance;
    private final File directory;
    private final SharedPreferences preferences;
    static final long MIN_REFRESH_MILLIS = TimeUnit.HOURS.toMillis(1);
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Set<Callback> listeners = new HashSet<>();
    private long lastAttempt = -1;
    private boolean inFlight;
    private static final int JSON_LIMIT = 2 * 1024 * 1024, IMAGE_LIMIT = 5 * 1024 * 1024;
    private static final String API = "https://m.douban.com/rexxar/api/v2/movie/";

    private FilmCatalogRepository(Context context) {
        directory = Config.dir(context);
        preferences = context.getSharedPreferences("film_catalog_sync", Context.MODE_PRIVATE);
    }
    static synchronized FilmCatalogRepository get(Context context) {
        if (instance == null) instance = new FilmCatalogRepository(context.getApplicationContext());
        return instance;
    }
    synchronized boolean request(Callback callback, String cachedAt) {
        if (inFlight) { listeners.add(callback); return true; }
        long now = SystemClock.elapsedRealtime(), wall = System.currentTimeMillis();
        long previous = preferences.getLong("last_attempt", 0);
        // Imported or already successful data is also fresh for the same minimum interval.
        try { previous = Math.max(previous, OffsetDateTime.parse(cachedAt).toInstant().toEpochMilli()); }
        catch (Exception ignored) { }
        if ((lastAttempt >= 0 && now - lastAttempt < MIN_REFRESH_MILLIS) || !refreshDue(wall, previous)) return false;
        listeners.add(callback);
        inFlight = true; lastAttempt = now;
        worker.execute(() -> {
            boolean updated = false;
            Log.i("FilmCatalog", "Refreshing recommendations; retaining last good cache");
            try {
                // Persist before sending HTTP, so a process restart cannot bypass the one-hour minimum.
                if (!preferences.edit().putLong("last_attempt", wall).commit()) throw new IOException("Request time not saved");
                refresh(directory, FilmCatalogRepository::download); updated = true;
            }
            catch (Exception e) { Log.i("FilmCatalog", "Refresh unavailable; keeping cache (" + e.getClass().getSimpleName() + ")"); }
            final boolean result = updated;
            main.post(() -> {
                List<Callback> callbacks;
                synchronized (FilmCatalogRepository.this) {
                    inFlight = false; callbacks = new ArrayList<>(listeners); listeners.clear();
                }
                if (result) Log.i("FilmCatalog", "Recommendations cached successfully");
                for (Callback listener : callbacks) listener.completed(result);
            });
        });
        return true;
    }
    synchronized void remove(Callback callback) { listeners.remove(callback); }
    static boolean refreshDue(long now, long previous) {
        return previous <= 0 || (now >= previous && now - previous >= MIN_REFRESH_MILLIS);
    }

    /** Both lists and every required poster must succeed before the atomic JSON commit. */
    static void refresh(File directory, Fetcher fetcher) throws Exception {
        if (directory == null) throw new IOException("Storage unavailable");
        File images = new File(directory, "recommendations");
        if (!images.isDirectory() && !images.mkdirs()) throw new IOException("Cache unavailable");
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        List<JSONObject> subjects = new ArrayList<>(); Set<String> ids = new HashSet<>();
        for (String kind : new String[]{"movie", "tv"}) {
            String url = "https://movie.douban.com/j/search_subjects?type=" + kind
                    + "&tag=%E7%83%AD%E9%97%A8&sort=recommend&page_limit=10&page_start=0";
            JSONArray list = json(fetcher, url, deadline).optJSONArray("subjects");
            if (list == null || list.length() == 0) throw new IOException("Empty listing");
            for (int i = 0; i < Math.min(10, list.length()); i++) {
                JSONObject subject = new JSONObject(list.getJSONObject(i).toString());
                String id = subject.optString("id");
                if (!id.matches("[0-9]{1,12}") || !ids.add(id)) throw new IOException("Invalid listing");
                subject.put("kind", kind); subject.put("landscape", i < 2); subjects.add(subject);
            }
        }
        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Future<JSONObject>> pending = new ArrayList<>(); JSONArray items = new JSONArray();
        try {
            for (JSONObject subject : subjects) pending.add(pool.submit(() -> subject(images, subject, fetcher, deadline)));
            for (Future<JSONObject> future : pending) {
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0) throw new IOException("Refresh timed out");
                items.put(future.get(remaining, TimeUnit.NANOSECONDS));
            }
        } finally {
            for (Future<?> future : pending) if (!future.isDone()) future.cancel(true);
            pool.shutdownNow();
        }
        JSONObject root = new JSONObject().put("schema", 1).put("source", "豆瓣公开影视资料")
                .put("updated_at", OffsetDateTime.now(ZoneOffset.ofHours(8)).toString()).put("items", items);
        if (FilmCatalog.parse(root).size() != subjects.size()) throw new IOException("Invalid catalogue");
        byte[] data = root.toString().getBytes(StandardCharsets.UTF_8);
        if (data.length > 256 * 1024) throw new IOException("Catalogue exceeds limit");
        synchronized (FilmCatalog.CACHE_LOCK) {
        AtomicFile target = new AtomicFile(new File(directory, FilmCatalog.FILE));
        FileOutputStream stream = null;
        try { stream = target.startWrite(); stream.write(data); target.finishWrite(stream); }
        catch (Exception e) { target.failWrite(stream); throw e; }
        Set<String> keep = new HashSet<>();
        for (String id : ids) { keep.add(id + "-poster.jpg"); keep.add(id + "-hero.jpg"); }
        File[] stale = images.listFiles((dir, name) -> name.matches("[0-9]{1,12}-(poster|hero)\\.jpg") && !keep.contains(name));
        if (stale != null) for (File file : stale) if (!file.delete()) Log.d("FilmCatalog", "Old artwork cleanup deferred");
        }
    }

    private static JSONObject subject(File images, JSONObject listed, Fetcher fetcher, long deadline) throws Exception {
        String id = listed.getString("id"); JSONObject detail = json(fetcher, API + id, deadline);
        String title = text(detail.optString("title", listed.optString("title")), 100);
        if (title.isEmpty()) throw new IOException("Missing title");
        String poster = id + "-poster.jpg";
        ensureArtwork(images, poster, listed.optString("cover"), fetcher, deadline);
        String hero = "";
        File existing = new File(images, id + "-hero.jpg");
        if (validArtwork(existing)) hero = existing.getName();
        else if (listed.optBoolean("landscape") && deadline - System.nanoTime() > TimeUnit.SECONDS.toNanos(10)) {
            try {
                JSONArray photos = json(fetcher, API + id + "/photos?start=0&count=8&type=S", deadline).optJSONArray("photos");
                if (photos != null) for (int i = 0; i < Math.min(8, photos.length()); i++) {
                    JSONObject image = photos.getJSONObject(i).getJSONObject("image").getJSONObject("large");
                    if (image.optInt("width") >= image.optInt("height", 1) * 1.5) {
                        ensureArtwork(images, existing.getName(), image.optString("url"), fetcher, deadline);
                        hero = existing.getName(); break;
                    }
                }
            } catch (Exception ignored) { /* A landscape is optional; the required poster remains available. */ }
        }
        JSONArray genres = new JSONArray(); JSONArray tags = detail.optJSONArray("genres");
        if (tags != null) for (int i = 0; i < Math.min(8, tags.length()); i++) genres.put(text(tags.optString(i), 12));
        JSONObject rating = detail.optJSONObject("rating");
        String score = rating == null ? "" : text(rating.optString("value"), 6);
        return new JSONObject().put("id", id).put("kind", listed.getString("kind")).put("title", title)
                .put("subtitle", text(detail.optString("card_subtitle"), 220)).put("genres", genres)
                .put("overview", text(detail.optString("intro"), 600)).put("rating", score)
                .put("poster", poster).put("hero", hero).put("source_url", "https://movie.douban.com/subject/" + id + "/");
    }
    private static String text(String value, int limit) { return value.length() <= limit ? value : value.substring(0, limit); }
    private static JSONObject json(Fetcher fetcher, String url, long deadline) throws Exception {
        byte[] data = fetcher.get(url, JSON_LIMIT, deadline);
        if (data.length > JSON_LIMIT) throw new IOException("JSON exceeds limit");
        return new JSONObject(new String(data, StandardCharsets.UTF_8));
    }
    private static void ensureArtwork(File images, String name, String url, Fetcher fetcher, long deadline) throws Exception {
        File target = new File(images, name);
        if (validArtwork(target)) return;
        if (!artworkUrl(url)) throw new IOException("Invalid artwork host");
        byte[] data = fetcher.get(url, IMAGE_LIMIT, deadline);
        if (data.length < 2 || data.length > IMAGE_LIMIT || data[0] != (byte)0xff || data[1] != (byte)0xd8)
            throw new IOException("Invalid JPEG");
        File temp = new File(images, name + ".tmp");
        try {
            try (FileOutputStream output = new FileOutputStream(temp)) { output.write(data); }
            if (!validArtwork(temp) || !temp.renameTo(target)) throw new IOException("Invalid artwork");
        } finally { if (temp.exists() && !temp.delete()) Log.d("FilmCatalog", "Temporary artwork cleanup deferred"); }
    }
    private static boolean validArtwork(File file) {
        if (!file.isFile() || file.length() < 2 || file.length() > IMAGE_LIMIT) return false;
        BitmapFactory.Options bounds = new BitmapFactory.Options(); bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), bounds);
        return bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outWidth <= 12000 && bounds.outHeight <= 12000;
    }
    static boolean artworkUrl(String value) {
        try {
            URL url = new URL(value);
            return url.getProtocol().equals("https") && url.getHost().endsWith(".doubanio.com")
                    && url.getUserInfo() == null && (url.getPort() == -1 || url.getPort() == 443);
        } catch (Exception ignored) { return false; }
    }
    private static boolean allowedUrl(URL url) {
        return url.getProtocol().equals("https") && url.getUserInfo() == null && (url.getPort() == -1 || url.getPort() == 443)
                && (url.getHost().equals("movie.douban.com") || url.getHost().equals("m.douban.com") || artworkUrl(url.toString()));
    }
    private static byte[] download(String address, int limit, long deadline) throws Exception {
        URL url = new URL(address);
        for (int redirects = 0; redirects < 4; redirects++) {
            if (!allowedUrl(url) || Thread.currentThread().isInterrupted()) throw new IOException("Request cancelled");
            long remaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
            if (remaining <= 0) throw new IOException("Refresh timed out");
            HttpURLConnection connection = (HttpURLConnection)url.openConnection();
            connection.setConnectTimeout((int)Math.min(5000, remaining));
            connection.setReadTimeout((int)Math.min(6000, remaining));
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("User-Agent", "Mozilla/5.0");
            connection.setRequestProperty("Referer", "https://m.douban.com/");
            try {
                int status = connection.getResponseCode();
                if (status >= 300 && status <= 399) {
                    String location = connection.getHeaderField("Location");
                    if (location == null) throw new IOException("Missing redirect");
                    url = new URL(url, location); continue;
                }
                if (status != 200 || connection.getContentLengthLong() > limit) throw new IOException("Response unavailable");
                try (InputStream stream = connection.getInputStream(); ByteArrayOutputStream data = new ByteArrayOutputStream()) {
                    byte[] buffer = new byte[8192]; int count;
                    while ((count = stream.read(buffer)) != -1) {
                        if (Thread.currentThread().isInterrupted() || System.nanoTime() >= deadline) throw new IOException("Refresh timed out");
                        if (data.size() + count > limit) throw new IOException("Response exceeds limit");
                        data.write(buffer, 0, count);
                    }
                    return data.toByteArray();
                }
            } finally { connection.disconnect(); }
        }
        throw new IOException("Too many redirects");
    }
}
