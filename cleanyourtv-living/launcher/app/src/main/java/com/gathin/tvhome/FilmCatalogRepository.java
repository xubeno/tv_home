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
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** One background refresh per process; independent platform failures, bounded cache and atomic commit. */
final class FilmCatalogRepository {
    interface Callback { void completed(boolean updated); }
    private static FilmCatalogRepository instance;
    static final long MIN_REFRESH_MILLIS = TimeUnit.HOURS.toMillis(6);
    static final int METADATA_REVISION = 2;
    private static final int IMAGE_LIMIT = 5 * 1024 * 1024;
    private final Context context;
    private final File directory;
    private final SharedPreferences preferences;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Set<Callback> listeners = new HashSet<>();
    private long lastAttempt = -1;
    private String lastPlatforms = "";
    private boolean inFlight;
    private FilmCatalogRepository(Context context) {
        this.context = context; directory = Config.dir(context);
        preferences = context.getSharedPreferences("platform_recommendation_sync", Context.MODE_PRIVATE);
    }
    static synchronized FilmCatalogRepository get(Context context) {
        if (instance == null) instance = new FilmCatalogRepository(context.getApplicationContext());
        return instance;
    }
    synchronized boolean request(Callback callback, boolean manual) {
        if (inFlight) { listeners.add(callback); return true; }
        Map<RecommendationPlatform, String> installed = RecommendationPlatform.installed(context);
        String platforms = fingerprint(installed);
        long now = SystemClock.elapsedRealtime(), wall = System.currentTimeMillis();
        boolean changed = !platforms.equals(preferences.getString("platforms", null))
                || preferences.getInt("metadata_revision", 0) != METADATA_REVISION;
        long previous = preferences.getLong("last_attempt", 0);
        if (!manual && !changed && ((lastPlatforms.equals(platforms) && lastAttempt >= 0 && now - lastAttempt < MIN_REFRESH_MILLIS)
                || !refreshDue(wall, previous))) return false;
        listeners.add(callback); inFlight = true; lastAttempt = now; lastPlatforms = platforms;
        worker.execute(() -> {
            boolean updated = false;
            try {
                if (!preferences.edit().putLong("last_attempt", wall).putString("platforms", platforms)
                        .putInt("metadata_revision", METADATA_REVISION).commit()) throw new IOException("Cannot save refresh time");
                refresh(directory, installed, RecommendationHttp::request); updated = true;
            } catch (Exception e) { Log.i("FilmCatalog", "Platform refresh unavailable: " + e.getClass().getSimpleName()); }
            final boolean result = updated;
            main.post(() -> {
                List<Callback> callbacks;
                synchronized (FilmCatalogRepository.this) { inFlight = false; callbacks = new ArrayList<>(listeners); listeners.clear(); }
                for (Callback listener : callbacks) listener.completed(result);
            });
        });
        return true;
    }
    synchronized void remove(Callback callback) { listeners.remove(callback); }
    static boolean refreshDue(long now, long previous) {
        return previous <= 0 || (now >= previous && now - previous >= MIN_REFRESH_MILLIS);
    }
    static String fingerprint(Map<RecommendationPlatform, String> installed) {
        StringBuilder key = new StringBuilder();
        for (RecommendationPlatform platform : RecommendationPlatform.values()) if (installed.containsKey(platform))
            key.append(platform.key).append('=').append(installed.get(platform)).append(';');
        return key.toString();
    }
    static void refresh(File directory, Map<RecommendationPlatform, String> installed, RecommendationHttp.Fetcher http) throws Exception {
        if (directory == null) throw new IOException("Storage unavailable");
        File images = new File(directory, FilmCatalog.ARTWORK);
        if (!images.isDirectory() && !images.mkdirs()) throw new IOException("Cache unavailable");
        JSONObject old;
        synchronized (FilmCatalog.CACHE_LOCK) { old = FilmCatalog.readRoot(directory); }
        long now = System.currentTimeMillis(), start = System.nanoTime();
        long metadataDeadline = start + TimeUnit.SECONDS.toNanos(45), deadline = start + TimeUnit.SECONDS.toNanos(90);
        Map<RecommendationPlatform, Future<List<JSONObject>>> pending = new LinkedHashMap<>();
        ExecutorService pool = Executors.newFixedThreadPool(4);
        List<JSONObject> candidates = new ArrayList<>(); JSONObject states = new JSONObject(); int successes = 0;
        try {
            for (RecommendationPlatform platform : RecommendationPlatform.values()) if (installed.containsKey(platform))
                pending.put(platform, pool.submit(() -> PlatformRecommendations.fetch(platform, installed.get(platform), http, metadataDeadline)));
            for (Map.Entry<RecommendationPlatform, Future<List<JSONObject>>> task : pending.entrySet()) {
                RecommendationPlatform platform = task.getKey();
                try {
                    long remaining = metadataDeadline - System.nanoTime(); if (remaining <= 0) throw new IOException("Metadata deadline exceeded");
                    List<JSONObject> items = task.getValue().get(remaining, TimeUnit.NANOSECONDS); successes++;
                    for (JSONObject item : items) { item.put("checked_at", now); candidates.add(item); }
                    states.put(platform.key, new JSONObject().put("status", "updated").put("eligible", items.size()));
                } catch (Exception failure) {
                    // Keep previously checked content for an installed source during an outage, regardless of age.
                    JSONArray items = old.optJSONArray("items"); int kept = 0;
                    if (items != null) for (int i = 0; i < items.length(); i++) {
                        JSONObject item = items.optJSONObject(i); if (item == null || !item.optString("platform").equals(platform.key)) continue;
                        FilmCatalog.Entry entry = new FilmCatalog.Entry(item);
                        if (entry.hasValidCheckTime(now) && (!entry.tvCheck.equals("native_verified") || entry.verifiedVersion.equals(installed.get(platform)))) {
                            candidates.add(new JSONObject(item.toString())); kept++;
                        }
                    }
                    states.put(platform.key, new JSONObject().put("status", "cached").put("eligible", kept));
                }
            }
        } finally { for (Future<?> task : pending.values()) if (!task.isDone()) task.cancel(true); pool.shutdownNow(); }
        if (!installed.isEmpty() && successes == 0 && (old.optInt("schema") != 2 || fingerprint(installed).equals(old.optString("platforms")))) throw new IOException("All sources unavailable");
        JSONArray items = new JSONArray(); ExecutorService artwork = Executors.newFixedThreadPool(3);
        long overviewDeadline = Math.min(deadline, System.nanoTime() + TimeUnit.SECONDS.toNanos(20));
        Map<String, JSONObject> previousItems = new java.util.HashMap<>(); JSONArray previous = old.optJSONArray("items");
        if (previous != null) for (int i = 0; i < previous.length(); i++) {
            JSONObject item = previous.optJSONObject(i); if (item != null) previousItems.put(item.optString("id"), item);
        }
        List<Future<JSONObject>> saved = new ArrayList<>(); Map<RecommendationPlatform, Set<String>> heroKinds = new LinkedHashMap<>();
        try {
            Set<String> ids = new HashSet<>();
            for (JSONObject item : candidates) {
                String id = item.optString("id"); if (!id.matches("[A-Za-z0-9_]{1,96}") || !ids.add(id)) continue;
                RecommendationPlatform platform = RecommendationPlatform.from(item.optString("platform"));
                Set<String> kinds = heroKinds.computeIfAbsent(platform, ignored -> new HashSet<>());
                boolean landscape = !item.optString("hero_url").isEmpty() && kinds.add(item.optString("kind"));
                saved.add(artwork.submit(() -> {
                    try {
                        PlatformRecommendations.enrichOverview(item, http, overviewDeadline);
                        JSONObject prior = previousItems.get(id);
                        if (item.optString("overview").trim().isEmpty() && prior != null
                                && item.optString("platform").equals(prior.optString("platform"))
                                && item.optString("content_id").equals(prior.optString("content_id"))
                                && FilmCatalog.titleKey(item.optString("title")).equals(FilmCatalog.titleKey(prior.optString("title"))))
                            item.put("overview", prior.optString("overview"));
                        ensureArtwork(images, id + "-poster.jpg", item.optString("poster_url"), http, deadline);
                        if (landscape && !item.optString("hero_url").isEmpty()) try {
                            ensureArtwork(images, id + "-hero.jpg", item.optString("hero_url"), http, deadline);
                        } catch (Exception ignored) { }
                        return item;
                    } catch (Exception ignored) { return null; }
                }));
            }
            for (Future<JSONObject> job : saved) {
                long remaining = deadline - System.nanoTime(); if (remaining <= 0) throw new IOException("Artwork deadline exceeded");
                JSONObject item = job.get(remaining, TimeUnit.NANOSECONDS); if (item != null) items.put(item);
            }
        } finally { for (Future<?> task : saved) if (!task.isDone()) task.cancel(true); artwork.shutdownNow(); }
        JSONObject root = new JSONObject().put("schema", 2).put("metadata_revision", METADATA_REVISION)
                .put("platforms", fingerprint(installed)).put("platform_status", states)
                .put("updated_at", OffsetDateTime.now(ZoneOffset.ofHours(8)).toString()).put("items", items);
        if (FilmCatalog.parseCandidates(root).size() != items.length()) throw new IOException("Invalid platform catalogue");
        byte[] bytes = root.toString().getBytes(StandardCharsets.UTF_8); if (bytes.length > 512 * 1024) throw new IOException("Catalogue too large");
        synchronized (FilmCatalog.CACHE_LOCK) {
            AtomicFile target = new AtomicFile(new File(directory, FilmCatalog.FILE)); FileOutputStream stream = null;
            try { stream = target.startWrite(); stream.write(bytes); target.finishWrite(stream); }
            catch (Exception e) { target.failWrite(stream); throw e; }
            Set<String> keep = new HashSet<>();
            for (int i = 0; i < items.length(); i++) { String id = items.getJSONObject(i).getString("id"); keep.add(id + "-poster.jpg"); keep.add(id + "-hero.jpg"); }
            File[] stale = images.listFiles((dir, name) -> name.matches("[A-Za-z0-9_]{1,96}-(poster|hero)\\.jpg") && !keep.contains(name));
            if (stale != null) for (File file : stale) file.delete();
        }
        Log.i("FilmCatalog", "Platform candidates=" + items.length() + ", displayed=" + FilmCatalog.parse(root).size());
    }
    private static void ensureArtwork(File images, String name, String url, RecommendationHttp.Fetcher http, long deadline) throws Exception {
        File target = new File(images, name); if (validArtwork(target)) return;
        if (!RecommendationHttp.artworkUrl(url)) throw new IOException("Invalid artwork URL");
        byte[] data = http.request(url, null, IMAGE_LIMIT, deadline);
        if (data.length < 2 || data.length > IMAGE_LIMIT) throw new IOException("Invalid artwork size");
        File temp = new File(images, name + ".tmp");
        try {
            try (FileOutputStream output = new FileOutputStream(temp)) { output.write(data); }
            if (!validArtwork(temp) || !temp.renameTo(target)) throw new IOException("Invalid artwork");
        } finally { if (temp.exists()) temp.delete(); }
    }
    private static boolean validArtwork(File file) {
        if (!file.isFile() || file.length() < 2 || file.length() > IMAGE_LIMIT) return false;
        BitmapFactory.Options bounds = new BitmapFactory.Options(); bounds.inJustDecodeBounds = true; BitmapFactory.decodeFile(file.getPath(), bounds);
        return bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outWidth <= 12000 && bounds.outHeight <= 12000;
    }
}
