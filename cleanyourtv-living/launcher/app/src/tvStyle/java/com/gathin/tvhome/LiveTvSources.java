package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AtomicFile;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Private source lists and validated last-good caches; no bundled channel URLs. */
final class LiveTvSources {
    static final String PREFS = "live_tv";
    interface Fetcher { String fetch(String url) throws Exception; }
    static final class Source {
        final String id, name, url;
        Source(String id, String name, String url) { this.id = id; this.name = name; this.url = url; }
    }
    static final class Loaded {
        final LivePlaylist playlist;
        final boolean stale;
        Loaded(LivePlaylist playlist, boolean stale) { this.playlist = playlist; this.stale = stale; }
    }
    private final SharedPreferences prefs;
    private final File directory;
    private final Fetcher fetcher;
    private final File importDirectory;
    LiveTvSources(Context c) { this(c, LiveTvSources::fetch); }
    LiveTvSources(Context c, Fetcher fetcher) {
        prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        directory = new File(c.getFilesDir(), "live-tv"); this.fetcher = fetcher;
        File external = c.getExternalFilesDir(null);
        importDirectory = new File(external == null ? c.getFilesDir() : external, "live-tv-imports");
    }
    synchronized List<Source> list() {
        List<Source> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs.getString("sources", "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i); String id = item.getString("id");
                if (!id.matches("[a-f0-9-]{36}")) continue;
                result.add(new Source(id, item.getString("name"), item.optString("url")));
            }
        } catch (Exception ignored) { /* A malformed entry never becomes a filesystem path. */ }
        return result;
    }
    Source selected() {
        List<Source> sources = list(); String id = prefs.getString("selected", "");
        for (Source s : sources) if (s.id.equals(id)) return s;
        return sources.isEmpty() ? null : sources.get(0);
    }
    void select(Source source) { prefs.edit().putString("selected", source.id).apply(); }
    synchronized Source save(Source previous, String name, String url, String text) throws Exception {
        name = name.trim(); url = normalizeSubscription(url);
        if (name.isEmpty() || name.length() > 80 || (!url.isEmpty() && !playlistUrl(url))) throw new IllegalArgumentException("Source");
        List<Source> sources = list();
        if (previous == null && sources.size() >= 20) throw new IllegalArgumentException("Limit");
        Source source = new Source(previous == null ? UUID.randomUUID().toString() : previous.id, name, url);
        if (url.isEmpty()) { LivePlaylist.parse(text); write(source, text); }
        // Changing a subscription must never reuse a different server's old cache.
        else if (previous != null && !previous.url.equals(url)) cache(source).delete();
        boolean found = false;
        for (int i = 0; i < sources.size(); i++) if (sources.get(i).id.equals(source.id)) { sources.set(i, source); found = true; break; }
        if (!found) sources.add(source);
        persist(sources); select(source); return source;
    }
    synchronized void delete(Source source) throws Exception {
        List<Source> sources = list(); sources.removeIf(s -> s.id.equals(source.id));
        persist(sources); cache(source).delete();
        if (source.id.equals(prefs.getString("selected", ""))) prefs.edit().remove("selected").apply();
    }
    private void persist(List<Source> sources) throws Exception {
        JSONArray json = new JSONArray();
        for (Source source : sources) json.put(new JSONObject().put("id", source.id).put("name", source.name).put("url", source.url));
        if (!prefs.edit().putString("sources", json.toString()).commit()) throw new IOException("Save");
    }
    Loaded load(Source source, boolean force) throws Exception {
        String saved = null;
        try { saved = read(source); } catch (IOException ignored) { /* Fetch remotely if possible. */ }
        if (source.url.isEmpty()) return new Loaded(LivePlaylist.parse(saved), false);
        if (!force && saved != null && System.currentTimeMillis() - cache(source).getBaseFile().lastModified() < 6 * 60 * 60 * 1000L) {
            try { return new Loaded(LivePlaylist.parse(saved), false); } catch (IllegalArgumentException ignored) { /* Repair a corrupt cache. */ }
        }
        try {
            String raw = fetcher.fetch(source.url);
            LivePlaylist playlist = LivePlaylist.parse(raw);
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
            synchronized (this) {
                for (Source s : list()) if (s.id.equals(source.id) && s.url.equals(source.url)) { write(source, raw); break; }
            }
            return new Loaded(playlist, false);
        } catch (Exception failure) {
            if (failure instanceof InterruptedException || Thread.currentThread().isInterrupted()) throw failure;
            if (saved != null) return new Loaded(LivePlaylist.parse(saved), true);
            throw failure;
        }
    }
    String read(Source source) throws IOException {
        synchronized (this) { try (InputStream input = cache(source).openRead()) { return bounded(input); } }
    }
    private AtomicFile cache(Source source) { return new AtomicFile(new File(directory, source.id + ".txt")); }
    private void write(Source source, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > LivePlaylist.MAX_BYTES) throw new IOException("Size");
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Directory");
        AtomicFile file = cache(source); FileOutputStream output = null;
        try { output = file.startWrite(); output.write(bytes); file.finishWrite(output); }
        catch (IOException failure) { file.failWrite(output); throw failure; }
    }
    String lastChannel(Source source) { return prefs.getString("channel:" + source.id, ""); }
    void remember(Source source, LivePlaylist.Channel channel) { prefs.edit().putString("channel:" + source.id, channel.key).apply(); }
    int lastLine(Source source, LivePlaylist.Channel channel) { return prefs.getInt("line:" + source.id + ":" + channel.key, 0); }
    void rememberLine(Source source, LivePlaylist.Channel channel, int line) { prefs.edit().putInt("line:" + source.id + ":" + channel.key, line).apply(); }
    Set<String> favorites(Source source) { return new HashSet<>(prefs.getStringSet("favorites:" + source.id, java.util.Collections.emptySet())); }
    void favorite(Source source, LivePlaylist.Channel channel) {
        Set<String> selected = favorites(source); if (!selected.remove(channel.key)) selected.add(channel.key);
        prefs.edit().putStringSet("favorites:" + source.id, selected).apply();
    }
    static boolean playlistUrl(String address) {
        try {
            URI u = new URI(address);
            return ("https".equalsIgnoreCase(u.getScheme()) || "http".equalsIgnoreCase(u.getScheme()))
                    && u.getHost() != null && u.getUserInfo() == null;
        } catch (Exception invalid) { return false; }
    }
    static String normalizeSubscription(String input) {
        String address = input.trim();
        for (String prefix : new String[]{"https://add.aptv.app/", "https://gh.aptv.app/"}) {
            if (address.startsWith(prefix)) address = address.substring(prefix.length());
        }
        return address;
    }
    List<File> importFiles() {
        if (!importDirectory.isDirectory()) importDirectory.mkdirs();
        File[] files = importDirectory.listFiles(file -> {
            String name = file.getName().toLowerCase(java.util.Locale.ROOT);
            return file.isFile() && (name.endsWith(".m3u") || name.endsWith(".m3u8") || name.endsWith(".txt"));
        });
        if (files == null) return java.util.Collections.emptyList();
        java.util.Arrays.sort(files, java.util.Comparator.comparing(File::getName));
        return java.util.Arrays.asList(files);
    }
    Source importFile(File file) throws Exception {
        File canonical = file.getCanonicalFile();
        if (!importDirectory.getCanonicalFile().equals(canonical.getParentFile()) || !canonical.isFile()) throw new IOException("Import path");
        String raw;
        try (InputStream input = new FileInputStream(canonical)) { raw = bounded(input); }
        String name = canonical.getName().replaceFirst("(?i)\\.(m3u8?|txt)$", "");
        if (name.length() > 80) name = name.substring(0, 80);
        return save(null, name, "", raw);
    }
    private static String fetch(String address) throws Exception {
        URL url = new URL(address);
        for (int redirects = 0; redirects < 5; redirects++) {
            if (!playlistUrl(url.toString())) throw new IOException("URL");
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
            HttpURLConnection c = (HttpURLConnection) url.openConnection();
            c.setConnectTimeout(5000); c.setReadTimeout(8000); c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent", "CleanYourTV-Live/1.0");
            try {
                int code = c.getResponseCode();
                if (code >= 300 && code < 400) {
                    String location = c.getHeaderField("Location"); if (location == null) throw new IOException("Redirect");
                    url = new URL(url, location); continue;
                }
                if (code != 200 || c.getContentLengthLong() > LivePlaylist.MAX_BYTES) throw new IOException("Response");
                try (InputStream input = c.getInputStream()) { return bounded(input); }
            } finally { c.disconnect(); }
        }
        throw new IOException("Redirect limit");
    }
    static String bounded(InputStream input) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(); byte[] buffer = new byte[8192]; int count;
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(20);
        while ((count = input.read(buffer)) != -1) {
            if (Thread.currentThread().isInterrupted() || System.nanoTime() > deadline) throw new IOException("Cancelled or timed out");
            if (bytes.size() + count > LivePlaylist.MAX_BYTES) throw new IOException("Size");
            bytes.write(buffer, 0, count);
        }
        return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
    }
}
