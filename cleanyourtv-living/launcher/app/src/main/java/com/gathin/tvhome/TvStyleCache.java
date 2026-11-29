package com.gathin.tvhome;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.util.AtomicFile;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Private last-known app data for the first frame; PackageManager revalidation follows asynchronously. */
final class TvStyleCache {
    static final String FILE = "tv_style_apps.json", ART = "tv-style-app-artwork";
    private static final String FILMS = "tv-style-film-artwork";
    private static final int MAX_APPS = 128, MAX_JSON = 128 * 1024, MAX_IMAGE = 2 * 1024 * 1024;
    private static final Object LOCK = new Object();
    private TvStyleCache() { }
    private static String locale(Context context) { return context.getResources().getConfiguration().getLocales().toLanguageTags(); }
    private static boolean packageName(String value) { return value.matches("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+") && value.length() <= 200; }
    private static JSONObject root(Context context) {
        AtomicFile file = new AtomicFile(new File(context.getFilesDir(), FILE));
        try (FileInputStream input = file.openRead()) {
            if (input.getChannel().size() > MAX_JSON) return new JSONObject();
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[4096]; int count;
            while ((count = input.read(buffer)) != -1) {
                if (bytes.size() + count > MAX_JSON) return new JSONObject();
                bytes.write(buffer, 0, count);
            }
            return new JSONObject(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
        } catch (Exception ignored) { return new JSONObject(); }
    }
    static List<TvStyleActivity.App> read(Context context) {
        synchronized (LOCK) {
            List<TvStyleActivity.App> result = new ArrayList<>(); JSONObject root = root(context);
            JSONArray items = root.optJSONArray("apps");
            if (root.optInt("schema") != 2 || !locale(context).equals(root.optString("locale")) || items == null) return result;
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < Math.min(MAX_APPS, items.length()); i++) {
                JSONObject item = items.optJSONObject(i); if (item == null) continue;
                String pkg = item.optString("package"), label = item.optString("label");
                ComponentName component = ComponentName.unflattenFromString(item.optString("component"));
                if (!packageName(pkg) || !seen.add(pkg) || label.isEmpty() || label.length() > 200
                        || component == null || !pkg.equals(component.getPackageName())) continue;
                File image = new File(context.getFilesDir(), ART + "/" + pkg + ".png");
                if (!image.isFile() || image.length() > MAX_IMAGE) continue;
                BitmapFactory.Options options = new BitmapFactory.Options(); options.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(image.getPath(), options);
                if (options.outWidth < 1 || options.outHeight < 1 || options.outWidth > 1280 || options.outHeight > 720) continue;
                Bitmap bitmap = BitmapFactory.decodeFile(image.getPath()); if (bitmap == null) continue;
                bitmap.setDensity(item.optInt("density", context.getResources().getDisplayMetrics().densityDpi));
                result.add(new TvStyleActivity.App(pkg, label, component,
                        new BitmapDrawable(context.getResources(), bitmap), item.optString("stamp")));
            }
            return result;
        }
    }
    static void write(Context context, List<TvStyleActivity.App> apps) {
        synchronized (LOCK) {
            try {
                JSONArray items = new JSONArray(); Set<String> keep = new HashSet<>();
                for (TvStyleActivity.App app : apps) {
                    if (items.length() >= MAX_APPS) break;
                    if (!packageName(app.pkg) || app.art == null) continue;
                    Bitmap original = original(app);
                    items.put(new JSONObject().put("package", app.pkg).put("label", app.label)
                            .put("component", app.component.flattenToString()).put("stamp", app.stamp)
                            .put("density", original == null ? context.getResources().getDisplayMetrics().densityDpi : original.getDensity()));
                    keep.add(app.pkg + ".png");
                }
                String signature = items.toString(); JSONObject previous = root(context);
                File directory = new File(context.getFilesDir(), ART);
                boolean complete = directory.isDirectory();
                for (String name : keep) if (!new File(directory, name).isFile()) complete = false;
                if (complete && previous.optInt("schema") == 2 && locale(context).equals(previous.optString("locale"))
                        && signature.equals(String.valueOf(previous.optJSONArray("apps")))) return;
                if (!directory.isDirectory() && !directory.mkdirs()) return;
                for (TvStyleActivity.App app : apps) {
                    if (!keep.contains(app.pkg + ".png")) continue;
                    if (Thread.currentThread().isInterrupted()) return;
                    Bitmap bitmap = original(app); boolean owned = bitmap == null;
                    if (owned) {
                        bitmap = Bitmap.createBitmap(480, 270, Bitmap.Config.ARGB_8888);
                        bitmap.setDensity(context.getResources().getDisplayMetrics().densityDpi);
                        Rect before = new Rect(app.art.getBounds());
                        try { app.art.setBounds(0, 0, 480, 270); app.art.draw(new Canvas(bitmap)); }
                        finally { app.art.setBounds(before); }
                    }
                    AtomicFile image = new AtomicFile(new File(directory, app.pkg + ".png")); FileOutputStream stream = null;
                    try {
                        stream = image.startWrite();
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) throw new java.io.IOException("Artwork");
                        image.finishWrite(stream);
                    } catch (Exception failure) { image.failWrite(stream); throw failure; }
                    finally { if (owned) bitmap.recycle(); }
                }
                byte[] data = new JSONObject().put("schema", 2).put("locale", locale(context)).put("apps", items)
                        .toString().getBytes(StandardCharsets.UTF_8);
                if (data.length > MAX_JSON) return;
                AtomicFile target = new AtomicFile(new File(context.getFilesDir(), FILE)); FileOutputStream stream = null;
                try { stream = target.startWrite(); stream.write(data); target.finishWrite(stream); }
                catch (Exception failure) { target.failWrite(stream); throw failure; }
                File[] stale = directory.listFiles((dir, name) -> name.endsWith(".png") && !keep.contains(name));
                if (stale != null) for (File file : stale) file.delete();
            } catch (Exception ignored) { /* A failed snapshot never blocks discovery or clears the previous metadata. */ }
        }
    }
    private static Bitmap original(TvStyleActivity.App app) {
        if (!(app.art instanceof BitmapDrawable)) return null;
        Bitmap bitmap = ((BitmapDrawable)app.art).getBitmap();
        return bitmap.getWidth() <= 1280 && bitmap.getHeight() <= 720 ? bitmap : null;
    }
    static void readFilms(Context context, FilmCatalog catalog) {
        synchronized (LOCK) {
            File directory = new File(context.getFilesDir(), FILMS);
            try {
                java.util.Map<String, Integer> positions = new java.util.HashMap<>();
                for (FilmCatalog.Entry entry : catalog.entries) {
                    int position = positions.getOrDefault(entry.kind, 0); positions.put(entry.kind, position + 1);
                    if (position < 8) entry.poster = prepared(context, new File(directory, entry.id + "-poster.jpg"), 240, 360);
                    if (position == 0) entry.hero = prepared(context, new File(directory, entry.id + "-hero.jpg"), 960, 540);
                }
            } catch (Exception ignored) { /* The first-ever launch falls back to metadata until preparation finishes. */ }
        }
    }
    private static BitmapDrawable prepared(Context context, File file, int width, int height) {
        if (!file.isFile() || file.length() > 768 * 1024) return null;
        BitmapFactory.Options options = new BitmapFactory.Options(); options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), options);
        if (options.outWidth < 1 || options.outHeight < 1 || options.outWidth > width || options.outHeight > height) return null;
        options.inJustDecodeBounds = false; options.inPreferredConfig = Bitmap.Config.RGB_565;
        Bitmap bitmap = BitmapFactory.decodeFile(file.getPath(), options);
        return bitmap == null ? null : new BitmapDrawable(context.getResources(), bitmap);
    }
    static void writeFilms(Context context, FilmCatalog catalog) {
        synchronized (LOCK) {
            if (catalog.entries.isEmpty()) return;
            try {
                File directory = new File(context.getFilesDir(), FILMS);
                if (!directory.isDirectory() && !directory.mkdirs()) return;
                StringBuilder signature = new StringBuilder();
                for (FilmCatalog.Entry entry : catalog.entries) signature.append(entry.id).append(':').append(entry.kind).append(';');
                AtomicFile index = new AtomicFile(new File(directory, "index.json"));
                try {
                    JSONObject previous = new JSONObject(new String(index.readFully(), StandardCharsets.UTF_8));
                    if (catalog.updated.equals(previous.optString("updated")) && signature.toString().equals(previous.optString("signature"))) return;
                } catch (Exception ignored) { }
                java.util.Map<String, Integer> positions = new java.util.HashMap<>(); Set<String> keep = new HashSet<>();
                for (FilmCatalog.Entry entry : catalog.entries) {
                    if (Thread.currentThread().isInterrupted()) return;
                    int position = positions.getOrDefault(entry.kind, 0); positions.put(entry.kind, position + 1);
                    if (position < 8) saveFilm(directory, entry.id + "-poster.jpg", entry.poster, 240, 360, keep);
                    if (position == 0) saveFilm(directory, entry.id + "-hero.jpg", entry.hero, 960, 540, keep);
                }
                FileOutputStream stream = null;
                try {
                    stream = index.startWrite(); stream.write(new JSONObject().put("updated", catalog.updated).put("signature", signature.toString()).toString().getBytes(StandardCharsets.UTF_8));
                    index.finishWrite(stream);
                } catch (Exception failure) { index.failWrite(stream); throw failure; }
                File[] stale = directory.listFiles((dir, name) -> name.endsWith(".jpg") && !keep.contains(name));
                if (stale != null) for (File file : stale) file.delete();
            } catch (Exception ignored) { /* Keep the last usable first-frame images on preparation failure. */ }
        }
    }
    private static void saveFilm(File directory, String name, android.graphics.drawable.Drawable art,
            int width, int height, Set<String> keep) throws Exception {
        if (!(art instanceof BitmapDrawable)) return;
        Bitmap original = ((BitmapDrawable)art).getBitmap();
        float scale = Math.min(1f, Math.min(width / (float)original.getWidth(), height / (float)original.getHeight()));
        Bitmap bitmap = Bitmap.createScaledBitmap(original, Math.max(1, Math.round(original.getWidth() * scale)),
                Math.max(1, Math.round(original.getHeight() * scale)), true);
        AtomicFile target = new AtomicFile(new File(directory, name)); FileOutputStream stream = null;
        try {
            stream = target.startWrite();
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)) throw new java.io.IOException("Film artwork");
            target.finishWrite(stream); keep.add(name);
        } catch (Exception failure) { target.failWrite(stream); throw failure; }
        finally { if (bitmap != original) bitmap.recycle(); }
    }
}
