package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Original code-drawn TV overlays; no app artwork or channel-logo downloads. */
final class LiveTvUi {
    static final int WHITE = 0xfff1f3f4, MUTED = 0xffbac3ce, INK = 0xff11151d, ACCENT = 0xff70c5f2;
    private LiveTvUi() { }
    static int dp(Context c, float value) { return Math.round(value * c.getResources().getDisplayMetrics().density); }
    static GradientDrawable surface(Context c, int color, int stroke, int radius) {
        GradientDrawable result = new GradientDrawable(); result.setColor(color); result.setCornerRadius(dp(c, radius));
        if (stroke != 0) result.setStroke(dp(c, 1.5f), stroke);
        return result;
    }
    static TextView pill(Context c, String label, Runnable action) {
        TextView view = new TextView(c); view.setText(label); view.setTextSize(13);
        view.setGravity(Gravity.CENTER); view.setSingleLine(true); view.setPadding(dp(c, 16), 0, dp(c, 16), 0);
        view.setFocusableInTouchMode(true); view.setClickable(true);
        view.setOnClickListener(v -> action.run());
        view.setOnFocusChangeListener((v, focus) -> {
            view.setTextColor(focus ? INK : WHITE); view.setBackground(surface(c, focus ? WHITE : 0xff303b4c, 0, 20));
        });
        view.setTextColor(WHITE); view.setBackground(surface(c, 0xff303b4c, 0, 20)); return view;
    }
    static final class Shade extends View {
        Shade(Context c, boolean top) {
            super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            setBackground(new GradientDrawable(top ? GradientDrawable.Orientation.TOP_BOTTOM : GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0xc410151d, 0x0010151d}));
        }
    }
    static final class MenuBackground extends Drawable {
        private final Paint paint = new Paint();
        @Override protected void onBoundsChange(Rect r) {
            paint.setShader(new LinearGradient(r.left, 0, r.right, 0,
                    new int[]{0xe810151d, 0xdb10151d, 0xaa10151d, 0x0010151d},
                    new float[]{0, .62f, .85f, 1}, Shader.TileMode.CLAMP));
        }
        @Override public void draw(Canvas canvas) { canvas.drawRect(getBounds(), paint); }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }
    static final class ChannelRow extends LinearLayout {
        private final TextView number, name;
        private final PlayingBars playing;
        ChannelRow(Context c) {
            super(c); setGravity(Gravity.CENTER_VERTICAL); setPadding(dp(c, 11), 0, dp(c, 10), 0);
            setId(View.generateViewId()); setFocusableInTouchMode(true); setClickable(true);
            number = label(c, 14); addView(number, new LayoutParams(dp(c, 33), -1));
            name = label(c, 17); name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            addView(name, new LayoutParams(0, -1, 1));
            playing = new PlayingBars(c); addView(playing, new LayoutParams(dp(c, 16), -1));
            setOnFocusChangeListener((v, focus) -> paint());
        }
        void bind(int index, String title, boolean current) {
            number.setText(String.format(java.util.Locale.ROOT, "%02d", index)); name.setText(title);
            setSelected(current); playing.setVisibility(current ? View.VISIBLE : View.INVISIBLE); paint();
        }
        private void paint() {
            boolean focus = hasFocus();
            setBackground(focus ? surface(getContext(), WHITE, 0, 8) : null);
            number.setTextColor(focus ? 0xff536172 : MUTED); name.setTextColor(focus ? INK : WHITE);
            playing.color = focus ? 0xff3e95cf : ACCENT; playing.invalidate();
        }
        private static TextView label(Context c, int size) {
            TextView text = new TextView(c); text.setTextSize(size); text.setGravity(Gravity.CENTER_VERTICAL); text.setIncludeFontPadding(false);
            text.setSingleLine(true); text.setEllipsize(android.text.TextUtils.TruncateAt.END); return text;
        }
    }
    private static final class PlayingBars extends View {
        int color = ACCENT;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        PlayingBars(Context c) { super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        @Override protected void onDraw(Canvas canvas) {
            paint.setColor(color); float bottom = getHeight() / 2f + dp(getContext(), 6);
            for (int i = 0; i < 3; i++) {
                float left = dp(getContext(), i * 5), height = dp(getContext(), 5 + i * 4);
                canvas.drawRoundRect(left, bottom - height, left + dp(getContext(), 3), bottom, dp(getContext(), 1), dp(getContext(), 1), paint);
            }
        }
    }
}
