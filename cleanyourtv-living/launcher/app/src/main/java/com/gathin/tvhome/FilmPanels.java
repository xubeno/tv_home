package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

/** Native editorial shelves and film details. Opening a player is explicitly separate from playback. */
final class FilmPanels {
    private final Activity activity;
    private final Runnable homeTab, focusFavorites;
    private final java.util.function.Consumer<FilmCatalog.Entry> openFilm;
    private final FrameLayout hero;
    private final CornerArtwork heroImage;
    private final TextView heroTitle, heroMeta, heroOverview, heroKind, source;
    private final LinearLayout movieShelf, tvShelf;
    final LinearLayout searchShelf;
    private FilmCatalog catalog = FilmCatalog.empty();
    private FilmCatalog.Entry featured;
    private View firstSearch;
    private boolean closed, refreshing, refreshFailed;
    private final LinearLayout home;
    private int catalogSerial;
    private String lastSearch = "";
    private static final int WHITE = 0xfff1f3f4, MUTED = 0xffa9afb9;

    FilmPanels(Activity activity, LinearLayout home, CornerArtwork artwork, Runnable homeTab,
            Runnable focusFavorites, java.util.function.Consumer<FilmCatalog.Entry> openFilm) {
        this.home = home; this.activity = activity; this.homeTab = homeTab; this.focusFavorites = focusFavorites; this.openFilm = openFilm;
        heroImage = artwork;
        hero = new FrameLayout(activity); hero.setTag("film:hero"); hero.setId(R.id.ts_film_hero); hero.setFocusableInTouchMode(true); hero.setClickable(true);
        home.addView(hero, new LinearLayout.LayoutParams(-1, dp(145)));
        LinearLayout copy = column(); copy.setPadding(0, dp(4), dp(14), dp(4));
        hero.addView(copy, new FrameLayout.LayoutParams(dp(440), -1));
        heroKind = label(activity.getString(R.string.ts_featured), 11, 0xffb3d5ff); copy.addView(heroKind);
        heroTitle = label(activity.getString(R.string.ts_featured), 27, WHITE); heroTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        heroTitle.setSingleLine(true); heroTitle.setEllipsize(TextUtils.TruncateAt.END); add(copy, heroTitle, 5);
        heroMeta = label("", 11, MUTED); heroMeta.setSingleLine(true); heroMeta.setEllipsize(TextUtils.TruncateAt.END); add(copy, heroMeta, 5);
        heroOverview = label(activity.getString(R.string.ts_catalog_loading), 12, 0xffd0d5de);
        heroOverview.setMaxLines(2); heroOverview.setEllipsize(TextUtils.TruncateAt.END); heroOverview.setLineSpacing(dp(2), 1); add(copy, heroOverview, 6);
        TextView action = label(activity.getString(R.string.ts_view_intro) + "  ›", 12, WHITE); add(copy, action, 8);
        hero.setOnFocusChangeListener((v, focused) -> {
            action.setTextColor(focused ? 0xffb3d5ff : WHITE);
            action.setPaintFlags(focused ? action.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG : action.getPaintFlags() & ~Paint.UNDERLINE_TEXT_FLAG);
        });
        hero.setOnClickListener(v -> { if (featured != null) detail(featured); });
        hero.setOnKeyListener((v, key, event) -> {
            if (key != KeyEvent.KEYCODE_DPAD_UP && key != KeyEvent.KEYCODE_DPAD_DOWN) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                if (key == KeyEvent.KEYCODE_DPAD_UP) homeTab.run(); else focusFavorites.run();
            }
            return true;
        });
        movieShelf = column(); movieShelf.setId(R.id.ts_movie_shelf);
        tvShelf = column(); tvShelf.setId(R.id.ts_tv_shelf);
        source = label("", 10, MUTED); source.setPadding(dp(4), dp(10), 0, dp(15));
        searchShelf = column(); searchShelf.setId(R.id.ts_film_search);
    }

    void appendRecommendations() {
        home.addView(movieShelf); home.addView(tvShelf); home.addView(source);
    }

    void setCatalog(FilmCatalog next) {
        if (closed) return; String oldFeatured = featured == null ? "" : featured.id; catalog = next; catalogSerial++;
        updateShelves();
        for (FilmCatalog.Entry entry : catalog.entries) if (entry.id.equals(oldFeatured)) { feature(entry); break; }
        updateSource();
    }

    String cachedAt() { return catalog.updated; }
    void refreshState(boolean running, boolean failed) {
        refreshing = running; refreshFailed = failed; updateSource();
    }
    private void updateSource() {
        String date = catalog.updated.length() >= 16 ? catalog.updated.substring(5, 16).replace('T', ' ')
                : catalog.updated.length() >= 10 ? catalog.updated.substring(5, 10) : "";
        String text = catalog.entries.isEmpty() ? activity.getString(refreshing ? R.string.ts_catalog_loading : R.string.ts_catalog_empty)
                : activity.getString(R.string.ts_catalog_source, date);
        if (!catalog.entries.isEmpty() && (refreshing || refreshFailed)) text += " · " + activity.getString(refreshing ? R.string.ts_catalog_refreshing : R.string.ts_catalog_cached);
        source.setText(text);
        if (catalog.entries.isEmpty()) heroOverview.setText(refreshing ? R.string.ts_catalog_loading : R.string.ts_catalog_empty);
    }
    String focusToken() {
        View focus = activity.getCurrentFocus();
        Object token = focus == null ? null : focus.getTag();
        return token instanceof String && (isWithin(focus, home) || isWithin(focus, searchShelf)) ? (String)token : null;
    }
    boolean restoreFocus(String token) {
        View view = home.getVisibility() == View.VISIBLE ? home.findViewWithTag(token) : null;
        if (view == null || !view.isShown()) view = searchShelf.findViewWithTag(token);
        return view != null && view.isShown() && view.requestFocus();
    }
    private boolean isWithin(View view, View ancestor) {
        while (view != null) {
            if (view == ancestor) return true;
            view = view.getParent() instanceof View ? (View)view.getParent() : null;
        }
        return false;
    }

    private void updateShelves() {
        List<FilmCatalog.Entry> movies = catalog.select("movie", "", ""), tv = catalog.select("tv", "", "");
        shelf(movieShelf, activity.getString(R.string.ts_movies), movies, false);
        shelf(tvShelf, activity.getString(R.string.ts_series), tv, false);
        FilmCatalog.Entry selected = !movies.isEmpty() ? movies.get(0) : !tv.isEmpty() ? tv.get(0) : null;
        if (selected != null) feature(selected);
        else {
            featured = null; heroImage.setImageDrawable(null); heroTitle.setText(R.string.ts_featured);
            heroMeta.setText(""); heroOverview.setText(R.string.ts_catalog_empty);
        }
    }

    void search(String query) {
        String key = catalogSerial + ":" + query;
        if (key.equals(lastSearch)) return;
        lastSearch = key;
        List<FilmCatalog.Entry> found = catalog.select("", "", query);
        firstSearch = shelf(searchShelf, activity.getString(query.trim().isEmpty() ? R.string.ts_explore_films : R.string.ts_film_results), found, true);
        searchShelf.setVisibility(found.isEmpty() ? View.GONE : View.VISIBLE);
    }
    boolean hasSearchResults() { return firstSearch != null; }
    boolean focusSearchResult() { return firstSearch != null && firstSearch.requestFocus(); }
    void focusStart() { hero.requestFocus(); }
    void focusMovies() {
        for (LinearLayout shelf : new LinearLayout[]{movieShelf, tvShelf}) {
            for (View view : shelf.getFocusables(View.FOCUS_DOWN)) {
                if (view.getTag() instanceof String && ((String)view.getTag()).startsWith("film:") && view.requestFocus()) return;
            }
        }
    }
    void close() { closed = true; }

    private View shelf(LinearLayout container, String title, List<FilmCatalog.Entry> entries, boolean compact) {
        container.removeAllViews();
        TextView heading = label(title, 14, WHITE); heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        heading.setPadding(dp(3), dp(5), 0, dp(5)); container.addView(heading, new LinearLayout.LayoutParams(-1, dp(29)));
        if (entries.isEmpty()) {
            TextView empty = label(activity.getString(R.string.ts_no_films), 12, MUTED); empty.setPadding(dp(3), dp(5), 0, dp(14));
            container.addView(empty); return null;
        }
        HorizontalScrollView scroll = horizontal(); LinearLayout row = new LinearLayout(activity);
        row.setClipChildren(false); row.setClipToPadding(false); row.setPadding(dp(5), dp(5), dp(8), dp(5)); scroll.addView(row);
        View first = null;
        for (FilmCatalog.Entry entry : entries) {
            LinearLayout card = column(); card.setTag("film:" + entry.id); card.setFocusable(true); card.setClickable(true);
            card.setContentDescription(entry.title + "，" + activity.getString(entry.kind.equals("tv") ? R.string.ts_series : R.string.ts_movies));
            LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(dp(compact ? 91 : 100), -2); cell.setMarginEnd(dp(15)); row.addView(card, cell);
            FrameLayout imageFrame = new FrameLayout(activity); imageFrame.setBackground(shape(0xff202a39, 6, 0)); imageFrame.setClipToOutline(true);
            card.addView(imageFrame, new LinearLayout.LayoutParams(-1, dp(compact ? 132 : 148)));
            ImageView poster = new ImageView(activity); poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (entry.poster != null) poster.setImageDrawable(TvStyleActivity.tileArtwork(entry.poster, activity.getResources()));
            imageFrame.addView(poster, new FrameLayout.LayoutParams(-1, -1));
            TextView name = label(entry.title, compact ? 11 : 12, WHITE); name.setSingleLine(true); name.setEllipsize(TextUtils.TruncateAt.END);
            name.setPadding(0, dp(8), 0, 0); card.addView(name, new LinearLayout.LayoutParams(-1, dp(28)));
            card.setOnFocusChangeListener((v, focused) -> {
                imageFrame.setForeground(focused ? shape(0, 6, WHITE) : null);
                if (focused && !compact) feature(entry);
            });
            card.setOnClickListener(v -> detail(entry));
            if (!compact && container == movieShelf) card.setOnKeyListener((v, key, event) -> {
                if (key != KeyEvent.KEYCODE_DPAD_UP) return false;
                if (event.getAction() == KeyEvent.ACTION_DOWN) focusFavorites.run();
                return true;
            });
            if (first == null) first = card;
        }
        container.addView(scroll, new LinearLayout.LayoutParams(-1, -2)); return first;
    }

    private void feature(FilmCatalog.Entry entry) {
        featured = entry;
        Drawable art = entry.hero != null ? entry.hero : entry.poster;
        heroImage.setImageDrawable(art == null ? null : TvStyleActivity.tileArtwork(art, activity.getResources()));
        heroTitle.setText(entry.title); heroMeta.setText(entry.subtitle);
        heroMeta.setVisibility(entry.subtitle.isEmpty() ? View.GONE : View.VISIBLE);
        heroKind.setText(activity.getString(entry.kind.equals("tv") ? R.string.ts_featured_series : R.string.ts_featured_movie));
        heroOverview.setText(entry.overview.isEmpty() ? entry.subtitle : entry.overview);
        hero.setContentDescription(entry.title + "，" + activity.getString(R.string.ts_view_intro));
    }

    private void detail(FilmCatalog.Entry entry) {
        LinearLayout panel = new LinearLayout(activity); panel.setPadding(dp(22), dp(16), dp(22), dp(12));
        ImageView poster = new ImageView(activity); poster.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (entry.poster != null) poster.setImageDrawable(TvStyleActivity.tileArtwork(entry.poster, activity.getResources()));
        panel.addView(poster, new LinearLayout.LayoutParams(dp(135), dp(202)));
        ScrollView scroll = new ScrollView(activity); LinearLayout content = column(); content.setPadding(dp(24), 0, 0, 0); scroll.addView(content);
        TextView title = label(entry.title, 24, WHITE); content.addView(title);
        TextView info = label(entry.subtitle, 12, MUTED); add(content, info, 12);
        TextView tags = label(String.join("  /  ", entry.genres) + "  ·  " + entry.platform.label, 12, 0xffb3d5ff); add(content, tags, 9);
        TextView summary = label(entry.overview.isEmpty() ? activity.getString(R.string.ts_no_overview) : entry.overview, 14, WHITE); summary.setLineSpacing(dp(4), 1); add(content, summary, 18);
        TextView note = label(activity.getString(R.string.ts_player_hint), 11, MUTED); add(content, note, 18);
        panel.addView(scroll, new LinearLayout.LayoutParams(dp(430), dp(255)));
        AlertDialog dialog = new AlertDialog.Builder(activity).setView(panel)
                .setPositiveButton(entry.platform.label + " · " + activity.getString(R.string.ts_open_player), (d, which) -> openFilm.accept(entry))
                .setNegativeButton(android.R.string.cancel, null).create();
        dialog.show(); dialog.getWindow().setLayout(dp(665), ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private void add(LinearLayout parent, View child, int margin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.topMargin = dp(margin); parent.addView(child, params);
    }
    private HorizontalScrollView horizontal() {
        HorizontalScrollView view = new HorizontalScrollView(activity); view.setHorizontalScrollBarEnabled(false);
        view.setClipChildren(false); view.setClipToPadding(false); return view;
    }
    private LinearLayout column() { LinearLayout view = new LinearLayout(activity); view.setOrientation(LinearLayout.VERTICAL); view.setClipChildren(false); return view; }
    private TextView label(String text, int size, int color) {
        TextView view = new TextView(activity); view.setText(text); view.setTextSize(size); view.setTextColor(color); view.setIncludeFontPadding(false); return view;
    }
    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); if (stroke != 0) d.setStroke(dp(2), stroke); return d;
    }
    private int dp(float value) { return Math.round(value * activity.getResources().getDisplayMetrics().density); }

    /** Alpha masks reveal the actual wallpaper at the left and bottom, without painting a fake backdrop. */
    static final class CornerArtwork extends ImageView {
        private final Paint mask = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix crop = new Matrix();
        private Shader left, bottom, top;

        CornerArtwork(Context context) {
            super(context); setScaleType(ScaleType.MATRIX);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        }

        @Override public void setImageDrawable(Drawable drawable) {
            super.setImageDrawable(drawable); updateCrop();
        }

        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (w > 0 && h > 0) {
                left = new LinearGradient(0, 0, w * .36f, 0, Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP);
                bottom = new LinearGradient(0, h * .30f, 0, h, Color.BLACK, Color.TRANSPARENT, Shader.TileMode.CLAMP);
                // Bright artwork must not reduce contrast behind the clock and settings icons.
                top = new LinearGradient(0, 0, 0, h * .32f,
                        new int[]{0x30ffffff, 0x50ffffff, Color.BLACK}, new float[]{0, .55f, 1}, Shader.TileMode.CLAMP);
            }
            updateCrop();
        }

        private void updateCrop() {
            Drawable art = getDrawable();
            if (crop == null || art == null || getWidth() <= 0 || getHeight() <= 0) return;
            int w = art.getIntrinsicWidth(), h = art.getIntrinsicHeight();
            if (w <= 0 || h <= 0) return;
            float scale = Math.max(getWidth() / (float)w, getHeight() / (float)h) * (w > h ? 1.15f : 1f);
            crop.setScale(scale, scale);
            crop.postTranslate((getWidth() - w * scale) * .62f, (getHeight() - h * scale) * .20f);
            setImageMatrix(crop);
        }

        @Override protected void onDraw(Canvas canvas) {
            if (getDrawable() == null || left == null || bottom == null) return;
            int layer = canvas.saveLayer(0, 0, getWidth(), getHeight(), null);
            super.onDraw(canvas);
            mask.setShader(left); canvas.drawRect(0, 0, getWidth(), getHeight(), mask);
            mask.setShader(bottom); canvas.drawRect(0, 0, getWidth(), getHeight(), mask);
            mask.setShader(top); canvas.drawRect(0, 0, getWidth(), getHeight(), mask);
            mask.setShader(null); canvas.restoreToCount(layer);
        }
    }
}
