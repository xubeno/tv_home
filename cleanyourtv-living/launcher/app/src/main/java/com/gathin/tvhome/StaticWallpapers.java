package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.ExifInterface;
import android.net.Uri;
import android.util.AtomicFile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

/** Locally owned static pictures. Import and preset generation run on the editor's worker. */
final class StaticWallpapers {
    static final String PREFIX = "local:";
    static final String DIM_KEY = "wallpaper_dim_choice";
    static final String[] PRESETS = {"mist", "coast", "sand", "red"};
    static final long MAX_IMPORT_BYTES = 32L * 1024 * 1024;
    private StaticWallpapers() { }

    static File directory(Context context) { return new File(context.getFilesDir(), "static-wallpapers"); }

    static File resolve(Context context, String choice) {
        if (choice == null || !choice.startsWith(PREFIX)) return null;
        String name=choice.substring(PREFIX.length());
        if(name.isEmpty()||name.length()>160||name.contains("/")||name.contains("\\")||name.contains("..")
                ||!name.toLowerCase(java.util.Locale.ROOT).matches(".+\\.(jpg|jpeg|png|webp)"))return null;
        File file = new File(directory(context), name);
        try {
            if(!file.getCanonicalFile().getParentFile().equals(directory(context).getCanonicalFile()))return null;
        } catch(IOException invalid){return null;}
        return file.isFile() && file.length() > 0 ? file : null;
    }

    static String label(Context context,File file) {
        String name=file.getName();
        int[] labels={R.string.wp_mist,R.string.wp_coast,R.string.wp_sand,R.string.wp_red};
        for(int i=0;i<PRESETS.length;i++)if(name.equals("preset-"+PRESETS[i]+"-v1.jpg"))return context.getString(labels[i]);
        if(name.matches("xiaomi-wallpaper_[1-5]\\.jpg"))return context.getString(R.string.wg_number,Integer.parseInt(name.substring(17,18)));
        if(name.startsWith("import-"))return context.getString(R.string.wp_imported);
        int dot=name.lastIndexOf('.');return dot>0?name.substring(0,dot):name;
    }

    static int dim(int value) { return Math.max(0, Math.min(90, value)); }

    static boolean apply(Context context, String choice, int dim) {
        if (choice != null && choice.startsWith(PREFIX) && resolve(context, choice) == null) return false;
        SharedPreferences prefs = context.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        SharedPreferences.Editor edit = prefs.edit().putInt(DIM_KEY, dim(dim))
                .putLong(Config.SETTINGS_REVISION_KEY, prefs.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1);
        if (choice == null) edit.remove(Config.WALLPAPER_CHOICE_KEY);
        else edit.putString(Config.WALLPAPER_CHOICE_KEY, choice);
        boolean saved = edit.commit();
        if (saved) VideoWallpaper.choose(context, "home", "");
        return saved;
    }

    static File preset(Context context, String name) throws IOException {
        boolean known = false;
        for (String value : PRESETS) known |= value.equals(name);
        if (!known) throw new IOException("Unknown preset");
        File file = new File(directory(context), "preset-" + name + "-v1.jpg");
        if (file.isFile() && file.length() > 0) {
            BitmapFactory.Options bounds = new BitmapFactory.Options(); bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), bounds);
            if (bounds.outWidth == 3840 && bounds.outHeight == 2160) return file;
        }
        // Keep the existing preset filenames/selections while upgrading their artwork to UHD.
        Bitmap image = Bitmap.createBitmap(3840, 2160, Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas = new Canvas(image);
            canvas.scale(2, 2);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            int top, bottom;
            switch (name) {
                case "coast": top = 0xffc3dfe3; bottom = 0xff347b8a; break;
                case "sand": top = 0xffe5c5a6; bottom = 0xff8d6250; break;
                case "red": top = 0xff702631; bottom = 0xff080b12; break;
                default: top = 0xffb6cedf; bottom = 0xff6d8f9d;
            }
            paint.setShader(new LinearGradient(0, 0, name.equals("red") ? 1920 : 0, 1080,
                    top, bottom, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, 1920, 1080, paint);
            paint.setShader(null);
            if (name.equals("mist")) {
                ridge(canvas, paint, 0xff83a3b4, new float[]{0,700, 230,480, 460,590, 790,220, 1110,540, 1370,380, 1920,720});
                ridge(canvas, paint, 0xff52788b, new float[]{0,820, 280,610, 530,760, 980,480, 1240,650, 1580,430, 1920,700});
                ridge(canvas, paint, 0xff2f5268, new float[]{0,970, 420,750, 760,860, 1190,680, 1570,780, 1920,640});
            } else if (name.equals("coast")) {
                paint.setColor(0xff7cb6be); canvas.drawRect(0, 470, 1920, 1080, paint);
                ridge(canvas, paint, 0xffe0d4b5, new float[]{0,1080, 350,1010, 750,890, 1130,820, 1510,780, 1920,690});
                paint.setColor(0xffdbebdf); paint.setStrokeWidth(8); canvas.drawLine(0, 495, 1920, 495, paint);
            } else if (name.equals("sand")) {
                ridge(canvas, paint, 0xffba886b, new float[]{0,710, 390,510, 850,640, 1250,450, 1680,590, 1920,560});
                ridge(canvas, paint, 0xff966850, new float[]{0,950, 520,720, 1060,850, 1590,620, 1920,720});
                ridge(canvas, paint, 0xff59443d, new float[]{0,1080, 700,970, 1230,860, 1920,900});
            }
            write(file, image);
        } finally { image.recycle(); }
        return file;
    }

    private static void ridge(Canvas canvas, Paint paint, int color, float[] points) {
        Path path = new Path(); path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
        path.lineTo(1920, 1080); path.lineTo(0, 1080); path.close();
        paint.setColor(color); canvas.drawPath(path, paint);
    }

    /** A bounded source copy is normalized once: EXIF orientation, 16:9 crop, at most UHD. */
    static File importImage(Context context, Uri uri) throws IOException {
        if (uri == null || !("content".equals(uri.getScheme()) || "file".equals(uri.getScheme())))
            throw new IOException("Unsupported image URI");
        File temp = File.createTempFile("wallpaper-", ".source", context.getCacheDir());
        Bitmap bitmap = null;
        try {
            try (InputStream input = context.getContentResolver().openInputStream(uri);
                 FileOutputStream output = new FileOutputStream(temp)) {
                if (input == null) throw new IOException("Image is unavailable");
                copy(input, output);
            }
            BitmapFactory.Options options = new BitmapFactory.Options(); options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(temp.getPath(), options);
            if (options.outWidth <= 0 || options.outHeight <= 0) throw new IOException("Not an image");
            options.inSampleSize = importSample(options.outWidth, options.outHeight);
            options.inJustDecodeBounds = false; options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            bitmap = BitmapFactory.decodeFile(temp.getPath(), options);
            if (bitmap == null) throw new IOException("Image could not be decoded");
            int exif = ExifInterface.ORIENTATION_NORMAL;
            // Some older Android releases decode PNG/WebP but cannot read their EXIF metadata.
            try { exif = new ExifInterface(temp.getPath()).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL); }
            catch (IOException ignored) { }
            Matrix orientation = orientation(exif);
            Bitmap upright = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), orientation, true);
            if (upright != bitmap) { bitmap.recycle(); bitmap = upright; }
            float scale = Math.min(1f, Math.min(bitmap.getWidth() / 3840f, bitmap.getHeight() / 2160f));
            int width = Math.max(1, Math.round(3840 * scale)), height = Math.max(1, Math.round(2160 * scale));
            Bitmap cropped = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            try {
                Canvas canvas = new Canvas(cropped);
                float cover = Math.max(width / (float) bitmap.getWidth(), height / (float) bitmap.getHeight());
                float w = bitmap.getWidth() * cover, h = bitmap.getHeight() * cover;
                canvas.drawBitmap(bitmap, null, new RectF((width - w) / 2, (height - h) / 2,
                        (width + w) / 2, (height + h) / 2), new Paint(Paint.FILTER_BITMAP_FLAG));
                File target = new File(directory(context), "import-" + UUID.randomUUID() + ".jpg");
                write(target, cropped); return target;
            } finally { cropped.recycle(); }
        } catch (RuntimeException failure) { throw new IOException("Could not import image", failure); }
        finally { if (bitmap != null) bitmap.recycle(); if (!temp.delete()) temp.deleteOnExit(); }
    }

    static void copy(InputStream input, FileOutputStream output) throws IOException {
        byte[] buffer = new byte[32768]; long total = 0; int count;
        while ((count = input.read(buffer)) != -1) {
            total += count;
            if (total > MAX_IMPORT_BYTES) throw new IOException("Image exceeds 32 MiB");
            output.write(buffer, 0, count);
        }
    }

    static int importSample(int width, int height) {
        int sample = 1;
        while (((width + (long) sample - 1) / sample) * ((height + (long) sample - 1) / sample) > WallpaperSize.MAX_PIXELS) sample *= 2;
        return sample;
    }

    static Matrix orientation(int exif) {
        Matrix matrix = new Matrix();
        switch (exif) {
            case 2: matrix.setScale(-1, 1); break;
            case 3: matrix.setRotate(180); break;
            case 4: matrix.setScale(1, -1); break;
            case 5: matrix.setRotate(90); matrix.postScale(-1, 1); break;
            case 6: matrix.setRotate(90); break;
            case 7: matrix.setRotate(270); matrix.postScale(-1, 1); break;
            case 8: matrix.setRotate(270); break;
            default: break;
        }
        return matrix;
    }

    static Bitmap thumbnail(File file, int width, int height) {
        if (file == null) return null;
        BitmapFactory.Options options = new BitmapFactory.Options(); options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), options);
        if (options.outWidth <= 0 || options.outHeight <= 0) return null;
        int sample = 1;
        while (options.outWidth / (sample * 2) >= width && options.outHeight / (sample * 2) >= height) sample *= 2;
        options.inSampleSize = Math.max(sample, importSample(options.outWidth, options.outHeight));
        options.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(file.getPath(), options);
    }

    private static void write(File file, Bitmap image) throws IOException {
        if (!file.getParentFile().isDirectory() && !file.getParentFile().mkdirs()) throw new IOException("Storage unavailable");
        AtomicFile atomic = new AtomicFile(file); FileOutputStream output = null;
        try {
            output = atomic.startWrite();
            if (!image.compress(Bitmap.CompressFormat.JPEG, 92, output)) throw new IOException("Image encoding failed");
            atomic.finishWrite(output);
        } catch (IOException | RuntimeException failure) { if (output != null) atomic.failWrite(output); throw failure; }
    }
}
