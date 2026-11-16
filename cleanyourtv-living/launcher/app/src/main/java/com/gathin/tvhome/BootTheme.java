package com.gathin.tvhome;

import android.content.Context;
import android.util.AtomicFile;
import android.util.Log;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

/** Extends the upstream early-storage theme fallback to the opted-in static wallpaper. */
final class BootTheme {
    private static final long MAX_BYTES = 8L * 1024 * 1024;
    static final String WALLPAPER = "boot-wallpaper.jpg";

    static boolean storageReady(File directory, boolean mounted) {
        // Some Xiaomi builds report MEDIA_MOUNTED before the app's directory is available.
        return mounted && directory != null && directory.isDirectory() && directory.canRead();
    }

    static File wallpaper(Context c, File source, boolean ready, boolean enabled) {
        File available = source != null && source.isFile() && source.length() > 0 ? source : null;
        if (!enabled) return available;
        AtomicFile cached = new AtomicFile(new File(c.getFilesDir(), WALLPAPER));
        if (!ready) return cached.getBaseFile().isFile() && cached.getBaseFile().length() > 0
                ? cached.getBaseFile() : null;
        if (available == null || available.length() > MAX_BYTES) {
            cached.delete();
            return available;
        }
        File copy = cached.getBaseFile();
        if (copy.length() == available.length() && copy.lastModified() == available.lastModified()) return available;
        FileOutputStream output = null;
        try (FileInputStream input = new FileInputStream(available)) {
            output = cached.startWrite();
            byte[] buffer = new byte[8192];
            int count; long total = 0;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > MAX_BYTES) throw new java.io.IOException("Wallpaper cache size limit");
                output.write(buffer, 0, count);
            }
            cached.finishWrite(output);
            if (!copy.setLastModified(available.lastModified())) Log.w("TvHome.Config", "Wallpaper cache timestamp unavailable");
        } catch (java.io.IOException failure) {
            if (output != null) cached.failWrite(output);
            Log.w("TvHome.Config", "Wallpaper cache unavailable", failure);
        }
        return available;
    }
}
