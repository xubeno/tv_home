package com.gathin.tvhome;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** A local, staged wallpaper editor: browsing and dimming never alter Home until Apply. */
public final class WallpaperActivity extends Activity {
    private static final int PICK_IMAGE = 41;
    private static final int TEXT = 0xfff3f6fa, MUTED = 0xffa7b0be, FOCUS = 0xffb7d9ff;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final List<Option> options = new ArrayList<>();
    private final List<View> tiles = new ArrayList<>();
    private final List<ImageView> checks = new ArrayList<>();
    private ImageView preview;
    private View shade;
    private TextView selectedName, dimLabel, status;
    private Button apply, importButton;
    private LinearLayout grid;
    private SeekBar dimBar;
    private String selected;
    private int dim, generation;
    private boolean ready, importing;
    private File theme;

    private static final class Option {
        final String choice, label; final File file;
        Option(String choice, String label, File file) { this.choice = choice; this.label = label; this.file = file; }
    }

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(LauncherLocale.wrap(base)); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Config config = Config.load(this);
        SharedPreferences prefs = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        selected = state != null ? state.getString("choice") : prefs.getString(Config.WALLPAPER_CHOICE_KEY, null);
        dim = state != null ? state.getInt("dim", config.wallpaperDim) : config.wallpaperDim;
        File dir = Config.dir(this);
        theme = BootTheme.wallpaper(this, dir == null ? null : new File(dir, Config.WALLPAPER_NAME),
                dir != null && dir.isDirectory(), true);
        build(config);
        worker.execute(() -> {
            List<Option> loaded = new ArrayList<>();
            int[] labels = {R.string.wp_mist, R.string.wp_coast, R.string.wp_sand, R.string.wp_red};
            try {
                for (int i = 0; i < StaticWallpapers.PRESETS.length; i++) {
                    File file = StaticWallpapers.preset(this, StaticWallpapers.PRESETS[i]);
                    loaded.add(new Option(StaticWallpapers.PREFIX + file.getName(), getString(labels[i]), file));
                }
                loaded.add(new Option(null, getString(R.string.wallpaper_theme_default), theme));
                if (dir != null) for (File file : WallpaperRotation.images(new File(dir, "wallpapers")))
                    loaded.add(new Option(file.getName(), file.getName(), file));
                for (File file : WallpaperRotation.images(StaticWallpapers.directory(this)))
                    if (file.getName().startsWith("import-")) loaded.add(new Option(StaticWallpapers.PREFIX + file.getName(),
                            getString(R.string.wp_imported) + " " + (loaded.size() - 4), file));
                File nativeChoice=StaticWallpapers.resolve(this,selected);
                if(nativeChoice!=null){
                    boolean known=false;for(Option option:loaded)known|=java.util.Objects.equals(selected,option.choice);
                    if(!known)loaded.add(new Option(selected,StaticWallpapers.label(this,nativeChoice),nativeChoice));
                }
                // Retain an existing single-file theme pick too.
                if (theme != null) loaded.add(new Option(theme.getName(), getString(R.string.wp_current_theme), theme));
                loaded.add(new Option("none", getString(R.string.wallpaper_none), null));
                List<Bitmap> thumbs = new ArrayList<>();
                int thumbWidth = Math.max(320, getResources().getDisplayMetrics().widthPixels / 5);
                for (int i = 0; i < 4; i++) thumbs.add(StaticWallpapers.thumbnail(loaded.get(i).file, thumbWidth, thumbWidth * 9 / 16));
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    options.addAll(loaded); populate(thumbs); ready = true;
                    importButton.setEnabled(true); showPreview();
                });
            } catch (Exception | OutOfMemoryError error) { runOnUiThread(() -> fail(R.string.wp_load_error)); }
        });
    }

    private void build(Config config) {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(0xff101318);
        LinearLayout root = column(); root.setPadding(dp(40), dp(16), dp(40), dp(12)); scroll.addView(root); setContentView(scroll);
        LinearLayout header = row(); header.setGravity(Gravity.CENTER_VERTICAL);
        Button back = button(getString(R.string.wp_back), 0);
        back.setId(R.id.wpBack); back.setNextFocusDownId(R.id.wpMist); back.setNextFocusRightId(R.id.wpMist);
        iconText(back, R.drawable.wp_ic_arrow_left, getString(R.string.wp_back), 16);
        back.setTextSize(13); back.setPadding(0, 0, dp(10), 0); back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(-2, dp(22)));
        TextView location = text(getString(R.string.wp_location), 13, MUTED);
        location.setPadding(dp(20), 0, 0, 0); header.addView(location, new LinearLayout.LayoutParams(0, -2, 1));
        header.addView(text(android.text.format.DateFormat.format("HH:mm", new java.util.Date()).toString(), 13, MUTED));
        root.addView(header, new LinearLayout.LayoutParams(-1, dp(22)));
        LinearLayout heading = row(); heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(text(getString(R.string.wp_title), 26, TEXT));
        TextView subtitle = text(getString(R.string.wp_subtitle), 14, MUTED); subtitle.setPadding(dp(18), 0, 0, 0); heading.addView(subtitle);
        root.addView(heading, margin(-1, -2, 10));
        LinearLayout body = row(); root.addView(body, margin(-1, -2, 14));
        LinearLayout left = column(); LinearLayout.LayoutParams leftParams = new LinearLayout.LayoutParams(0, -2, 1.6f);
        leftParams.setMarginEnd(dp(28)); body.addView(left, leftParams);
        FrameLayout screen = new FrameLayout(this); screen.setBackground(round(0xff263746, 10, 0)); screen.setClipToOutline(true);
        left.addView(screen, new LinearLayout.LayoutParams(-1, dp(256)));
        preview = new ImageView(this); preview.setId(R.id.wpPreview); preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        screen.addView(preview, new FrameLayout.LayoutParams(-1, -1));
        shade = new View(this); shade.setBackgroundColor(Color.BLACK); shade.setAlpha(dim / 100f);
        screen.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        TextView clock = text(android.text.format.DateFormat.format("HH:mm", new java.util.Date()).toString(), 38, TEXT);
        clock.setShadowLayer(dp(4), 0, dp(1), 0x88000000);
        FrameLayout.LayoutParams clockLp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        clockLp.setMargins(dp(20), dp(18), 0, 0); screen.addView(clock, clockLp);
        TextView settings = text(getString(R.string.launcher_settings), 11, TEXT); settings.setPadding(dp(12), dp(6), dp(12), dp(6));
        iconText(settings, R.drawable.wp_ic_house, getString(R.string.launcher_settings), 12);
        settings.setBackground(round(0xcc172433, 18, 0));
        FrameLayout.LayoutParams settingsLp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        settingsLp.setMargins(0, dp(22), dp(18), 0); screen.addView(settings, settingsLp);
        LinearLayout dock = row(); dock.setPadding(dp(8), dp(8), dp(8), dp(8)); dock.setBackground(round(0x9914222e, 10, 0));
        FrameLayout.LayoutParams dockLp = new FrameLayout.LayoutParams(-1, dp(66), Gravity.BOTTOM);
        dockLp.setMargins(dp(20), 0, dp(20), dp(25)); screen.addView(dock, dockLp);
        int shown = 0;
        StaticAppBanners style = StaticAppBanners.load(this);
        for (String pkg : config.dockApps) {
            if (shown++ == 5) break;
            ImageView banner = new ImageView(this); banner.setScaleType(ImageView.ScaleType.FIT_CENTER);
            banner.setBackground(round(0xff253647, 6, 0));
            try {
                android.graphics.drawable.Drawable artwork = getPackageManager().getApplicationBanner(pkg);
                if (style.enabled && (artwork == null || style.replaceNative(pkg)))
                    artwork = style.render(this, pkg, getPackageManager().getApplicationLabel(
                            getPackageManager().getApplicationInfo(pkg, 0)).toString(), getPackageManager().getApplicationIcon(pkg));
                banner.setImageDrawable(artwork);
            } catch (Exception ignored) { }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1); lp.setMargins(dp(3), 0, dp(3), 0); dock.addView(banner, lp);
        }
        LinearLayout caption = row();
        TextView previewLabel = text("", 12, MUTED);
        iconText(previewLabel, R.drawable.wp_ic_monitor, getString(R.string.wp_preview), 14);
        caption.addView(previewLabel, new LinearLayout.LayoutParams(0, -2, 1));
        selectedName = text("", 13, MUTED); caption.addView(selectedName); left.addView(caption, margin(-1, -2, 10));
        LinearLayout dimHeading = row();
        dimHeading.addView(text(getString(R.string.wp_dim_label), 15, TEXT), new LinearLayout.LayoutParams(0, -2, 1));
        dimLabel = text("", 15, FOCUS); dimHeading.addView(dimLabel);
        left.addView(dimHeading, margin(-1, -2, 22));
        dimBar = new SeekBar(this); dimBar.setId(R.id.wpDim); dimBar.setMax(90); dimBar.setKeyProgressIncrement(5);
        dimBar.setNextFocusUpId(R.id.wpMist); dimBar.setNextFocusDownId(R.id.wpApply);
        dimBar.setProgress(dim); dimBar.setProgressTintList(android.content.res.ColorStateList.valueOf(FOCUS));
        dimBar.setThumbTintList(android.content.res.ColorStateList.valueOf(FOCUS));
        dimBar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff373e48));
        left.addView(dimBar, margin(-1, dp(36), 4));
        dimBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                dim = progress; shade.setAlpha(dim / 100f); updateDim();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        }); updateDim();
        LinearLayout dimNotes = row();
        dimNotes.addView(text(getString(R.string.wp_original_brightness), 11, MUTED), new LinearLayout.LayoutParams(0, -2, 1));
        dimNotes.addView(text(getString(R.string.wp_darker), 11, MUTED)); left.addView(dimNotes);
        LinearLayout right = column(); body.addView(right, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout optionHeading = row(); optionHeading.setGravity(Gravity.CENTER_VERTICAL);
        optionHeading.addView(text(getString(R.string.wp_select), 16, TEXT), new LinearLayout.LayoutParams(0, -2, 1));
        Button more = button(getString(R.string.wp_static), 0); more.setId(R.id.wpMore);
        more.setTextColor(MUTED); more.setTextSize(12); more.setContentDescription(getString(R.string.wp_static));
        more.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.wp_ic_chevron, 0);
        more.setCompoundDrawablePadding(dp(5)); more.setPadding(dp(6), 0, 0, 0);
        optionHeading.addView(more, new LinearLayout.LayoutParams(-2, dp(26)));
        more.setOnClickListener(null); more.setClickable(false); more.setFocusable(false);
        right.addView(optionHeading);
        grid = column(); right.addView(grid, margin(-1, -2, 10));
        importButton = button(getString(R.string.wp_import), 1); importButton.setId(R.id.wpImport); importButton.setEnabled(false);
        importButton.setNextFocusUpId(R.id.wpSand); importButton.setNextFocusDownId(R.id.wpApply); importButton.setNextFocusLeftId(R.id.wpDim);
        iconText(importButton, R.drawable.wp_ic_image_plus, getString(R.string.wp_import), 17);
        right.addView(importButton, margin(-1, dp(44), 16)); importButton.setOnClickListener(v -> pickImage());
        apply = button(getString(R.string.wp_apply), 2); apply.setId(R.id.wpApply); apply.setEnabled(false);
        apply.setNextFocusUpId(R.id.wpImport); apply.setNextFocusLeftId(R.id.wpDim); apply.setNextFocusDownId(R.id.wpApply);
        right.addView(apply, margin(-1, dp(44), 12)); apply.setOnClickListener(v -> apply());
        status = text(getString(R.string.wp_loading), 12, MUTED); status.setGravity(Gravity.CENTER);
        right.addView(status, margin(-1, -2, 8));
        root.addView(text(getString(R.string.wp_remote_hint), 12, MUTED), margin(-1, -2, 10));
    }

    private void populate(List<Bitmap> thumbs) {
        for (int row = 0; row < 2; row++) {
            LinearLayout line = row(); grid.addView(line, margin(-1, -2, row == 0 ? 0 : 12));
            for (int col = 0; col < 2; col++) {
                int index = row * 2 + col; Option option = options.get(index);
                LinearLayout tile = column(); tile.setId(new int[]{R.id.wpMist, R.id.wpCoast, R.id.wpSand, R.id.wpRed}[index]);
                tile.setNextFocusUpId(new int[]{R.id.wpBack, R.id.wpBack, R.id.wpMist, R.id.wpCoast}[index]);
                tile.setNextFocusDownId(new int[]{R.id.wpSand, R.id.wpRed, R.id.wpImport, R.id.wpImport}[index]);
                tile.setNextFocusLeftId(new int[]{R.id.wpDim, R.id.wpMist, R.id.wpDim, R.id.wpSand}[index]);
                tile.setNextFocusRightId(new int[]{R.id.wpCoast, R.id.wpCoast, R.id.wpRed, R.id.wpRed}[index]);
                tile.setFocusable(true); tile.setClickable(true);
                FrameLayout thumb = new FrameLayout(this); thumb.setPadding(dp(4), dp(4), dp(4), dp(4));
                thumb.setDuplicateParentStateEnabled(true); thumb.setBackground(thumbnailBackground());
                tile.addView(thumb, new LinearLayout.LayoutParams(-1, dp(80)));
                ImageView image = new ImageView(this); image.setScaleType(ImageView.ScaleType.CENTER_CROP); image.setImageBitmap(thumbs.get(index));
                image.setBackground(round(Color.TRANSPARENT, 8, 0)); image.setClipToOutline(true);
                thumb.addView(image, new FrameLayout.LayoutParams(-1, -1));
                ImageView check = new ImageView(this); check.setImageResource(R.drawable.wp_ic_check);
                check.setPadding(dp(3), dp(3), dp(3), dp(3)); check.setBackground(round(0xff16283d, 20, 0));
                check.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); check.setVisibility(View.GONE);
                FrameLayout.LayoutParams checkLp = new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.TOP | Gravity.END);
                checkLp.setMargins(0, dp(7), dp(7), 0); thumb.addView(check, checkLp); checks.add(check);
                TextView label = text(option.label, 13, TEXT); label.setPadding(dp(4), dp(6), 0, 0); tile.addView(label);
                tile.setContentDescription(option.label); tile.setOnClickListener(v -> { selected = option.choice; showPreview(); });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1); if (col == 0) lp.setMarginEnd(dp(14));
                line.addView(tile, lp); tiles.add(tile);
            }
        }
    }

    private void showPreview() {
        if (!ready) return;
        Option option = current();
        selected = option.choice;
        selectedName.setText(option.label); status.setText(getString(R.string.wp_selected, option.label));
        for (int i = 0; i < tiles.size(); i++) {
            boolean chosen = java.util.Objects.equals(selected, options.get(i).choice);
            tiles.get(i).setSelected(chosen); checks.get(i).setVisibility(chosen ? View.VISIBLE : View.GONE);
        }
        int ticket = ++generation; apply.setEnabled(false);
        worker.execute(() -> {
            Bitmap bitmap = null;
            int width = Math.max(1080, getResources().getDisplayMetrics().widthPixels * 3 / 5);
            try { bitmap = StaticWallpapers.thumbnail(option.file, width, width * 9 / 16); } catch (RuntimeException | OutOfMemoryError ignored) { }
            Bitmap decoded = bitmap;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || ticket != generation) return;
                preview.setImageBitmap(decoded); apply.setEnabled(option.file == null || decoded != null);
                apply.setAlpha(apply.isEnabled() ? 1f : 0.45f);
                if (option.file != null && decoded == null) status.setText(R.string.wp_load_error);
            });
        });
    }

    private Option current() {
        for (Option option : options) if (java.util.Objects.equals(option.choice, selected)) return option;
        return new Option(null, getString(R.string.wallpaper_theme_default), theme);
    }

    /** Browse the app-owned static-wallpapers folder, without media-library permissions. */
    private void pickImage() {
        if (importing) return;
        startActivityForResult(new Intent(this,WallpaperImagesActivity.class)
                .putExtra(XiaomiWallpapers.EXTRA_CHOICE,selected),PICK_IMAGE);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK_IMAGE || result != RESULT_OK || data == null) return;
        String localChoice=data.getStringExtra(XiaomiWallpapers.EXTRA_CHOICE);
        if(localChoice!=null){
            File local=StaticWallpapers.resolve(this,localChoice);
            if(local==null){fail(R.string.wp_load_error);return;}
            String label=data.getStringExtra(XiaomiWallpapers.EXTRA_LABEL);
            selected=localChoice;options.add(new Option(localChoice,label==null?getString(R.string.wg_collection):label,local));showPreview();return;
        }
        if(data.getData()==null)return;
        ++generation; importing = true; apply.setEnabled(false); importButton.setEnabled(false); status.setText(R.string.wp_importing);
        android.net.Uri uri = data.getData();
        worker.execute(() -> {
            try {
                File file = StaticWallpapers.importImage(this, uri);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    importing = false; importButton.setEnabled(true);
                    selected = StaticWallpapers.PREFIX + file.getName();
                    options.add(new Option(selected, getString(R.string.wp_imported), file)); showPreview();
                });
            } catch (Exception | OutOfMemoryError error) { runOnUiThread(() -> {
                importing = false; if (isFinishing() || isDestroyed()) return;
                importButton.setEnabled(true); showPreview(); fail(R.string.wp_import_error);
            }); }
        });
    }

    private void apply() {
        if (!ready || importing) return;
        if (!StaticWallpapers.apply(this, selected, dim)) { fail(R.string.wp_save_error); return; }
        Toast.makeText(this, R.string.wallpaper_applied, Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK); finish();
    }

    private void fail(int message) {
        if (isFinishing() || isDestroyed()) return;
        status.setText(message); Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
    private void updateDim() { dimLabel.setText(getString(R.string.wp_percent, dim)); dimBar.setContentDescription(getString(R.string.wp_dim_value, dim)); }
    @Override protected void onSaveInstanceState(Bundle state) { state.putString("choice", selected); state.putInt("dim", dim); super.onSaveInstanceState(state); }
    @Override protected void onDestroy() { ++generation; worker.shutdownNow(); super.onDestroy(); }
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private TextView text(String value, int size, int color) { TextView v = new TextView(this); v.setText(value); v.setTextSize(size); v.setTextColor(color); return v; }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); return l; }
    private LinearLayout.LayoutParams margin(int width, int height, int top) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(width, height); lp.topMargin = dp(top); return lp; }
    private Button button(String title, int style) {
        Button b = new Button(this); b.setText(title); b.setTextSize(style == 2 ? 14 : 13); b.setAllCaps(false);
        b.setTextColor(style == 2 ? 0xff152334 : TEXT);
        b.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        b.setPadding(dp(12), 0, dp(12), 0); b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0);
        b.setElevation(0); b.setStateListAnimator(null); b.setBackgroundTintList(null);
        android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
        if (style == 2) {
            states.addState(new int[]{android.R.attr.state_focused}, round(0xffcee5ff, 9, 0xfff3f8ff));
            states.addState(new int[]{}, round(FOCUS, 9, 0));
        } else if (style == 1) {
            states.addState(new int[]{android.R.attr.state_focused}, round(0xff172433, 9, FOCUS));
            GradientDrawable dashed = round(Color.TRANSPARENT, 9, 0);
            dashed.setStroke(dp(1), 0xff353e4c, dp(5), dp(4)); states.addState(new int[]{}, dashed);
        } else {
            states.addState(new int[]{android.R.attr.state_focused}, round(0xff1d2a3a, 6, FOCUS));
            states.addState(new int[]{}, round(Color.TRANSPARENT, 6, 0));
        }
        b.setBackground(states); return b;
    }
    private android.graphics.drawable.StateListDrawable thumbnailBackground() {
        android.graphics.drawable.StateListDrawable s = new android.graphics.drawable.StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, round(Color.TRANSPARENT, 11, 0xffeef6ff));
        s.addState(new int[]{android.R.attr.state_selected}, round(Color.TRANSPARENT, 11, FOCUS));
        s.addState(new int[]{}, round(Color.TRANSPARENT, 11, 0)); return s;
    }
    private void iconText(TextView view, int icon, String label, int size) {
        android.graphics.drawable.Drawable drawable = getDrawable(icon);
        drawable.setBounds(0, 0, dp(size), dp(size));
        android.text.SpannableString text = new android.text.SpannableString("\ufffc  " + label);
        text.setSpan(new android.text.style.ImageSpan(drawable, android.text.style.ImageSpan.ALIGN_BASELINE), 0, 1,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        view.setText(text); view.setContentDescription(label);
    }
    private GradientDrawable round(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(2), stroke); return d;
    }
}
