/* Channel / line selection adapted from 天光云影 MainContentState at
 * 00893f81017efca8b1c1da6a842b5e4d432597f5. Copyright (c) 2020-PRESENT yaoxieyoulei.
 * MIT; see licenses/MYTV-ANDROID.txt. Desktop integration and native UI are local changes. */
package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** In-process TV page. No external Activity launches or third-party app lifecycle. */
public final class NativeLiveTvPage implements LiveTvPage {
    private final Activity activity;
    private final FrameLayout host;
    private final Runnable playbackChanged;
    private final LiveTvSources sources;
    private final LiveTvPlayback.Factory players;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final LinearLayout page, body, screenColumn;
    private final FrameLayout video;
    private final TextView sourceButton, status, channelTitle, lineButton, favoriteButton, settingsButton, emptyChannels;
    private final Spinner groups;
    private final RecyclerView channelList;
    private final Channels adapter = new Channels();
    private final List<String> groupNames = new ArrayList<>();
    private final List<LivePlaylist.Channel> filtered = new ArrayList<>();
    private final Set<Integer> attemptedLines = new HashSet<>();
    private LivePlaylist playlist;
    private LiveTvSources.Source source;
    private LivePlaylist.Channel channel;
    private LiveTvPlayback player;
    private FrameLayout fullScreen;
    private Future<?> loading;
    private Runnable timeout;
    private AlertDialog dialog;
    private long loadToken, playToken;
    private int line;
    private boolean active, closed, loadingChannels, watching, rebuildingGroups;

    public NativeLiveTvPage(Activity activity, FrameLayout host, Runnable playbackChanged) {
        this(activity, host, playbackChanged, new LiveTvSources(activity), Media3LivePlayback::new);
    }
    NativeLiveTvPage(Activity activity, FrameLayout host, Runnable playbackChanged, LiveTvSources sources, LiveTvPlayback.Factory players) {
        this.activity = activity; this.host = host; this.playbackChanged = playbackChanged;
        this.sources = sources; this.players = players;
        page = column(); page.setId(R.id.ts_live_page);
        LinearLayout toolbar = row();
        sourceButton = button(R.string.live_no_source, this::chooseSource);
        toolbar.addView(sourceButton, new LinearLayout.LayoutParams(0, dp(40), 1));
        toolbar.addView(button(R.string.live_refresh, () -> load(true)), new LinearLayout.LayoutParams(-2, dp(40)));
        settingsButton = button(R.string.live_sources, this::settings); settingsButton.setId(R.id.ts_live_settings);
        toolbar.addView(settingsButton, new LinearLayout.LayoutParams(-2, dp(40)));
        page.addView(toolbar, new LinearLayout.LayoutParams(-1, dp(45)));
        body = row(); body.setGravity(Gravity.TOP);
        LinearLayout selection = column();
        groups = new Spinner(activity); groups.setContentDescription(activity.getString(R.string.live_all));
        selection.addView(groups, new LinearLayout.LayoutParams(-1, dp(42)));
        channelList = new RecyclerView(activity); channelList.setId(R.id.ts_live_channels);
        channelList.setLayoutManager(new LinearLayoutManager(activity)); channelList.setItemAnimator(null);
        channelList.setAdapter(adapter);
        FrameLayout channelHost = new FrameLayout(activity);
        channelHost.addView(channelList, new FrameLayout.LayoutParams(-1, -1));
        emptyChannels = text(activity.getString(R.string.live_no_channels), 13); emptyChannels.setGravity(Gravity.CENTER);
        channelHost.addView(emptyChannels, new FrameLayout.LayoutParams(-1, -1));
        selection.addView(channelHost, new LinearLayout.LayoutParams(-1, 0, 1));
        body.addView(selection, new LinearLayout.LayoutParams(dp(230), -1));
        screenColumn = column(); screenColumn.setPadding(dp(16), 0, 0, 0);
        video = new FrameLayout(activity); video.setId(R.id.ts_live_player); video.setBackgroundColor(Color.BLACK);
        video.setFocusableInTouchMode(true); video.setClickable(true);
        video.setOnClickListener(v -> { if (channel != null) { if (fullScreen == null) enterFullScreen(); else exitFullScreen(); } });
        video.setOnKeyListener((v, key, event) -> videoKey(key, event));
        video.setOnFocusChangeListener((v, focused) -> video.setForeground(focused && fullScreen == null ? border() : null));
        status = text(activity.getString(R.string.live_empty), 16); status.setGravity(Gravity.CENTER);
        status.setPadding(dp(24), dp(8), dp(24), dp(8));
        video.addView(status, new FrameLayout.LayoutParams(-1, -1));
        screenColumn.addView(video, new LinearLayout.LayoutParams(-1, 0, 1));
        channelTitle = text("", 17); channelTitle.setPadding(0, dp(8), 0, dp(6));
        screenColumn.addView(channelTitle, new LinearLayout.LayoutParams(-1, dp(34)));
        LinearLayout actions = row();
        actions.addView(button(R.string.live_previous, () -> stepChannel(-1)));
        actions.addView(button(R.string.live_next, () -> stepChannel(1)));
        lineButton = button(R.string.live_retry, this::chooseLine); actions.addView(lineButton);
        favoriteButton = button(R.string.live_favorite, this::favorite); actions.addView(favoriteButton);
        actions.addView(button(R.string.live_retry, this::retry));
        screenColumn.addView(actions, new LinearLayout.LayoutParams(-1, dp(38)));
        TextView hint = text(activity.getString(R.string.live_fullscreen_hint), 11); hint.setTextColor(0xffa1a5ab);
        screenColumn.addView(hint, new LinearLayout.LayoutParams(-1, dp(26)));
        body.addView(screenColumn, new LinearLayout.LayoutParams(0, -1, 1));
        page.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        groups.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { if (!rebuildingGroups) filter(); }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        source = sources.selected(); updateSourceTitle(); rebuildGroups(); updateChannelTitle();
    }

    @Override public View view() { return page; }
    @Override public boolean isWatching() { return active && (watching || loadingChannels); }
    @Override public void setActive(boolean value) {
        if (closed || active == value) return;
        active = value;
        if (active) {
            LiveTvSources.Source selected = sources.selected();
            if (selected != null && (source == null || !source.id.equals(selected.id))) { source = selected; playlist = null; channel = null; }
            if (playlist == null) load(false);
            else if (channel != null) startChannel(channel);
        } else {
            cancelLoad(); exitFullScreen(); dismissDialog(); stopPlayer();
        }
    }
    @Override public void focus() {
        if (filtered.isEmpty()) settingsButton.requestFocus();
        else {
            int index = channel == null ? 0 : Math.max(0, filtered.indexOf(channel));
            channelList.scrollToPosition(index);
            channelList.post(() -> { RecyclerView.ViewHolder holder = channelList.findViewHolderForAdapterPosition(index); if (holder != null) holder.itemView.requestFocus(); });
        }
    }
    @Override public boolean back() { if (fullScreen != null) { exitFullScreen(); focus(); return true; } return false; }
    @Override public void close() {
        if (closed) return;
        setActive(false); closed = true; cancelLoad(); dismissDialog(); stopPlayer();
        worker.shutdownNow(); handler.removeCallbacksAndMessages(null);
    }

    private void load(boolean force) {
        cancelLoad(); updateSourceTitle();
        if (!active || source == null) {
            status.setText(R.string.live_empty); return;
        }
        if (activity.checkSelfPermission(android.Manifest.permission.INTERNET) != PackageManager.PERMISSION_GRANTED) {
            status.setText(R.string.live_permission); return;
        }
        long token = ++loadToken; LiveTvSources.Source requested = source;
        loadingChannels = true; changed();
        if (player == null) status.setText(R.string.live_loading);
        loading = worker.submit(() -> {
            try {
                LiveTvSources.Loaded loaded = sources.load(requested, force);
                handler.post(() -> {
                    if (!active || closed || token != loadToken) return;
                    loadingChannels = false; playlist = loaded.playlist; rebuildGroups(); updateSourceTitle();
                    String last = channel == null ? sources.lastChannel(source) : channel.key;
                    LivePlaylist.Channel selected = playlist.channels.get(0);
                    for (LivePlaylist.Channel item : playlist.channels) if (item.key.equals(last)) { selected = item; break; }
                    startChannel(selected);
                    if (loaded.stale) toast(R.string.live_cached);
                });
            } catch (Exception failure) {
                handler.post(() -> {
                    if (!active || closed || token != loadToken) return;
                    loadingChannels = false;
                    if (player == null) status.setText(R.string.live_load_failed);
                    else toast(R.string.live_load_failed);
                    changed();
                });
            }
        });
    }
    private void cancelLoad() {
        loadToken++; if (loading != null) loading.cancel(true); loading = null;
        loadingChannels = false; changed();
    }
    private void selectSource(LiveTvSources.Source next) {
        cancelLoad(); stopPlayer(); source = next; sources.select(next);
        playlist = null; channel = null; rebuildGroups(); updateChannelTitle(); load(false);
    }
    private void rebuildGroups() {
        String selected = groups.getSelectedItemPosition() >= 0 && groups.getSelectedItemPosition() < groupNames.size()
                ? groupNames.get(groups.getSelectedItemPosition()) : null;
        groupNames.clear(); groupNames.add(activity.getString(R.string.live_all)); groupNames.add(activity.getString(R.string.live_favorites));
        if (playlist != null) {
            Set<String> unique = new LinkedHashSet<>();
            for (LivePlaylist.Channel item : playlist.channels) unique.add(item.group.isEmpty() ? activity.getString(R.string.live_other) : item.group);
            groupNames.addAll(unique);
        }
        rebuildingGroups = true;
        ArrayAdapter<String> choices = new ArrayAdapter<>(activity, android.R.layout.simple_spinner_item, groupNames);
        choices.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item); groups.setAdapter(choices);
        groups.setSelection(selected == null ? 0 : Math.max(0, groupNames.indexOf(selected)));
        rebuildingGroups = false; filter();
    }
    private void filter() {
        filtered.clear(); int index = groups.getSelectedItemPosition();
        Set<String> favorites = source == null ? Collections.emptySet() : sources.favorites(source);
        if (playlist != null) for (LivePlaylist.Channel item : playlist.channels) {
            String group = item.group.isEmpty() ? activity.getString(R.string.live_other) : item.group;
            if (index <= 0 || index == 1 && favorites.contains(item.key) || index >= 2 && index < groupNames.size() && group.equals(groupNames.get(index))) filtered.add(item);
        }
        emptyChannels.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        adapter.refresh();
    }
    private void startChannel(LivePlaylist.Channel next) {
        channel = next; sources.remember(source, next); attemptedLines.clear();
        line = Math.max(0, Math.min(sources.lastLine(source, next), next.lines.size() - 1));
        adapter.refresh(); playLine();
    }
    private void playLine() {
        if (!active || channel == null || closed) return;
        if (activity.checkSelfPermission(android.Manifest.permission.INTERNET) != PackageManager.PERMISSION_GRANTED) { status.setText(R.string.live_permission); return; }
        stopPlayer(); long token = ++playToken;
        attemptedLines.add(line); updateChannelTitle();
        status.setText(R.string.live_buffering); status.setBackgroundColor(0x90000000);
        FrameLayout.LayoutParams overlay = new FrameLayout.LayoutParams(-1, dp(48), Gravity.BOTTOM); status.setLayoutParams(overlay);
        watching = true; changed();
        try {
            player = players.create(activity);
            video.addView(player.view(), 0, new FrameLayout.LayoutParams(-1, -1));
            armTimeout(token);
            player.play(channel.lines.get(line), state -> {
                if (!active || closed || token != playToken) return;
                if (state == LiveTvPlayback.BUFFERING) { status.setText(R.string.live_buffering); armTimeout(token); }
                else if (state == LiveTvPlayback.READY) {
                    cancelTimeout(); status.setText(fullScreen == null ? R.string.live_playing : R.string.live_fullscreen_keys);
                    sources.rememberLine(source, channel, line);
                } else fallback(token);
            });
        } catch (RuntimeException failure) { handler.post(() -> fallback(token)); }
    }
    private void armTimeout(long token) {
        cancelTimeout(); timeout = () -> fallback(token); handler.postDelayed(timeout, 15_000);
    }
    private void cancelTimeout() { if (timeout != null) handler.removeCallbacks(timeout); timeout = null; }
    private void fallback(long token) {
        if (!active || closed || token != playToken || channel == null) return;
        for (int step = 1; step < channel.lines.size(); step++) {
            int candidate = (line + step) % channel.lines.size();
            if (!attemptedLines.contains(candidate)) { line = candidate; playLine(); return; }
        }
        stopPlayer(); status.setText(R.string.live_failed);
    }
    private void stopPlayer() {
        playToken++; cancelTimeout();
        if (player != null) { View surface = player.view(); player.close(); video.removeView(surface); player = null; }
        watching = false; changed();
    }
    private void changed() {
        if (page != null) page.setKeepScreenOn(isWatching());
        if (fullScreen != null) fullScreen.setKeepScreenOn(isWatching());
        playbackChanged.run();
    }
    private void updateSourceTitle() {
        sourceButton.setText(source == null ? activity.getString(R.string.live_no_source) : playlist == null ? source.name
                : activity.getString(R.string.live_source_summary, source.name, playlist.channels.size()));
    }
    private void updateChannelTitle() {
        channelTitle.setText(channel == null ? "" : channel.name);
        lineButton.setText(channel == null ? activity.getString(R.string.live_line, 0, 0) : activity.getString(R.string.live_line, line + 1, channel.lines.size()));
        favoriteButton.setText(channel != null && source != null && sources.favorites(source).contains(channel.key) ? R.string.live_unfavorite : R.string.live_favorite);
    }
    private void retry() { if (channel != null) { attemptedLines.clear(); playLine(); } else load(true); }
    private void stepChannel(int step) {
        List<LivePlaylist.Channel> items = filtered.isEmpty() && playlist != null ? playlist.channels : filtered;
        if (items.isEmpty()) return;
        int current = items.indexOf(channel); if (current < 0) current = step > 0 ? -1 : 0;
        startChannel(items.get((current + step + items.size()) % items.size()));
    }
    private void stepLine(int step) {
        if (channel == null) return;
        line = (line + step + channel.lines.size()) % channel.lines.size(); attemptedLines.clear(); playLine();
    }
    private void favorite() {
        if (channel == null || source == null) return;
        sources.favorite(source, channel); filter(); updateChannelTitle();
    }
    private void chooseLine() {
        if (channel == null) return;
        String[] choices = new String[channel.lines.size()];
        for (int i = 0; i < choices.length; i++) choices[i] = activity.getString(R.string.live_line, i + 1, choices.length);
        show(new AlertDialog.Builder(activity).setTitle(channel.name).setSingleChoiceItems(choices, line, (d, selected) -> {
            d.dismiss(); line = selected; attemptedLines.clear(); playLine();
        }).setNegativeButton(android.R.string.cancel, null).create());
    }
    private void enterFullScreen() {
        if (fullScreen != null) return;
        screenColumn.removeView(video); fullScreen = new FrameLayout(activity); fullScreen.setBackgroundColor(Color.BLACK);
        fullScreen.addView(video, new FrameLayout.LayoutParams(-1, -1));
        host.addView(fullScreen, new FrameLayout.LayoutParams(-1, -1));
        status.setText(R.string.live_fullscreen_keys); video.setForeground(null); video.requestFocus(); changed();
    }
    private void exitFullScreen() {
        if (fullScreen == null) return;
        fullScreen.removeView(video); host.removeView(fullScreen); fullScreen = null;
        screenColumn.addView(video, 0, new LinearLayout.LayoutParams(-1, 0, 1));
        if (watching) status.setText(R.string.live_playing);
    }
    private boolean videoKey(int key, KeyEvent event) {
        if (key == KeyEvent.KEYCODE_MENU) { if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) settings(); return true; }
        if (fullScreen == null) return false;
        if (key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN || key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                if (key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN) stepChannel(key == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1);
                else stepLine(key == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1);
            }
            return true;
        }
        return false;
    }

    private void chooseSource() {
        List<LiveTvSources.Source> items = sources.list();
        if (items.isEmpty()) { settings(); return; }
        String[] labels = new String[items.size()]; int current = 0;
        for (int i = 0; i < labels.length; i++) { labels[i] = items.get(i).name; if (source != null && items.get(i).id.equals(source.id)) current = i; }
        show(new AlertDialog.Builder(activity).setTitle(R.string.live_sources).setSingleChoiceItems(labels, current, (d, selected) -> {
            d.dismiss(); selectSource(items.get(selected));
        }).setNegativeButton(android.R.string.cancel, null).create());
    }
    private void settings() {
        String[] choices = {activity.getString(R.string.live_add_url), activity.getString(R.string.live_add_text), activity.getString(R.string.live_import_file), activity.getString(R.string.live_manage)};
        show(new AlertDialog.Builder(activity).setTitle(R.string.live_sources).setItems(choices, (d, selected) -> {
            if (selected == 0) edit(null, false); else if (selected == 1) edit(null, true); else if (selected == 2) importFile(); else manageSources();
        }).setNegativeButton(android.R.string.cancel, null).create());
    }
    private void importFile() {
        List<java.io.File> files = sources.importFiles();
        if (files.isEmpty()) {
            show(new AlertDialog.Builder(activity).setTitle(R.string.live_import_file).setMessage(R.string.live_import_empty)
                    .setPositiveButton(android.R.string.ok, null).create()); return;
        }
        String[] names = new String[files.size()]; for (int i = 0; i < names.length; i++) names[i] = files.get(i).getName();
        show(new AlertDialog.Builder(activity).setTitle(R.string.live_import_file).setItems(names, (d, index) -> {
            try { selectSource(sources.importFile(files.get(index))); toast(R.string.live_saved); }
            catch (Exception failure) { toast(R.string.live_invalid); }
        }).setNegativeButton(android.R.string.cancel, null).create());
    }
    private void manageSources() {
        List<LiveTvSources.Source> items = sources.list();
        if (items.isEmpty()) { edit(null, false); return; }
        String[] labels = new String[items.size()]; for (int i = 0; i < labels.length; i++) labels[i] = items.get(i).name;
        show(new AlertDialog.Builder(activity).setTitle(R.string.live_manage).setItems(labels, (d, index) -> {
            LiveTvSources.Source item = items.get(index);
            show(new AlertDialog.Builder(activity).setTitle(item.name).setItems(new String[]{activity.getString(R.string.live_edit), activity.getString(R.string.live_delete)}, (sub, action) -> {
                if (action == 0) edit(item, item.url.isEmpty());
                else show(new AlertDialog.Builder(activity).setTitle(item.name).setMessage(R.string.live_delete_confirm)
                        .setPositiveButton(R.string.live_delete, (confirm, ignored) -> {
                            try {
                                sources.delete(item);
                                if (source != null && source.id.equals(item.id)) {
                                    cancelLoad(); stopPlayer(); playlist = null; channel = null; source = sources.selected();
                                    rebuildGroups(); updateChannelTitle(); load(false);
                                }
                            } catch (Exception failure) { toast(R.string.ts_save_failed); }
                        }).setNegativeButton(android.R.string.cancel, null).create());
            }).setNegativeButton(android.R.string.cancel, null).create());
        }).setNegativeButton(android.R.string.cancel, null).create());
    }
    private void edit(LiveTvSources.Source previous, boolean local) {
        if (previous == null && sources.list().size() >= 20) { toast(R.string.live_limit); return; }
        LinearLayout form = column(); form.setPadding(dp(24), dp(8), dp(24), dp(8));
        TextView formats = text(activity.getString(R.string.live_url_only), 12);
        form.addView(formats, new LinearLayout.LayoutParams(-1, -2));
        EditText name = new EditText(activity); name.setSingleLine(true); name.setHint(R.string.live_name);
        name.setInputType(InputType.TYPE_CLASS_TEXT); if (previous != null) name.setText(previous.name);
        form.addView(name, new LinearLayout.LayoutParams(-1, dp(48)));
        EditText input = new EditText(activity); input.setHint(local ? R.string.live_content : R.string.live_address);
        input.setInputType(InputType.TYPE_CLASS_TEXT | (local ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : InputType.TYPE_TEXT_VARIATION_URI));
        input.setSingleLine(!local); input.setMinLines(local ? 4 : 1); input.setMaxLines(local ? 7 : 1);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(local ? LivePlaylist.MAX_BYTES : 4096)});
        if (previous != null) {
            try { input.setText(local ? sources.read(previous) : previous.url); } catch (Exception ignored) { }
        }
        form.addView(input, new LinearLayout.LayoutParams(-1, local ? dp(180) : dp(52)));
        AlertDialog editor = new AlertDialog.Builder(activity).setTitle(local ? R.string.live_add_text : R.string.live_add_url).setView(form)
                .setPositiveButton(R.string.live_save, null).setNegativeButton(android.R.string.cancel, null).create();
        editor.setOnShowListener(ignored -> editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                LiveTvSources.Source saved = sources.save(previous, name.getText().toString(), local ? "" : input.getText().toString(), local ? input.getText().toString() : "");
                editor.dismiss(); selectSource(saved); toast(R.string.live_saved);
            } catch (Exception failure) { input.setError(activity.getString(R.string.live_invalid)); }
        }));
        show(editor);
    }
    private void show(AlertDialog next) { dismissDialog(); dialog = next; next.show(); }
    private void dismissDialog() { if (dialog != null) dialog.dismiss(); dialog = null; }
    private void toast(int message) { Toast.makeText(activity, message, Toast.LENGTH_LONG).show(); }
    private int dp(float value) { return Math.round(value * activity.getResources().getDisplayMetrics().density); }
    private LinearLayout row() { LinearLayout view = new LinearLayout(activity); view.setGravity(Gravity.CENTER_VERTICAL); return view; }
    private LinearLayout column() { LinearLayout view = new LinearLayout(activity); view.setOrientation(LinearLayout.VERTICAL); return view; }
    private TextView text(String value, int size) { TextView view = new TextView(activity); view.setText(value); view.setTextSize(size); view.setTextColor(0xfff1f3f4); view.setGravity(Gravity.CENTER_VERTICAL); return view; }
    private TextView button(int label, Runnable action) {
        TextView view = text(activity.getString(label), 12); view.setPadding(dp(10), dp(5), dp(10), dp(5));
        view.setFocusable(true); view.setClickable(true); view.setGravity(Gravity.CENTER);
        view.setOnClickListener(v -> action.run());
        view.setOnFocusChangeListener((v, focus) -> view.setBackgroundColor(focus ? 0xff394453 : 0xff202731));
        view.setBackgroundColor(0xff202731); return view;
    }
    private android.graphics.drawable.Drawable border() {
        GradientDrawable border = new GradientDrawable(); border.setColor(Color.TRANSPARENT); border.setStroke(dp(2), 0xffd0e1ff); return border;
    }
    private final class Channels extends RecyclerView.Adapter<ChannelHolder> {
        private List<ChannelRow> rows = new ArrayList<>(), pending;
        private boolean posted;
        void refresh() {
            Set<String> favorites = source == null ? Collections.emptySet() : sources.favorites(source);
            pending = new ArrayList<>();
            for (LivePlaylist.Channel item : filtered) pending.add(new ChannelRow(item, item == channel, favorites.contains(item.key)));
            apply();
        }
        private void apply() {
            if (closed || pending == null) return;
            if (channelList.isComputingLayout()) {
                if (!posted) { posted = true; channelList.postOnAnimation(() -> { posted = false; apply(); }); }
                return;
            }
            List<ChannelRow> previous = rows, next = pending; pending = null;
            DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override public int getOldListSize() { return previous.size(); }
                @Override public int getNewListSize() { return next.size(); }
                @Override public boolean areItemsTheSame(int old, int fresh) { return previous.get(old).channel.key.equals(next.get(fresh).channel.key); }
                @Override public boolean areContentsTheSame(int old, int fresh) {
                    ChannelRow a = previous.get(old), b = next.get(fresh);
                    return a.channel == b.channel && a.playing == b.playing && a.favorite == b.favorite;
                }
            });
            rows = next; diff.dispatchUpdatesTo(this);
        }
        @Override public int getItemCount() { return rows.size(); }
        @Override public ChannelHolder onCreateViewHolder(ViewGroup parent, int type) {
            TextView label = text("", 15); label.setPadding(dp(10), 0, dp(8), 0); label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END); label.setFocusable(true); label.setClickable(true);
            label.setLayoutParams(new RecyclerView.LayoutParams(-1, dp(43))); return new ChannelHolder(label);
        }
        @Override public void onBindViewHolder(ChannelHolder holder, int position) {
            ChannelRow row = rows.get(position); LivePlaylist.Channel item = row.channel;
            TextView label = holder.label;
            label.setText(activity.getString(R.string.live_channel_label, row.playing ? "▶ " : "", item.name, row.favorite ? " ★" : ""));
            label.setTypeface(Typeface.DEFAULT, item == channel ? Typeface.BOLD : Typeface.NORMAL);
            label.setBackgroundColor(label.hasFocus() ? 0xff394453 : item == channel ? 0xff253247 : Color.TRANSPARENT);
            label.setOnFocusChangeListener((v, focused) -> label.setBackgroundColor(focused ? 0xff394453 : item == channel ? 0xff253247 : Color.TRANSPARENT));
            label.setOnClickListener(v -> { startChannel(item); video.requestFocus(); });
            label.setOnLongClickListener(v -> { if (source != null) { sources.favorite(source, item); filter(); updateChannelTitle(); } return true; });
        }
    }
    private static final class ChannelRow {
        final LivePlaylist.Channel channel;
        final boolean playing, favorite;
        ChannelRow(LivePlaylist.Channel channel, boolean playing, boolean favorite) { this.channel = channel; this.playing = playing; this.favorite = favorite; }
    }
    private static final class ChannelHolder extends RecyclerView.ViewHolder {
        final TextView label;
        ChannelHolder(TextView label) { super(label); this.label = label; }
    }
}
