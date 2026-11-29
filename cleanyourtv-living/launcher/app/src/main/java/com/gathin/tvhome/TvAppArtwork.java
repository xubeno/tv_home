package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

/** Artwork for the TV-style shelves. Rasterised once during discovery, never on focus. */
final class TvAppArtwork {
    private static final int WIDTH = 480, HEIGHT = 270;

    private TvAppArtwork() { }

    static Drawable create(Context context, String pkg, Drawable banner, Drawable icon) {
        int background = adaptedBackground(pkg);
        if (background != 0) return adapted(context, pkg, icon, background);
        if (banner != null && AppAdapter.isBannerShaped(banner.getIntrinsicWidth(), banner.getIntrinsicHeight()))
            return banner;
        // Some apps put a square icon in android:banner. Keep that artwork square, too.
        Drawable mark = banner != null ? banner : icon;
        Bitmap bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        int tint = tint(mark);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new LinearGradient(0, 0, WIDTH, HEIGHT,
                blend(tint, 0xff202731, .38f), blend(tint, 0xff151a23, .16f), Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, WIDTH, HEIGHT, paint);
        if (mark != null) {
            // A large, centred original icon; its name already appears beneath the card.
            drawFitted(mark, canvas, new Rect(84, 48, 396, 222));
        }
        return new BitmapDrawable(context.getResources(), bitmap);
    }

    // Explicit scope: these eight entries have no suitable TV artwork on the local device.
    // Every other application's native banner passes through unchanged, including its wordmark.
    private static int adaptedBackground(String pkg) {
        if (pkg == null) return 0;
        switch (pkg) {
            case "com.xiaomi.mitv.tvmanager": return 0xff2e9e49;
            case "com.quark.yun.tv":
            case "com.xiaomi.voicecontrol": return Color.WHITE;
            case "com.xiaomi.mitv.calendar": return 0xff397fec;
            case "com.duokan.videodaily": return 0xffe60920;
            case "com.xiaomi.tweather": return 0xff299ef3;
            case "com.xiaomi.mitv.smartshare": return 0xff33aa4a;
            case "com.mitv.gallery": return 0xff8560ed;
            default: return 0;
        }
    }

    private static Drawable adapted(Context context, String pkg, Drawable icon, int background) {
        Bitmap bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(background);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.WHITE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        switch (pkg) {
            case "com.xiaomi.mitv.tvmanager": {
                Path shield = new Path();
                shield.moveTo(240, 47); shield.lineTo(320, 76);
                shield.cubicTo(318, 149, 294, 194, 240, 224);
                shield.cubicTo(186, 194, 162, 149, 160, 76); shield.close();
                canvas.drawPath(shield, paint);
                paint.setColor(background);
                canvas.drawPath(polygon(250, 77, 210, 143, 239, 143, 222, 194,
                        273, 122, 244, 122), paint);
                break;
            }
            case "com.quark.yun.tv":
            case "com.xiaomi.voicecontrol":
                // Keep the installed app's authentic multicolour mark. Its white backplate
                // merges into the white card, so no phone-shaped tile is nested inside it.
                if (icon != null) drawFitted(icon, canvas, new Rect(120, 15, 360, 255));
                break;
            case "com.xiaomi.mitv.calendar": {
                canvas.drawRoundRect(155, 64, 325, 218, 19, 19, paint);
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(12);
                canvas.drawLine(190, 49, 190, 81, paint);
                canvas.drawLine(290, 49, 290, 81, paint);
                paint.setStyle(Paint.Style.FILL); paint.setColor(background);
                canvas.drawRect(155, 105, 325, 112, paint);
                paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                paint.setTextSize(75); paint.setTextAlign(Paint.Align.CENTER);
                // This is an application emblem, matching its static calendar icon, not a live date.
                canvas.drawText("26", 240, 192, paint);
                break;
            }
            case "com.duokan.videodaily": {
                canvas.drawRoundRect(137, 62, 343, 208, 22, 22, paint);
                paint.setColor(background);
                canvas.drawPath(polygon(168, 98, 168, 174, 220, 136), paint);
                canvas.drawRoundRect(244, 101, 311, 115, 7, 7, paint);
                canvas.drawRoundRect(244, 130, 311, 144, 7, 7, paint);
                canvas.drawRoundRect(244, 159, 286, 173, 7, 7, paint);
                break;
            }
            case "com.xiaomi.tweather": {
                paint.setColor(0xffffd43b); canvas.drawCircle(298, 88, 35, paint);
                paint.setColor(Color.WHITE);
                canvas.drawCircle(189, 162, 32, paint);
                canvas.drawCircle(224, 137, 45, paint);
                canvas.drawCircle(264, 164, 31, paint);
                canvas.drawRoundRect(180, 151, 280, 195, 22, 22, paint);
                break;
            }
            case "com.xiaomi.mitv.smartshare": {
                canvas.drawRoundRect(146, 63, 313, 174, 17, 17, paint);
                // Open a clean notch for the cast waves, maintaining the same solid mark weight.
                paint.setColor(background); canvas.drawCircle(317, 205, 88, paint);
                paint.setColor(Color.WHITE); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(15);
                canvas.drawArc(239, 127, 395, 283, 180, 90, false, paint);
                canvas.drawArc(267, 155, 367, 255, 180, 90, false, paint);
                paint.setStyle(Paint.Style.FILL); canvas.drawCircle(317, 205, 10, paint);
                break;
            }
            case "com.mitv.gallery": {
                canvas.drawCircle(193, 83, 24, paint);
                paint.setColor(0xffd8cefc);
                Path rear = new Path(); rear.moveTo(137, 193); rear.lineTo(190, 135);
                rear.quadTo(198, 126, 207, 135); rear.lineTo(257, 193); rear.close();
                canvas.drawPath(rear, paint);
                paint.setColor(Color.WHITE);
                Path front = new Path(); front.moveTo(199, 198); front.lineTo(263, 119);
                front.quadTo(273, 107, 283, 119); front.lineTo(343, 190);
                front.quadTo(349, 200, 334, 202); front.lineTo(207, 202); front.close();
                canvas.drawPath(front, paint);
                break;
            }
        }
        return new BitmapDrawable(context.getResources(), bitmap);
    }

    private static Path polygon(float... points) {
        Path path = new Path(); path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
        path.close(); return path;
    }

    private static void drawFitted(Drawable drawable, Canvas canvas, Rect box) {
        int width = drawable.getIntrinsicWidth(), height = drawable.getIntrinsicHeight();
        if (width <= 0 || height <= 0) width = height = 1;
        float scale = Math.min((float) box.width() / width, (float) box.height() / height);
        int w = Math.max(1, Math.round(width * scale)), h = Math.max(1, Math.round(height * scale));
        Rect original = new Rect(drawable.getBounds());
        try {
            int left = box.centerX() - w / 2, top = box.centerY() - h / 2;
            drawable.setBounds(left, top, left + w, top + h);
            drawable.draw(canvas);
        } finally { drawable.setBounds(original); }
    }

    private static int tint(Drawable icon) {
        if (icon == null) return 0xff40516b;
        Bitmap sample = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888);
        try {
            drawFitted(icon, new Canvas(sample), new Rect(0, 0, 24, 24));
            float red = 0, green = 0, blue = 0, total = 0;
            for (int y = 0; y < 24; y++) for (int x = 0; x < 24; x++) {
                int color = sample.getPixel(x, y);
                int max = Math.max(Color.red(color), Math.max(Color.green(color), Color.blue(color)));
                int min = Math.min(Color.red(color), Math.min(Color.green(color), Color.blue(color)));
                // Ignore transparent padding, white icon backplates and black lettering.
                float weight = Color.alpha(color) / 255f * (max - min) / 255f;
                red += Color.red(color) * weight; green += Color.green(color) * weight;
                blue += Color.blue(color) * weight; total += weight;
            }
            return total < 1 ? 0xff40516b : Color.rgb(Math.round(red / total), Math.round(green / total), Math.round(blue / total));
        } finally { sample.recycle(); }
    }

    private static int blend(int tint, int base, float amount) {
        return Color.rgb(Math.round(Color.red(tint) * amount + Color.red(base) * (1 - amount)),
                Math.round(Color.green(tint) * amount + Color.green(base) * (1 - amount)),
                Math.round(Color.blue(tint) * amount + Color.blue(base) * (1 - amount)));
    }
}
