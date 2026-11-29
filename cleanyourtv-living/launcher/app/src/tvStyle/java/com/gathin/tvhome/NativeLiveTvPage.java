/* Channel / line selection adapted from 天光云影 MainContentState at
 * 00893f81017efca8b1c1da6a842b5e4d432597f5. Copyright (c) 2020-PRESENT yaoxieyoulei.
 * MIT; see licenses/MYTV-ANDROID.txt. Desktop integration and native UI are local changes. */
package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Full-page television inside the desktop, sharing its navigation and Activity. */
public final class NativeLiveTvPage implements LiveTvPage {
    private static final int HIDDEN = 0, DIRECTORY = 1, NAVIGATION = 2;
    private static final long HIDE_DELAY_MS = 5000;
    private final Activity activity;
    private final Runnable playbackChanged;
    private final LiveTvSources sources;
    private final LiveTvPlayback.Factory players;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final FrameLayout page, video, directory;
    private final LinearLayout groupColumn, statusPanel;
    private final View topShade;
    private final TextView status, settingsButton, optionsButton, emptyChannels;
    private final ProgressBar spinner;
    private final RecyclerView channelList;
    private final Channels adapter = new Channels();
    private final List<TextView> groupButtons = new ArrayList<>();
    private final List<String> groupNames = new ArrayList<>();
    private final List<LivePlaylist.Channel> filtered = new ArrayList<>();
    private final Set<Integer> attemptedLines = new HashSet<>(), consumedKeys = new HashSet<>();
    private final Runnable hideControls = () -> setControls(HIDDEN, true);
    private View navigation;
    private Runnable focusNavigation = () -> {};
    private LivePlaylist playlist;
    private LiveTvSources.Source source;
    private LivePlaylist.Channel channel;
    private LiveTvPlayback player;
    private Future<?> loading;
    private Runnable timeout;
    private AlertDialog dialog;
    private long loadToken, playToken, focusToken;
    private int line, groupIndex, controls = DIRECTORY;
    private boolean active, closed, loadingChannels, watching, ready, changingControls;

    public NativeLiveTvPage(Activity activity, FrameLayout host, Runnable playbackChanged) {
        this(activity, host, playbackChanged, new LiveTvSources(activity), Media3LivePlayback::new);
    }
    NativeLiveTvPage(Activity activity, FrameLayout host, Runnable playbackChanged, LiveTvSources sources, LiveTvPlayback.Factory players) {
        this.activity = activity; this.playbackChanged = playbackChanged; this.sources = sources; this.players = players;
        page = new FrameLayout(activity); page.setId(R.id.ts_live_page); page.setBackgroundColor(Color.BLACK);
        video = new FrameLayout(activity); video.setId(R.id.ts_live_player); video.setFocusableInTouchMode(true);
        video.setContentDescription(activity.getString(R.string.live_player_accessibility));
        video.setOnClickListener(v -> { if (controls == HIDDEN) focus(); else setControls(HIDDEN, true); });
        video.setOnKeyListener((v, key, event) -> dispatchKey(event));
        page.addView(video, new FrameLayout.LayoutParams(-1, -1));

        statusPanel = column(); statusPanel.setId(R.id.ts_live_status_panel); statusPanel.setGravity(Gravity.CENTER);
        statusPanel.setPadding(dp(24), dp(20), dp(24), dp(16));
        statusPanel.setBackground(LiveTvUi.surface(activity, 0xee141b25, 0, 14));
        spinner = new ProgressBar(activity); spinner.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(LiveTvUi.WHITE));
        LinearLayout.LayoutParams progress = new LinearLayout.LayoutParams(dp(24), dp(24)); progress.bottomMargin = dp(12); statusPanel.addView(spinner, progress); spinner.setVisibility(View.GONE);
        status = text(activity.getString(R.string.live_empty), 14); status.setId(R.id.ts_live_status); status.setGravity(Gravity.CENTER);
        statusPanel.addView(status, new LinearLayout.LayoutParams(-1, -2));
        settingsButton = LiveTvUi.pill(activity, activity.getString(R.string.live_sources), () -> { if (source == null) settings(); else playbackOptions(); });
        settingsButton.setId(R.id.ts_live_settings);
        LinearLayout.LayoutParams sourceSize = new LinearLayout.LayoutParams(-2, dp(36)); sourceSize.topMargin = dp(12); statusPanel.addView(settingsButton, sourceSize);
        video.addView(statusPanel, new FrameLayout.LayoutParams(dp(300), -2, Gravity.CENTER));

        topShade = new LiveTvUi.Shade(activity, true);
        page.addView(topShade, new FrameLayout.LayoutParams(-1, dp(108), Gravity.TOP));
        directory = new FrameLayout(activity); directory.setId(R.id.ts_live_directory);
        directory.setBackground(new LiveTvUi.MenuBackground());
        page.addView(directory, new FrameLayout.LayoutParams(dp(394), -1, Gravity.START));
        LinearLayout lists = new LinearLayout(activity); lists.setClipChildren(false); lists.setClipToPadding(false);
        FrameLayout.LayoutParams listSize = new FrameLayout.LayoutParams(-1, -1); listSize.setMargins(dp(48), dp(115), dp(46), dp(110)); directory.addView(lists, listSize);
        ScrollView groupScroll = new ScrollView(activity); groupScroll.setId(R.id.ts_live_groups); groupScroll.setVerticalScrollBarEnabled(false); groupScroll.setClipToPadding(false);
        groupColumn = column(); groupColumn.setPadding(0, dp(2), 0, 0); groupScroll.addView(groupColumn, new ScrollView.LayoutParams(-1, -2));
        lists.addView(groupScroll, new LinearLayout.LayoutParams(dp(56), -1));
        View divider = new View(activity); divider.setBackgroundColor(0x305a6978);
        LinearLayout.LayoutParams dividerSize = new LinearLayout.LayoutParams(dp(1), -1); dividerSize.setMargins(dp(10), 0, dp(10), 0); lists.addView(divider, dividerSize);
        FrameLayout channels = new FrameLayout(activity); lists.addView(channels, new LinearLayout.LayoutParams(0, -1, 1));
        channelList = new RecyclerView(activity); channelList.setId(R.id.ts_live_channels);
        channelList.setLayoutManager(new LinearLayoutManager(activity, RecyclerView.VERTICAL, false)); channelList.setItemAnimator(null);
        channelList.setFocusable(true); channelList.setClipToPadding(false); channelList.setClipChildren(false);
        channelList.setAdapter(adapter); channels.addView(channelList, new FrameLayout.LayoutParams(-1, -1));
        channelList.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (active && controls == DIRECTORY && dialog == null && !directory.hasFocus()) focusChannel();
        });
        emptyChannels = text(activity.getString(R.string.live_no_channels), 13); emptyChannels.setTextColor(LiveTvUi.MUTED);
        emptyChannels.setGravity(Gravity.CENTER); channels.addView(emptyChannels, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout footer = column();
        TextView hint = text(activity.getString(R.string.live_directory_hint), 11); hint.setTextColor(LiveTvUi.MUTED); footer.addView(hint, new LinearLayout.LayoutParams(-1, dp(23)));
        optionsButton = text(activity.getString(R.string.live_menu_hint), 12); optionsButton.setId(R.id.ts_live_options);
        optionsButton.setFocusableInTouchMode(true); optionsButton.setClickable(true); optionsButton.setOnClickListener(v -> playbackOptions());
        optionsButton.setOnFocusChangeListener((v, focus) -> optionsButton.setTextColor(focus ? LiveTvUi.WHITE : LiveTvUi.MUTED));
        optionsButton.setTextColor(LiveTvUi.MUTED); footer.addView(optionsButton, new LinearLayout.LayoutParams(-1, dp(29)));
        optionsButton.setOnKeyListener((v, key, event) -> {
            if (key != KeyEvent.KEYCODE_DPAD_UP && key != KeyEvent.KEYCODE_DPAD_LEFT && key != KeyEvent.KEYCODE_DPAD_DOWN) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN) { if (key == KeyEvent.KEYCODE_DPAD_UP) focusChannel(); else if (key == KeyEvent.KEYCODE_DPAD_LEFT) focusGroup(); } return true;
        });
        FrameLayout.LayoutParams footerSize = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM | Gravity.START); footerSize.setMargins(dp(48), 0, dp(24), dp(38)); directory.addView(footer, footerSize);
        source = sources.selected(); rebuildGroups(); updateChannelTitle();
    }

    @Override public View view() { return page; }
    @Override public boolean isWatching() { return active && (watching || loadingChannels); }
    @Override public void bindNavigation(View navigation, Runnable focusNavigation) {
        this.navigation = navigation; this.focusNavigation = focusNavigation;
    }
    @Override public void navigationFocused() {
        if (active && !changingControls && dialog == null && controls != HIDDEN && navigation != null && navigation.isShown()) setControls(NAVIGATION, false);
    }
    @Override public void setActive(boolean value) {
        if (closed || active == value) return;
        active = value;
        if (active) {
            setControls(DIRECTORY, false);
            LiveTvSources.Source selected = sources.selected();
            if (selected != null && (source == null || !source.id.equals(selected.id))) { source = selected; playlist = null; channel = null; }
            if (playlist == null) load(false); else if (channel != null) startChannel(channel);
        } else {
            focusToken++; consumedKeys.clear(); cancelAutoHide(); cancelLoad(); dismissDialog(); stopPlayer();
            if (navigation != null) navigation.setVisibility(View.VISIBLE);
        }
    }
    @Override public void focus() { setControls(DIRECTORY, true); }
    @Override public boolean back() {
        if (!active) return false;
        if (controls == DIRECTORY) { setControls(HIDDEN, true); return true; }
        if (controls == HIDDEN) { setControls(NAVIGATION, true); return true; }
        return false;
    }
    @Override public void close() {
        if (closed) return;
        setActive(false); closed = true; cancelLoad(); dismissDialog(); stopPlayer();
        worker.shutdownNow(); handler.removeCallbacksAndMessages(null);
    }
    private void setControls(int next, boolean focus) {
        controls = next; focusToken++; changingControls = true;
        try {
            if (next == HIDDEN) video.requestFocus();
            if (navigation != null) navigation.setVisibility(next == HIDDEN ? View.INVISIBLE : View.VISIBLE);
            topShade.setVisibility(next == HIDDEN ? View.GONE : View.VISIBLE);
            directory.setVisibility(next == DIRECTORY ? View.VISIBLE : View.GONE);
            if (focus && next == DIRECTORY) focusChannel();
            else if (focus && next == NAVIGATION) focusNavigation.run();
        } finally { changingControls = false; }
        armAutoHide();
    }
    private void focusChannel() {
        if (filtered.isEmpty()) { if (statusPanel.isShown()) settingsButton.requestFocus(); else optionsButton.requestFocus(); return; }
        focusChannelAt(channel == null ? 0 : Math.max(0, filtered.indexOf(channel)));
    }
    private void focusChannelAt(int index) {
        long token = ++focusToken; channelList.scrollToPosition(index);
        RecyclerView.ViewHolder attached = channelList.findViewHolderForAdapterPosition(index);
        if (attached != null) { attached.itemView.requestFocus(); return; }
        channelList.post(() -> {
            if (!active || controls != DIRECTORY || token != focusToken || dialog != null) return;
            RecyclerView.ViewHolder holder = channelList.findViewHolderForAdapterPosition(index);
            if (holder != null) holder.itemView.requestFocus(); else channelList.requestFocus();
        });
    }
    private void focusGroup() { if (!groupButtons.isEmpty()) groupButtons.get(groupIndex).requestFocus(); }
    private void cancelAutoHide() { handler.removeCallbacks(hideControls); }
    private void armAutoHide() {
        cancelAutoHide();
        if (active && ready && controls != HIDDEN && dialog == null) handler.postDelayed(hideControls, HIDE_DELAY_MS);
    }
    @Override public boolean dispatchKey(KeyEvent event) {
        int key = event.getKeyCode();
        if (event.getAction() == KeyEvent.ACTION_UP && consumedKeys.remove(key)) return true;
        if (!active || closed || dialog != null) return false;
        if (event.getAction() == KeyEvent.ACTION_DOWN) armAutoHide();
        boolean action = event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0;
        boolean handled = false;
        if (key == KeyEvent.KEYCODE_MENU) { if (action) playbackOptions(); handled = true; }
        else if (key == KeyEvent.KEYCODE_BACK) {
            if (controls != NAVIGATION) { if (action) back(); handled = true; }
        } else if (controls == HIDDEN) {
            if (key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN) {
                if (action) stepChannel(key == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1); handled = true;
            } else if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER) { if (action) focus(); handled = true; }
            else if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) handled = true;
        } else if (controls == NAVIGATION && (key == KeyEvent.KEYCODE_DPAD_DOWN || key == KeyEvent.KEYCODE_DPAD_UP)) {
            if (action && key == KeyEvent.KEYCODE_DPAD_DOWN) focus(); handled = true;
        } else if (controls == DIRECTORY && (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER)
                && !directory.hasFocus() && !statusPanel.hasFocus()) { if (action) focusChannel(); handled = true; }
        if (handled && event.getAction() == KeyEvent.ACTION_DOWN) consumedKeys.add(key);
        return handled;
    }

    private void load(boolean force) {
        cancelLoad();
        if (!active || source == null) {
            showStatus(R.string.live_empty, false); return;
        }
        if (activity.checkSelfPermission(android.Manifest.permission.INTERNET) != PackageManager.PERMISSION_GRANTED) {
            showStatus(R.string.live_permission, false); return;
        }
        long token = ++loadToken; LiveTvSources.Source requested = source;
        loadingChannels = true; changed();
        if (player == null) showStatus(R.string.live_loading, true);
        loading = worker.submit(() -> {
            try {
                LiveTvSources.Loaded loaded = sources.load(requested, force);
                handler.post(() -> {
                    if (!active || closed || token != loadToken) return;
                    loadingChannels = false; playlist = loaded.playlist; rebuildGroups();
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
                    if (player == null) showStatus(R.string.live_load_failed, false);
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
        String selected = groupIndex >= 0 && groupIndex < groupNames.size() ? groupNames.get(groupIndex) : null;
        groupNames.clear(); groupNames.add(activity.getString(R.string.live_all));
        groupNames.add(activity.getString(R.string.live_cctv)); groupNames.add(activity.getString(R.string.live_satellite)); groupNames.add(activity.getString(R.string.live_local));
        if (playlist != null) {
            Set<String> unique = new LinkedHashSet<>();
            for (LivePlaylist.Channel item : playlist.channels) { String group = displayGroup(item.group); if (!groupNames.contains(group)) unique.add(group); }
            groupNames.addAll(unique);
        }
        groupIndex = selected == null ? 0 : Math.max(0, groupNames.indexOf(selected));
        groupColumn.removeAllViews(); groupButtons.clear();
        for (int i = 0; i < groupNames.size(); i++) {
            final int index = i;
            TextView button = text(groupNames.get(i), groupNames.get(i).length() > 4 ? 14 : 17); button.setMaxLines(2); button.setEllipsize(android.text.TextUtils.TruncateAt.END);
            button.setFocusableInTouchMode(true); button.setClickable(true); button.setId(View.generateViewId());
            button.setOnClickListener(v -> { selectGroup(index); focusChannel(); });
            button.setOnFocusChangeListener((v, focus) -> { if (focus) selectGroup(index); paintGroups(); });
            button.setOnKeyListener((v, key, event) -> {
                if (key == KeyEvent.KEYCODE_DPAD_RIGHT || key == KeyEvent.KEYCODE_DPAD_LEFT
                        || key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN) {
                        if (key == KeyEvent.KEYCODE_DPAD_RIGHT) focusChannel();
                        else if (key == KeyEvent.KEYCODE_DPAD_UP) { if (index == 0) setControls(NAVIGATION, true); else groupButtons.get(index - 1).requestFocus(); }
                        else if (key == KeyEvent.KEYCODE_DPAD_DOWN) { if (index == groupNames.size() - 1) optionsButton.requestFocus(); else groupButtons.get(index + 1).requestFocus(); }
                    }
                    return true;
                }
                return false;
            });
            groupColumn.addView(button, new LinearLayout.LayoutParams(-1, dp(44))); groupButtons.add(button);
        }
        paintGroups(); filter();
    }
    private void selectGroup(int index) {
        if (groupIndex != index) { groupIndex = index; filter(); channelList.scrollToPosition(0); }
        paintGroups(); armAutoHide();
    }
    private void paintGroups() {
        for (int i = 0; i < groupButtons.size(); i++) {
            TextView button = groupButtons.get(i); boolean selected = i == groupIndex;
            button.setSelected(selected); button.setTextColor(selected ? LiveTvUi.ACCENT : LiveTvUi.WHITE);
            button.setBackground(button.hasFocus() ? LiveTvUi.surface(activity, 0x60304458, 0, 7) : null);
        }
    }
    private void filter() {
        filtered.clear();
        if (playlist != null) for (LivePlaylist.Channel item : playlist.channels) {
            String group = displayGroup(item.group), name = item.name.toUpperCase(java.util.Locale.ROOT);
            if (groupIndex == 0 || groupIndex < groupNames.size() && group.equals(groupNames.get(groupIndex))
                    || groupIndex == 1 && (name.startsWith("CCTV") || name.startsWith("CGTN"))
                    || groupIndex == 2 && item.name.contains("卫视")) filtered.add(item);
        }
        emptyChannels.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE); adapter.refresh();
    }
    private String displayGroup(String group) {
        if (group.contains("央视")) return activity.getString(R.string.live_cctv);
        if (group.contains("卫视")) return activity.getString(R.string.live_satellite);
        if (group.contains("地方")) return activity.getString(R.string.live_local);
        return group.isEmpty() ? activity.getString(R.string.live_other) : group;
    }
    private void startChannel(LivePlaylist.Channel next) {
        channel = next; sources.remember(source, next); attemptedLines.clear();
        line = Math.max(0, Math.min(sources.lastLine(source, next), next.lines.size() - 1));
        adapter.refresh(); playLine();
    }
    private void playLine() {
        if (!active || channel == null || closed) return;
        if (activity.checkSelfPermission(android.Manifest.permission.INTERNET) != PackageManager.PERMISSION_GRANTED) { showStatus(R.string.live_permission, false); return; }
        stopPlayer(); long token = ++playToken;
        attemptedLines.add(line); updateChannelTitle();
        playbackUi(LiveTvPlayback.BUFFERING);
        watching = true; changed();
        try {
            player = players.create(activity);
            video.addView(player.view(), 0, new FrameLayout.LayoutParams(-1, -1));
            armTimeout(token);
            player.play(channel.lines.get(line), state -> {
                if (!active || closed || token != playToken) return;
                if (state == LiveTvPlayback.BUFFERING) { playbackUi(state); armTimeout(token); }
                else if (state == LiveTvPlayback.READY) {
                    cancelTimeout(); playbackUi(state);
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
        stopPlayer(); playbackUi(LiveTvPlayback.FAILED);
    }
    private void stopPlayer() {
        playToken++; cancelTimeout();
        if (player != null) { View surface = player.view(); player.close(); video.removeView(surface); player = null; }
        watching = false; ready = false; cancelAutoHide(); changed();
    }
    private void changed() {
        if (page != null) page.setKeepScreenOn(isWatching());
        playbackChanged.run();
    }
    private void updateChannelTitle() { video.setContentDescription(channel == null ? activity.getString(R.string.live_player_accessibility) : activity.getString(R.string.live_now_channel, channel.name)); }
    private void showStatus(int message, boolean busy) {
        status.setText(message); statusPanel.setVisibility(View.VISIBLE); spinner.setVisibility(busy ? View.VISIBLE : View.GONE);
        settingsButton.setVisibility(busy ? View.GONE : View.VISIBLE);
    }
    private void playbackUi(int state) {
        ready = state == LiveTvPlayback.READY;
        if (ready) {
            boolean focus = controls == DIRECTORY && (statusPanel.hasFocus() || !directory.hasFocus());
            changingControls = true;
            try { statusPanel.setVisibility(View.GONE); } finally { changingControls = false; }
            if (focus) focusChannel();
        }
        else {
            showStatus(state == LiveTvPlayback.BUFFERING ? R.string.live_buffering : R.string.live_failed, state == LiveTvPlayback.BUFFERING);
            if (state == LiveTvPlayback.FAILED && controls == HIDDEN) setControls(DIRECTORY, true);
        }
        armAutoHide();
    }
    private void playbackOptions() {
        String[] choices = {activity.getString(R.string.live_choose_line), activity.getString(R.string.live_retry),
                activity.getString(R.string.live_switch_source), activity.getString(R.string.live_refresh), activity.getString(R.string.live_sources)};
        show(builder().setTitle(R.string.live_options).setItems(choices, (d, index) -> {
            if (index == 0) chooseLine(); else if (index == 1) retry(); else if (index == 2) chooseSource();
            else if (index == 3) load(true); else settings();
        }).setNegativeButton(android.R.string.cancel, null).create());
    }
    private void retry() { if (channel != null) { attemptedLines.clear(); playLine(); } else load(true); }
    private void stepChannel(int step) {
        List<LivePlaylist.Channel> items = filtered.isEmpty() && playlist != null ? playlist.channels : filtered;
        if (items.isEmpty()) return;
        int current = items.indexOf(channel); if (current < 0) current = step > 0 ? -1 : 0;
        startChannel(items.get((current + step + items.size()) % items.size()));
    }
    private void chooseLine() {
        if (channel == null) return;
        String[] choices = new String[channel.lines.size()];
        for (int i = 0; i < choices.length; i++) choices[i] = activity.getString(R.string.live_line, i + 1, choices.length);
        show(builder().setTitle(channel.name).setSingleChoiceItems(choices, line, (d, selected) -> {
            d.dismiss(); line = selected; attemptedLines.clear(); playLine();
        }).setNegativeButton(android.R.string.cancel, null).create());
    }
    private void chooseSource() {
        List<LiveTvSources.Source> items = sources.list();
        if (items.isEmpty()) { settings(); return; }
        String[] labels = new String[items.size()]; int current = 0;
        for (int i = 0; i < labels.length; i++) { labels[i] = items.get(i).name; if (source != null && items.get(i).id.equals(source.id)) current = i; }
        show(builder().setTitle(R.string.live_sources).setSingleChoiceItems(labels, current, (d, selected) -> {
            d.dismiss(); selectSource(items.get(selected));
        }).setNegativeButton(android.R.string.cancel, null).create());
    }
    private void settings() {
        String[] choices = {activity.getString(R.string.live_add_url), activity.getString(R.string.live_add_text), activity.getString(R.string.live_import_file), activity.getString(R.string.live_manage)};
        show(builder().setTitle(R.string.live_sources).setItems(choices, (d, selected) -> {
            if (selected == 0) edit(null, false); else if (selected == 1) edit(null, true); else if (selected == 2) importFile(); else manageSources();
        }).setNegativeButton(android.R.string.cancel, null).create());
    }
    private void importFile() {
        List<java.io.File> files = sources.importFiles();
        if (files.isEmpty()) {
            show(builder().setTitle(R.string.live_import_file).setMessage(R.string.live_import_empty)
                    .setPositiveButton(android.R.string.ok, null).create()); return;
        }
        String[] names = new String[files.size()]; for (int i = 0; i < names.length; i++) names[i] = files.get(i).getName();
        show(builder().setTitle(R.string.live_import_file).setItems(names, (d, index) -> {
            try { selectSource(sources.importFile(files.get(index))); toast(R.string.live_saved); }
            catch (Exception failure) { toast(R.string.live_invalid); }
        }).setNegativeButton(android.R.string.cancel, null).create());
    }
    private void manageSources() {
        List<LiveTvSources.Source> items = sources.list();
        if (items.isEmpty()) { edit(null, false); return; }
        String[] labels = new String[items.size()]; for (int i = 0; i < labels.length; i++) labels[i] = items.get(i).name;
        show(builder().setTitle(R.string.live_manage).setItems(labels, (d, index) -> {
            LiveTvSources.Source item = items.get(index);
            show(builder().setTitle(item.name).setItems(new String[]{activity.getString(R.string.live_edit), activity.getString(R.string.live_delete)}, (sub, action) -> {
                if (action == 0) edit(item, item.url.isEmpty());
                else show(builder().setTitle(item.name).setMessage(R.string.live_delete_confirm)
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
        EditText name = new EditText(new android.view.ContextThemeWrapper(activity, R.style.LiveTvDialog)); name.setSingleLine(true); name.setHint(R.string.live_name);
        name.setInputType(InputType.TYPE_CLASS_TEXT); if (previous != null) name.setText(previous.name);
        form.addView(name, new LinearLayout.LayoutParams(-1, dp(48)));
        EditText input = new EditText(new android.view.ContextThemeWrapper(activity, R.style.LiveTvDialog)); input.setHint(local ? R.string.live_content : R.string.live_address);
        input.setInputType(InputType.TYPE_CLASS_TEXT | (local ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : InputType.TYPE_TEXT_VARIATION_URI));
        input.setSingleLine(!local); input.setMinLines(local ? 4 : 1); input.setMaxLines(local ? 7 : 1);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(local ? LivePlaylist.MAX_BYTES : 4096)});
        if (previous != null) {
            try { input.setText(local ? sources.read(previous) : previous.url); } catch (Exception ignored) { }
        }
        form.addView(input, new LinearLayout.LayoutParams(-1, local ? dp(180) : dp(52)));
        AlertDialog editor = builder().setTitle(local ? R.string.live_add_text : R.string.live_add_url).setView(form)
                .setPositiveButton(R.string.live_save, null).setNegativeButton(android.R.string.cancel, null).create();
        editor.setOnShowListener(ignored -> editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                LiveTvSources.Source saved = sources.save(previous, name.getText().toString(), local ? "" : input.getText().toString(), local ? input.getText().toString() : "");
                editor.dismiss(); selectSource(saved); toast(R.string.live_saved);
            } catch (Exception failure) { input.setError(activity.getString(R.string.live_invalid)); }
        }));
        show(editor);
    }
    private AlertDialog.Builder builder() { return new AlertDialog.Builder(new android.view.ContextThemeWrapper(activity, R.style.LiveTvDialog)); }
    private void show(AlertDialog next) {
        AlertDialog previous = dialog; dialog = next; cancelAutoHide(); focusToken++;
        if (previous != null) previous.dismiss();
        next.setOnDismissListener(ignored -> {
            if (dialog != next) return;
            dialog = null;
            handler.post(() -> {
                if (!active || closed || dialog != null) return;
                if (controls == DIRECTORY) focusChannel(); else if (controls == NAVIGATION) focusNavigation.run(); else video.requestFocus();
                armAutoHide();
            });
        });
        next.show();
        if (next.getWindow() != null) { next.getWindow().setBackgroundDrawable(LiveTvUi.surface(activity, 0xff171d28, 0xff303b4c, 20)); next.getWindow().setDimAmount(.65f); }
    }
    private void dismissDialog() { AlertDialog previous = dialog; dialog = null; if (previous != null) previous.dismiss(); }
    private void toast(int message) { Toast.makeText(activity, message, Toast.LENGTH_LONG).show(); }
    private int dp(float value) { return Math.round(value * activity.getResources().getDisplayMetrics().density); }
    private LinearLayout column() { LinearLayout view = new LinearLayout(activity); view.setOrientation(LinearLayout.VERTICAL); return view; }
    private TextView text(String value, int size) { TextView view = new TextView(activity); view.setText(value); view.setTextSize(size); view.setTextColor(LiveTvUi.WHITE); view.setGravity(Gravity.CENTER_VERTICAL); view.setIncludeFontPadding(false); return view; }
    private final class Channels extends RecyclerView.Adapter<ChannelHolder> {
        private List<ChannelRow> rows = new ArrayList<>(), pending;
        private boolean posted;
        void refresh() {
            pending = new ArrayList<>();
            for (LivePlaylist.Channel item : filtered) pending.add(new ChannelRow(item, item == channel));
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
                    ChannelRow a = previous.get(old), b = next.get(fresh); return a.channel == b.channel && a.playing == b.playing;
                }
            });
            rows = next; diff.dispatchUpdatesTo(this);
        }
        @Override public int getItemCount() { return rows.size(); }
        @Override public ChannelHolder onCreateViewHolder(ViewGroup parent, int type) {
            LiveTvUi.ChannelRow row = new LiveTvUi.ChannelRow(activity);
            RecyclerView.LayoutParams size = new RecyclerView.LayoutParams(-1, dp(44)); size.bottomMargin = dp(4); row.setLayoutParams(size);
            return new ChannelHolder(row);
        }
        @Override public void onBindViewHolder(ChannelHolder holder, int position) {
            ChannelRow row = rows.get(position); LivePlaylist.Channel item = row.channel;
            holder.row.bind(position + 1, item.name, row.playing);
            holder.row.setContentDescription(row.playing ? activity.getString(R.string.live_now_channel, item.name) : item.name);
            holder.row.setOnClickListener(v -> { if (item != channel || !watching) startChannel(item); armAutoHide(); });
            holder.row.setOnKeyListener((v, key, event) -> {
                int index = holder.getBindingAdapterPosition();
                if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT
                        || key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN) {
                        if (key == KeyEvent.KEYCODE_DPAD_LEFT) focusGroup();
                        else if (key == KeyEvent.KEYCODE_DPAD_UP) { if (index <= 0) setControls(NAVIGATION, true); else focusChannelAt(index - 1); }
                        else if (key == KeyEvent.KEYCODE_DPAD_DOWN) { if (index >= rows.size() - 1) optionsButton.requestFocus(); else focusChannelAt(index + 1); }
                    }
                    return true;
                }
                return false;
            });
        }
    }
    private static final class ChannelRow {
        final LivePlaylist.Channel channel; final boolean playing;
        ChannelRow(LivePlaylist.Channel channel, boolean playing) { this.channel = channel; this.playing = playing; }
    }
    private static final class ChannelHolder extends RecyclerView.ViewHolder {
        final LiveTvUi.ChannelRow row;
        ChannelHolder(LiveTvUi.ChannelRow row) { super(row); this.row = row; }
    }
}
