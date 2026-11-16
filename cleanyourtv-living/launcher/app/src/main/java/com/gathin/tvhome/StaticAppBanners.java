package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;

/** Theme-opted-in static covers, generated only while loading apps, never on focus changes. */
final class StaticAppBanners {
    static final int WIDTH = 480, HEIGHT = 270;
    final boolean enabled;
    private final Set<String> overrides = new HashSet<>();

    StaticAppBanners(JSONObject json) {
        enabled = json != null && Boolean.TRUE.equals(json.opt("static_banner_fallback"));
        JSONArray names = json == null ? null : json.optJSONArray("static_banner_overrides");
        if (enabled && names != null) for (int i = 0; i < names.length(); i++) {
            Object value = names.opt(i);
            if (value instanceof String) overrides.add((String) value);
        }
    }

    static StaticAppBanners load(Context context) {
        try {
            File dir = Config.dir(context);
            boolean ready = BootTheme.storageReady(dir,
                    android.os.Environment.MEDIA_MOUNTED.equals(android.os.Environment.getExternalStorageState()));
            File file = ready ? new File(dir, Config.FILE_NAME) : new File(context.getFilesDir(), Config.FILE_NAME);
            if (file != null && file.isFile() && file.length() <= 256 * 1024) {
                return new StaticAppBanners(new JSONObject(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8)));
            }
        } catch (Exception ignored) { }
        return new StaticAppBanners(null);
    }

    boolean replaceNative(String pkg) { return enabled && overrides.contains(pkg); }

    Drawable render(Context context, String pkg, String label, Drawable icon) {
        Bitmap bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean filmly = "com.netease.filmlytv".equals(pkg);
        boolean quark = "com.quark.yun.tv".equals(pkg);
        int[][] palette = {{0xff163a68, 0xff111b34}, {0xff4150a3, 0xff211d43},
                {0xff176b73, 0xff102c43}, {0xff704362, 0xff251e36}};
        int[] colors = palette[(pkg.hashCode() & 0x7fffffff) % palette.length];
        if (filmly) colors = new int[]{0xff67469c, 0xff161b3e};
        if (quark) colors = new int[]{0xff4168d8, 0xff252052};
        paint.setShader(new LinearGradient(0, 0, WIDTH, HEIGHT, colors, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, WIDTH, HEIGHT, paint);
        paint.setShader(null);
        paint.setColor(0x12ffffff);
        canvas.drawCircle(456, 20, 180, paint);
        paint.setColor(0x09ffffff);
        canvas.drawCircle(460, 20, 238, paint);

        TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        text.setColor(Color.WHITE);
        if (filmly || quark) {
            text.setTextSize(filmly ? 63 : 47);
            canvas.drawText(filmly ? "Filmly" : "夸克网盘", 34, 164, text);
            text.setTextSize(20);
            text.setColor(0xd9ffffff);
            canvas.drawText(filmly ? label : "TV", 37, 207, text);
            paint.setColor(0xf2ffffff);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3);
            if (filmly) {
                canvas.drawCircle(397, 101, 35, paint);
                paint.setStyle(Paint.Style.FILL);
                Path play = new Path();
                play.moveTo(389, 84); play.lineTo(389, 118); play.lineTo(415, 101); play.close();
                canvas.drawPath(play, paint);
            } else {
                Path cloud = new Path();
                cloud.moveTo(363, 113); cloud.cubicTo(339, 106, 345, 79, 365, 78);
                cloud.cubicTo(366, 48, 408, 44, 419, 71);
                cloud.cubicTo(448, 65, 458, 108, 432, 113);
                cloud.lineTo(363, 113); canvas.drawPath(cloud, paint);
                canvas.drawLine(398, 82, 398, 105, paint);
                canvas.drawLine(389, 97, 398, 106, paint);
                canvas.drawLine(407, 97, 398, 106, paint);
            }
        } else {
            if (icon != null) {
                Rect saved = new Rect(icon.getBounds());
                int checkpoint = canvas.save();
                Path clip = new Path();
                clip.addRoundRect(new RectF(34, 32, 112, 110), 16, 16, Path.Direction.CW);
                canvas.clipPath(clip);
                icon.setBounds(34, 32, 112, 110);
                icon.draw(canvas);
                icon.setBounds(saved);
                canvas.restoreToCount(checkpoint);
            }
            text.setTextSize(38);
            CharSequence title = TextUtils.ellipsize(label, text, WIDTH - 68, TextUtils.TruncateAt.END);
            canvas.drawText(title.toString(), 34, 195, text);
            paint.setColor(0x70ffffff);
            canvas.drawRoundRect(35, 219, 73, 223, 2, 2, paint);
        }
        return new BitmapDrawable(context.getResources(), bitmap);
    }
}
